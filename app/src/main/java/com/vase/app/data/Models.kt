package com.vase.app.data

import org.json.JSONArray
import org.json.JSONObject

enum class Mode { DOOM, ACTION }

/** Something saved for later: a note, a link, a screenshot, or any mix of them. */
data class Item(
    val id: String,
    val mode: Mode,
    val description: String,
    val content: String,
    val url: String?,
    val imagePath: String?,
    val createdAt: Long,
    val done: Boolean = false,
    /** When to send a reminder notification (epoch millis), or null for none. */
    val dueAt: Long? = null,
    /** If true (Action items), Doom mode can't be started until this is ticked off. */
    val gatesDoom: Boolean = false,
) {
    fun label(): String = description.ifBlank {
        when {
            imagePath != null -> "Screenshot"
            url != null -> "Link"
            else -> "Note"
        }
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("mode", mode.name)
        put("description", description)
        put("content", content)
        if (url != null) put("url", url)
        if (imagePath != null) put("imagePath", imagePath)
        put("createdAt", createdAt)
        put("done", done)
        if (dueAt != null) put("dueAt", dueAt)
        put("gatesDoom", gatesDoom)
    }

    companion object {
        fun fromJson(o: JSONObject): Item = Item(
            id = o.getString("id"),
            mode = runCatching { Mode.valueOf(o.getString("mode")) }.getOrDefault(Mode.ACTION),
            description = o.optString("description"),
            content = o.optString("content"),
            url = o.optString("url").takeIf { it.isNotEmpty() },
            imagePath = o.optString("imagePath").takeIf { it.isNotEmpty() },
            createdAt = o.optLong("createdAt"),
            done = o.optBoolean("done"),
            dueAt = if (o.has("dueAt")) o.optLong("dueAt") else null,
            gatesDoom = o.optBoolean("gatesDoom"),
        )
    }
}

data class Step(val id: String, val text: String, val done: Boolean = false) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("text", text)
        put("done", done)
    }

    companion object {
        fun fromJson(o: JSONObject): Step =
            Step(id = o.getString("id"), text = o.optString("text"), done = o.optBoolean("done"))
    }
}

/** A longer-term plan made of steps (Action mode). */
data class Plan(val id: String, val title: String, val steps: List<Step>, val createdAt: Long) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("createdAt", createdAt)
        put("steps", JSONArray().apply { steps.forEach { put(it.toJson()) } })
    }

    companion object {
        fun fromJson(o: JSONObject): Plan {
            val arr = o.optJSONArray("steps") ?: JSONArray()
            return Plan(
                id = o.getString("id"),
                title = o.optString("title"),
                steps = (0 until arr.length()).map { Step.fromJson(arr.getJSONObject(it)) },
                createdAt = o.optLong("createdAt"),
            )
        }
    }
}

data class AppData(val items: List<Item> = emptyList(), val plans: List<Plan> = emptyList()) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("version", 1)
        put("items", JSONArray().apply { items.forEach { put(it.toJson()) } })
        put("plans", JSONArray().apply { plans.forEach { put(it.toJson()) } })
    }

    companion object {
        fun fromJson(o: JSONObject): AppData {
            val items = o.optJSONArray("items") ?: JSONArray()
            val plans = o.optJSONArray("plans") ?: JSONArray()
            return AppData(
                items = (0 until items.length()).map { Item.fromJson(items.getJSONObject(it)) },
                plans = (0 until plans.length()).map { Plan.fromJson(plans.getJSONObject(it)) },
            )
        }
    }
}
