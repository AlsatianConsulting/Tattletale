package dev.alsatianconsulting.tattletale

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

/**
 * What an app learns without QUERY_ALL_PACKAGES. Since Android 11 an app
 * sees only the apps it names in its manifest's `<queries>`, or that answer
 * an intent it names there. Naming needs no permission and no prompt, so an
 * SDK can carry a list of apps that say something about a person, and learn
 * which are installed. The lists here are the kind such SDKs carry.
 */
object AppProbe {

    /** Each group: what having one of these apps suggests, and the packages. */
    val groups: List<Triple<String, String, List<Pair<String, String>>>> = listOf(
        Triple("Dating", "Relationship status, and for some apps sexual orientation.", listOf(
            "com.tinder" to "Tinder", "com.bumble.app" to "Bumble", "co.hinge.app" to "Hinge",
            "com.grindrapp.android" to "Grindr", "com.perrystreet.husband" to "SCRUFF",
            "com.okcupid.okcupid" to "OkCupid", "com.pof.android" to "Plenty of Fish",
            "com.match.android.matchmobile" to "Match",
        )),
        Triple("Health and body", "Health conditions, fertility and pregnancy, fitness.", listOf(
            "org.iggymedia.periodtracker" to "Flo", "com.clue.android" to "Clue",
            "com.myfitnesspal.android" to "MyFitnessPal", "com.fitbit.FitbitMobile" to "Fitbit",
            "com.google.android.apps.fitness" to "Google Fit", "com.withings.wiscale2" to "Withings",
            "com.calm.android" to "Calm", "com.getsomeheadspace.android" to "Headspace",
        )),
        Triple("Religion", "Faith and practice.", listOf(
            "com.sirma.mobile.bible.android" to "Bible (YouVersion)",
            "com.bitsmedia.android.muslimpro" to "Muslim Pro", "com.athan" to "Athan",
        )),
        Triple("Money", "Banks, payment apps and crypto: wealth and where it is held.", listOf(
            "com.chase.sig.android" to "Chase", "com.wf.wellsfargomobile" to "Wells Fargo",
            "com.infonow.bofa" to "Bank of America", "com.konylabs.capitalone" to "Capital One",
            "com.squareup.cash" to "Cash App", "com.venmo" to "Venmo",
            "com.paypal.android.p2pmobile" to "PayPal", "com.robinhood.android" to "Robinhood",
            "com.coinbase.android" to "Coinbase", "com.binance.dev" to "Binance",
            "io.metamask" to "MetaMask", "piuk.blockchain.android" to "Blockchain.com",
        )),
        Triple("Privacy and security tools", "That you protect your traffic or messages, which some apps and networks flag.", listOf(
            "org.thoughtcrime.securesms" to "Signal", "org.torproject.torbrowser" to "Tor Browser",
            "net.mullvad.mullvadvpn" to "Mullvad VPN", "ch.protonvpn.android" to "Proton VPN",
            "com.nordvpn.android" to "NordVPN", "com.expressvpn.vpn" to "ExpressVPN",
            "com.wireguard.android" to "WireGuard", "net.openvpn.openvpn" to "OpenVPN Connect",
            "de.blinkt.openvpn" to "OpenVPN for Android",
        )),
        Triple("Rooting and tampering", "A modified phone: banks and games refuse to run.", listOf(
            "com.topjohnwu.magisk" to "Magisk", "eu.chainfire.supersu" to "SuperSU",
            "org.lsposed.manager" to "LSPosed", "de.robv.android.xposed.installer" to "Xposed",
        )),
        Triple("Social and messaging", "Who you talk to and where you spend time.", listOf(
            "com.whatsapp" to "WhatsApp", "org.telegram.messenger" to "Telegram",
            "com.viber.voip" to "Viber", "com.discord" to "Discord",
            "com.snapchat.android" to "Snapchat", "com.facebook.orca" to "Messenger",
            "com.instagram.android" to "Instagram", "com.zhiliaoapp.musically" to "TikTok",
            "com.twitter.android" to "X", "com.reddit.frontpage" to "Reddit",
        )),
        Triple("Work", "Job hunting.", listOf(
            "com.linkedin.android" to "LinkedIn", "com.indeed.android.jobsearch" to "Indeed",
        )),
    )

    private fun installed(pm: PackageManager, pkg: String) =
        runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess

    fun report(c: Context): Report {
        val pm = c.packageManager
        val out = groups.map { (title, means, apps) ->
            val found = apps.filter { installed(pm, it.first) }
            val info = Infos.appProbe(means)
            Group("$title: ${found.size} of ${apps.size}", found.map { (pkg, name) -> item(name, pkg, info) }
                .ifEmpty { listOf(item("None installed", "${apps.size} checked", info)) })
        }
        // `<queries><intent>` for a launcher or a web link reveals every app
        // that answers it: one line of manifest, no permission.
        val launcher = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName }.toSet()
        val browsers = pm.queryIntentActivities(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")), PackageManager.MATCH_ALL)
            .map { it.loadLabel(pm).toString() }.distinct()
        val all = pm.getInstalledPackages(0).size
        val tricks = Group("By asking who answers an intent", listOf(
            item("Apps with an icon on the home screen", "${launcher.size} of $all packages", Infos.apps),
            item("Apps that open web links", browsers.joinToString().ifBlank { "none" }, Infos.apps),
        ), "A manifest asking who answers the launcher intent sees almost every app you installed, without QUERY_ALL_PACKAGES.")
        return Report(listOf(tricks) + out,
            "Without the all-apps permission, an app still learns whether each app it names is installed. These are the kinds of list SDKs carry.")
    }
}
