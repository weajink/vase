package com.vase.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.vase.app.data.ActionTimer
import com.vase.app.data.Item
import com.vase.app.data.Mode
import com.vase.app.data.Plan
import com.vase.app.data.Store
import com.vase.app.data.Timers
import java.time.LocalDate

@Composable
fun ActionScreen() {
    val data by Store.data.collectAsState()
    val actionItems = remember(data.items) { data.items.filter { it.mode == Mode.ACTION } }
    val context = LocalContext.current

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showAddItem by remember { mutableStateOf(false) }
    var showAddPlan by remember { mutableStateOf(false) }
    var openImage by remember { mutableStateOf<String?>(null) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TimerCard()
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Items") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Plans") })
            }
            if (tab == 0) {
                ActionItems(
                    entries = actionItems,
                    modifier = Modifier.weight(1f),
                    onOpenLink = { openExternal(context, it) },
                    onOpenImage = { openImage = it },
                )
            } else {
                PlansList(plans = data.plans, modifier = Modifier.weight(1f))
            }
        }
        FloatingActionButton(
            onClick = { if (tab == 0) showAddItem = true else showAddPlan = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        ) {
            Icon(Icons.Default.Add, contentDescription = if (tab == 0) "Add item" else "Add plan")
        }
    }

    if (showAddItem) AddItemDialog(Mode.ACTION) { showAddItem = false }
    if (showAddPlan) AddPlanDialog { showAddPlan = false }
    openImage?.let { path -> ImageViewer(path) { openImage = null } }
}

@Composable
private fun TimerCard() {
    // The only part of this screen that changes every second.
    val now by rememberNowState()
    val t = maxOf(now, Timers.lastChange)
    val todayMs = Timers.action.todayMs(t)
    val running = Timers.action.isRunning(t)
    val goal = ActionTimer.GOAL_MS
    val goalReached = todayMs >= goal
    // The streak reads the whole history, so only recompute it when something can change it.
    val streak = remember(goalReached, Timers.lastChange, LocalDate.now()) { Timers.action.streak(t) }
    ElevatedCard(Modifier.fillMaxWidth().padding(16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Action hour", style = MaterialTheme.typography.titleMedium)
            Text("${formatDuration(todayMs)} of 60 min", style = MaterialTheme.typography.headlineMedium)
            LinearProgressIndicator(
                progress = { (todayMs.toFloat() / goal).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = { if (running) Timers.pauseAction() else Timers.startAction() }) {
                    Text(
                        when {
                            running -> "Pause"
                            todayMs == 0L -> "Start"
                            else -> "Resume"
                        },
                    )
                }
                Spacer(Modifier.weight(1f))
                if (streak > 0) Text("🔥 $streak-day streak", style = MaterialTheme.typography.labelLarge)
            }
            if (goalReached) {
                Text("Goal reached for today. Anything more is a bonus.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ActionItems(
    entries: List<Item>,
    modifier: Modifier,
    onOpenLink: (String) -> Unit,
    onOpenImage: (String) -> Unit,
) {
    // Note: the list parameter is not called "items" so it can't shadow LazyListScope.items().
    val open = remember(entries) { entries.filter { !it.done } }
    val done = remember(entries) { entries.filter { it.done } }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp)) {
        if (entries.isEmpty()) {
            item {
                Text(
                    "Nothing here yet. Share a screenshot or link to Vase from any app, or tap +.",
                    Modifier.padding(20.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        items(open, key = { it.id }) { item -> ItemCard(item, onOpenLink, onOpenImage) }
        if (done.isNotEmpty()) {
            item {
                Text(
                    "Done",
                    Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            items(done, key = { it.id }) { item -> ItemCard(item, onOpenLink, onOpenImage) }
        }
    }
}

@Composable
private fun PlansList(plans: List<Plan>, modifier: Modifier) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp)) {
        if (plans.isEmpty()) {
            item {
                Text(
                    "Longer-term plans live here, for example \"Apply to an AI safety fellowship\". Tap + to add one.",
                    Modifier.padding(20.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        items(plans, key = { it.id }) { plan -> PlanCard(plan) }
    }
}

@Composable
private fun PlanCard(plan: Plan) {
    var newStep by remember(plan.id) { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    val doneCount = plan.steps.count { it.done }

    fun addStep() {
        if (newStep.isNotBlank()) {
            Store.addStep(plan.id, newStep.trim())
            newStep = ""
        }
    }

    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(plan.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (plan.steps.isNotEmpty()) {
                    Text("$doneCount/${plan.steps.size}", style = MaterialTheme.typography.labelMedium)
                }
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete plan")
                }
            }
            plan.steps.forEach { step ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = step.done, onCheckedChange = { Store.setStepDone(plan.id, step.id, it) })
                    Text(
                        step.text,
                        style = MaterialTheme.typography.bodyMedium,
                        textDecoration = if (step.done) TextDecoration.LineThrough else null,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { Store.deleteStep(plan.id, step.id) }) {
                        Icon(Icons.Default.Close, contentDescription = "Remove step")
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newStep,
                    onValueChange = { newStep = it },
                    placeholder = { Text("Add a step") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { addStep() }),
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { addStep() }, enabled = newStep.isNotBlank()) {
                    Icon(Icons.Default.Add, contentDescription = "Add step")
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete plan?") },
            text = { Text("\"${plan.title}\" and its steps will be removed.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    Store.deletePlan(plan.id)
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun AddPlanDialog(onDismiss: () -> Unit) {
    var title by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New plan") },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("What's the plan?") },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank(), onClick = {
                Store.addPlan(title.trim())
                onDismiss()
            }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
