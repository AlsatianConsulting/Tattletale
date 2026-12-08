package dev.alsatianconsulting.tattletale

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme

class MainActivity : ComponentActivity() {
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        dumpIfAsked(intent)
    }

    /** Debug builds only: write the full report to the app's external files directory. */
    private fun dumpIfAsked(intent: android.content.Intent?) {
        if ((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) == 0) return
        if (intent?.getBooleanExtra("unadmin", false) == true) {
            getSystemService(android.app.admin.DevicePolicyManager::class.java).removeActiveAdmin(AdminReceiver.component(this))
        }
        if (intent?.getBooleanExtra("dump", false) != true) return
        Thread {
            val out = java.io.File(getExternalFilesDir(null), "report.json")
            out.writeText(Export.report(this))
            android.util.Log.i("Tattletale", "report written: ${out.length()} bytes")
        }.start()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(0), navigationBarStyle = SystemBarStyle.dark(0))
        super.onCreate(savedInstanceState)
        // Debug builds only: `--ez dump true` writes the full report to the app's
        // external files directory, for checking every category on a device.
        dumpIfAsked(intent)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Palette.background, surface = Palette.card)) {
                TattletaleApp()
            }
        }
    }
}
