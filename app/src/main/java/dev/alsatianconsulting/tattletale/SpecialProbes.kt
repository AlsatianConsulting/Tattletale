package dev.alsatianconsulting.tattletale

import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Process
import android.webkit.JavascriptInterface
import android.webkit.WebView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import kotlin.coroutines.resume
import kotlin.math.sqrt

/** Special access, and clever uses of public APIs. */
object SpecialProbes {

    private fun at(ms: Long) = stamp(ms)

    fun apps(c: Context): Report {
        val pm = c.packageManager
        val all = pm.getInstalledPackages(0)
        val user = all.filter { (it.applicationInfo?.flags ?: 0) and ApplicationInfo.FLAG_SYSTEM == 0 }
        val stores = mutableMapOf<String, Int>()
        val rows = user.sortedByDescending { it.firstInstallTime }.map { p ->
            val installer = runCatching { pm.getInstallSourceInfo(p.packageName).installingPackageName }.getOrNull() ?: "sideloaded or adb"
            stores[installer] = (stores[installer] ?: 0) + 1
            item(p.applicationInfo?.loadLabel(pm)?.toString() ?: p.packageName,
                "${p.packageName}\ninstalled ${at(p.firstInstallTime)} · from $installer", Infos.apps)
        }
        val signature = PassiveProbes.sha256(user.joinToString { "${it.packageName}@${it.firstInstallTime}" })
        return Report(listOf(
            Group("Summary", listOf(
                item("Apps you installed", user.size, Infos.apps),
                item("System apps", all.size - user.size, Infos.apps),
                item("Apps with install times, hashed", signature, Infos.apps),
            ) + stores.entries.sortedByDescending { it.value }.map { item("From ${it.key}", "${it.value} apps", Infos.apps) }),
            Group("Installed apps, newest first", rows),
        ), "Needs QUERY_ALL_PACKAGES, granted at install with no prompt. Play limits it to some kinds of app; without it an app still sees every app it names in its manifest, and some SDKs name hundreds.")
    }

    fun usageGranted(c: Context): Boolean {
        val ops = c.getSystemService(AppOpsManager::class.java)
        return ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName) == AppOpsManager.MODE_ALLOWED
    }

    fun usage(c: Context): Report {
        if (!usageGranted(c)) return Report(emptyList(), "Usage access is off for Tattletale. Turn it on in Settings › Apps › Special app access › Usage access to see what an app with it learns.")
        val usm = c.getSystemService(UsageStatsManager::class.java)
        val now = System.currentTimeMillis()
        val week = usm.queryAndAggregateUsageStats(now - 7 * 86_400_000L, now)
            .values.filter { it.totalTimeInForeground > 60_000 }
            .sortedByDescending { it.totalTimeInForeground }
        val pm = c.packageManager
        val rows = week.take(40).map {
            val label = runCatching { pm.getApplicationInfo(it.packageName, 0).loadLabel(pm).toString() }.getOrDefault(it.packageName)
            item(label, "%d h %02d min · last used %s".format(it.totalTimeInForeground / 3_600_000, it.totalTimeInForeground / 60_000 % 60, at(it.lastTimeUsed)), Infos.usage)
        }
        return Report(listOf(Group("The last 7 days", rows)))
    }

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun webview(c: Context): Report = withContext(Dispatchers.Main) {
        val json = withTimeoutOrNull(10_000) {
            suspendCancellableCoroutine<String> { cont ->
                val w = WebView(c)
                w.settings.javaScriptEnabled = true
                w.addJavascriptInterface(object {
                    @JavascriptInterface
                    fun done(s: String) { if (cont.isActive) cont.resume(s) }
                }, "tattle")
                w.loadDataWithBaseURL("https://tattletale.invalid/", FINGERPRINT_PAGE, "text/html", "utf-8", null)
                cont.invokeOnCancellation { w.destroy() }
            }
        } ?: return@withContext Report(emptyList(), "The page did not answer in 10 s.")
        val o = JSONObject(json)
        val items = o.keys().asSequence().map { k -> item(k, o.optString(k), Infos.webview) }.toList()
        Report(listOf(Group("What a page inside an app sees", items, "Read by a page loaded locally; nothing is sent anywhere.")))
    }

    suspend fun motion(c: Context): Report {
        val sm = c.getSystemService(SensorManager::class.java)
        val wanted = listOf(Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_GYROSCOPE, Sensor.TYPE_MAGNETIC_FIELD, Sensor.TYPE_PRESSURE, Sensor.TYPE_LIGHT, Sensor.TYPE_PROXIMITY)
        val samples = mutableMapOf<Int, MutableList<FloatArray>>()
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) { samples.getOrPut(e.sensor.type) { mutableListOf() }.add(e.values.clone()) }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        val present = wanted.mapNotNull { sm.getDefaultSensor(it) }
        present.forEach { sm.registerListener(l, it, SensorManager.SENSOR_DELAY_GAME) }
        delay(2000)
        sm.unregisterListener(l)
        val items = present.map { s ->
            val v = samples[s.type].orEmpty()
            val mean = if (v.isEmpty()) null else FloatArray(v[0].size.coerceAtMost(3)) { i -> v.map { it[i] }.average().toFloat() }
            val mag = mean?.let { m -> sqrt(m.sumOf { (it * it).toDouble() }) }
            item(s.name, if (mean == null) "no reading" else mean.joinToString(prefix = "", postfix = "") { "%.4f".format(it) } +
                (if (s.type == Sensor.TYPE_ACCELEROMETER && mag != null) "\n|g| = %.4f m/s² (standard gravity 9.8066; local gravity differs by up to 0.03, the rest is this phone's calibration error)".format(mag) else "") +
                "\n${v.size} ${if (v.size == 1) "sample" else "samples"} in 2 s", if (s.type == Sensor.TYPE_ACCELEROMETER || s.type == Sensor.TYPE_GYROSCOPE) Infos.sensorLive else Infos.sensors)
        }
        return Report(listOf(Group("Live readings, 2 s at rest", items, "Lay the phone flat and still: what's left is the hardware's own error.")))
    }

    fun clipboard(c: Context): Report {
        val cm = c.getSystemService(ClipboardManager::class.java)
        val d = cm.primaryClipDescription
        return Report(listOf(Group("Clipboard", listOf(
            item("Holds something", cm.hasPrimaryClip(), Infos.clipboard),
            item("Types", d?.let { (0 until it.mimeTypeCount).joinToString { i -> it.getMimeType(i) } }, Infos.clipboard),
            item("Label", d?.label, Infos.clipboard),
            item("Marked sensitive", d?.extras?.getBoolean("android.content.extra.IS_SENSITIVE"), Infos.clipboard),
        ))), "Checking what the clipboard holds is silent; reading it shows Android's notice. Tap Read to see the notice.")
    }

    fun readClipboard(c: Context): String =
        c.getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.coerceToText(c)?.toString() ?: "(empty)"

    /** What stays the same when an app is deleted and installed again. */
    fun survivors(c: Context): Report {
        val id = PassiveProbes.identity(c).groups.first().items
        val sys = PassiveProbes.system(c).groups
        val boot = sys.first { it.title == "Since it started" }.items
        val fp = PassiveProbes.system(c).groups.first().items.first { it.label == "Build fingerprint" }
        // Only what lasts: "Up for" changes every minute.
        val keep = id + boot.filter { it.label != "Up for" } + fp
        return Report(listOf(
            Group("Survive deleting and reinstalling this app", keep),
            Group("Together", listOf(item("Combined hash", PassiveProbes.sha256(keep.joinToString { it.value }), Infos.androidId)),
                "Install Tattletale again: every value above, and so the hash, comes back the same until a reboot (boot time) or factory reset."),
        ))
    }

    private const val FINGERPRINT_PAGE = """<!doctype html><html><body><canvas id=c width=240 height=60></canvas><script>
function h(s){let x=2166136261;for(let i=0;i<s.length;i++){x^=s.charCodeAt(i);x=Math.imul(x,16777619)>>>0}return x.toString(16)}
const o={};const n=navigator;
o["User agent"]=n.userAgent;o["Platform"]=n.platform;o["Languages"]=(n.languages||[]).join(", ");
o["CPU cores"]=n.hardwareConcurrency;o["Memory (GB, rounded)"]=n.deviceMemory;o["Touch points"]=n.maxTouchPoints;
o["Screen"]=screen.width+" x "+screen.height+" @"+devicePixelRatio+"x, "+screen.colorDepth+"-bit";
o["Time zone"]=Intl.DateTimeFormat().resolvedOptions().timeZone;o["Do Not Track"]=n.doNotTrack;
try{if(n.userAgentData){o["Client hints"]=n.userAgentData.brands.map(b=>b.brand+" "+b.version).join(", ")+" · mobile "+n.userAgentData.mobile+" · "+n.userAgentData.platform}}catch(e){}
const c=document.getElementById('c').getContext('2d');c.textBaseline='top';c.font='16px Arial';c.fillStyle='#f60';c.fillRect(100,1,62,20);c.fillStyle='#069';c.fillText('Tattletale \u{1F50E} 1.0',2,15);c.fillStyle='rgba(102,204,0,0.7)';c.fillText('Tattletale \u{1F50E} 1.0',4,17);
o["Canvas hash"]=h(document.getElementById('c').toDataURL());
try{const g=document.createElement('canvas').getContext('webgl');const d=g.getExtension('WEBGL_debug_renderer_info');o["WebGL vendor"]=d?g.getParameter(d.UNMASKED_VENDOR_WEBGL):g.getParameter(g.VENDOR);o["WebGL renderer"]=d?g.getParameter(d.UNMASKED_RENDERER_WEBGL):g.getParameter(g.RENDERER);o["WebGL extensions hash"]=h((g.getSupportedExtensions()||[]).join())}catch(e){o["WebGL"]="unavailable"}
try{const a=new OfflineAudioContext(1,5000,44100);const os=a.createOscillator();os.type='triangle';os.frequency.value=10000;const cp=a.createDynamicsCompressor();os.connect(cp);cp.connect(a.destination);os.start(0);a.startRendering().then(b=>{let s=0;const d=b.getChannelData(0);for(let i=4500;i<5000;i++)s+=Math.abs(d[i]);o["Audio hash"]=s.toString();tattle.done(JSON.stringify(o))})}catch(e){tattle.done(JSON.stringify(o))}
</script></body></html>"""
}
