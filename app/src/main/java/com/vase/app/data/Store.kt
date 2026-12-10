package com.vase.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

/**
 * All items and plans, kept in one small JSON file in the app's private storage.
 * Screenshots are copied into filesDir/images so they survive even if the original is deleted.
 */
object Store {
    private lateinit var file: File

    lateinit var imagesDir: File
        private set

    private val _data = MutableStateFlow(AppData())
    val data: StateFlow<AppData> = _data.asStateFlow()

    fun init(context: Context) {
        file = File(context.filesDir, "vase.json")
        imagesDir = File(context.filesDir, "images").apply { mkdirs() }
        _data.value = runCatching {
            if (file.exists()) AppData.fromJson(JSONObject(file.readText())) else AppData()
        }.getOrElse { AppData() }
    }

    /** Disk writes happen off the main thread; only the newest snapshot is written. */
    private val writer = Executors.newSingleThreadExecutor()
    private val pending = AtomicReference<AppData?>(null)

    @Synchronized
    private fun update(transform: (AppData) -> AppData) {
        val next = transform(_data.value)
        _data.value = next
        if (pending.getAndSet(next) == null) writer.execute { flush() }
    }

    private fun flush() {
        val snapshot = pending.getAndSet(null) ?: return
        runCatching {
            val json = snapshot.toJson().toString()
            val tmp = File(file.parentFile, "vase.json.tmp")
            tmp.writeText(json)
            if (!tmp.renameTo(file)) {
                file.writeText(json)
                tmp.delete()
            }
        }
    }

    private fun newId(): String = UUID.randomUUID().toString()

    fun addItem(mode: Mode, description: String, content: String, url: String?, imagePath: String?) = update {
        val item = Item(newId(), mode, description, content, url, imagePath, System.currentTimeMillis())
        it.copy(items = listOf(item) + it.items)
    }

    fun setItemDone(id: String, done: Boolean) = update { d ->
        d.copy(items = d.items.map { if (it.id == id) it.copy(done = done) else it })
    }

    fun editItem(id: String, description: String, content: String, url: String?) = update { d ->
        d.copy(
            items = d.items.map {
                if (it.id == id) it.copy(description = description, content = content, url = url) else it
            },
        )
    }

    fun moveItem(id: String, mode: Mode) = update { d ->
        d.copy(items = d.items.map { if (it.id == id) it.copy(mode = mode, done = false) else it })
    }

    fun deleteItem(id: String) {
        _data.value.items.find { it.id == id }?.imagePath?.let { runCatching { File(it).delete() } }
        update { d -> d.copy(items = d.items.filterNot { it.id == id }) }
    }

    fun addPlan(title: String) = update {
        it.copy(plans = it.plans + Plan(newId(), title, emptyList(), System.currentTimeMillis()))
    }

    fun deletePlan(id: String) = update { d -> d.copy(plans = d.plans.filterNot { it.id == id }) }

    fun addStep(planId: String, text: String) = updatePlan(planId) {
        it.copy(steps = it.steps + Step(newId(), text))
    }

    fun setStepDone(planId: String, stepId: String, done: Boolean) = updatePlan(planId) { p ->
        p.copy(steps = p.steps.map { if (it.id == stepId) it.copy(done = done) else it })
    }

    fun deleteStep(planId: String, stepId: String) = updatePlan(planId) { p ->
        p.copy(steps = p.steps.filterNot { it.id == stepId })
    }

    private fun updatePlan(planId: String, transform: (Plan) -> Plan) = update { d ->
        d.copy(plans = d.plans.map { if (it.id == planId) transform(it) else it })
    }
}
