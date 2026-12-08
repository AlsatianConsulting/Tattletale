package dev.alsatianconsulting.tattletale

import android.content.Context
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/**
 * A report of everything Tattletale can read right now, as JSON, for the
 * person to share. Made only when they tap Share; categories not yet allowed
 * are listed as such, never asked for.
 */
object Export {
    fun report(c: Context): String {
        val out = JSONObject()
        out.put("app", "Tattletale ${BuildInfo.version(c)}")
        out.put("made", Instant.now().toString())
        val cats = JSONArray()
        for (cat in Catalog.all) {
            val o = JSONObject().put("id", cat.id).put("title", cat.title).put("tier", cat.tier.title)
            // A runtime permission not granted gives nothing; a special-access
            // screen still shows what any app can read and what the switch would allow.
            if (!cat.unlocked(c)) {
                o.put("allowed", false)
                if (cat.special == null) { cats.put(o); continue }
            }
            val r = runCatching { runBlocking { cat.collect(c) } }
            r.onFailure { o.put("error", "${it.javaClass.simpleName}: ${it.message}") }
            r.getOrNull()?.let { rep ->
                rep.notice?.let { o.put("notice", it) }
                o.put("groups", JSONArray(rep.groups.map { g ->
                    JSONObject().put("title", g.title).put("items", JSONArray(g.items.map {
                        JSONObject().put("label", it.label).put("value", it.value).put("tracking", it.info?.tracking?.short ?: JSONObject.NULL)
                    }))
                }))
            }
            cats.put(o)
        }
        out.put("categories", cats)
        return out.toString(2)
    }
}
