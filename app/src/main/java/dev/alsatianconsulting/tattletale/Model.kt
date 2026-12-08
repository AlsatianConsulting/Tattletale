package dev.alsatianconsulting.tattletale

/**
 * What any app could learn, grouped the way Android gates it: [Tier.Passive]
 * needs nothing the person sees; [Tier.Permission] needs a runtime prompt;
 * [Tier.Special] needs a switch in Settings, or is a clever use of a public
 * API.
 */
enum class Tier(val title: String, val footer: String) {
    Passive(
        "Passive",
        "Any app on this phone can read these. There's no prompt, and nothing for you to see or approve."
    ),
    Permission(
        "Needs Permission",
        "Android asks you the first time an app wants these. Once allowed, the app reads them whenever it runs."
    ),
    SpecialAccess(
        "Special App Access",
        "Switches in Settings › Apps › Special app access, each with what an app that has it can see, send and do. Turn one on to see the real data; turn it off again after."
    ),
    Special(
        "Advanced",
        "Special access granted in Settings, and clever uses of public APIs that tell more than they were meant to."
    ),
    Permissions(
        "Android Permissions",
        "Every permission this phone defines, what an app can do once it is granted, and which of your apps hold it."
    ),
}

/** How much a value helps someone follow you. */
enum class Tracking(val label: String, val short: String) {
    Identifier("Tracks you: a lasting identifier", "Identifier"),
    Fingerprint("Adds to a fingerprint", "Fingerprint"),
    Personal("Reveals something about you", "Personal"),
    Low("Little use for tracking", "Low"),
}

/** What the (i) on a value says. */
data class Info(
    /** What it is. */
    val what: String,
    /** What it links to: the same value elsewhere, the account, the hardware. */
    val correlates: String,
    /** What changes it, if anything. */
    val resets: String,
    /** What apps and SDKs commonly do with it. */
    val uses: String,
    val tracking: Tracking,
    /** Why it sits where it does on [tracking]. */
    val why: String,
)

/** One value the phone gave. */
data class Item(
    val label: String,
    val value: String,
    val info: Info? = null,
    /** Values (IDs, addresses) in monospace; descriptions in the normal face. */
    val mono: Boolean = true,
)

/** A group of values within a category. */
data class Group(
    val title: String,
    val items: List<Item>,
    val note: String? = null,
)

/** What a category's collection produced. */
data class Report(
    val groups: List<Group>,
    /** Said above the groups: what was refused, what needs granting. */
    val notice: String? = null,
)

fun item(label: String, value: Any?, info: Info? = null): Item =
    Item(label, value?.toString()?.takeIf { it.isNotBlank() } ?: "—", info)

private val stampFormat = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z")

/** A time as shown: local, to the second, with its zone. */
fun stamp(ms: Long): String =
    java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault()).format(stampFormat)
