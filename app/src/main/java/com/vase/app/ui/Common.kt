package com.vase.app.ui

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.vase.app.data.Images
import com.vase.app.data.Item
import com.vase.app.data.Mode
import androidx.core.content.ContextCompat
import com.vase.app.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun VaseTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

/**
 * Current time, refreshed every second while on screen. Returned as State so that only
 * the composables that actually read it (a timer label, say) recompose every second,
 * not the whole screen with its lists.
 */
@Composable
fun rememberNowState(): State<Long> = produceState(System.currentTimeMillis()) {
    while (true) {
        // Tick right after each full second so countdowns don't skip or stall.
        delay(1000 - System.currentTimeMillis() % 1000)
        value = System.currentTimeMillis()
    }
}

fun formatDuration(ms: Long): String {
    val total = ms.coerceAtLeast(0L) / 1000L
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}

fun formatDate(ms: Long): String = SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date(ms))

fun Item.previewLabel(): String = label()

/** Platform date picker followed by a 24h time picker. */
fun pickDateTime(context: Context, initial: Long?, onPicked: (Long) -> Unit) {
    val cal = Calendar.getInstance()
    if (initial != null) cal.timeInMillis = initial
    DatePickerDialog(
        context,
        { _, year, month, day ->
            TimePickerDialog(
                context,
                { _, hour, minute ->
                    cal.set(year, month, day, hour, minute, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    onPicked(cal.timeInMillis)
                },
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE),
                true,
            ).show()
        },
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH),
        cal.get(Calendar.DAY_OF_MONTH),
    ).show()
}

/** Returns a function that asks for notification permission (Android 13+) if it isn't granted yet. */
@Composable
fun rememberNotificationPermissionRequest(): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

fun normalizeLink(input: String): String =
    if (input.startsWith("http://") || input.startsWith("https://")) input else "https://$input"

/** Turns address-bar input into a URL: full URL, bare domain, or a search. */
fun toBrowserUrl(input: String): String {
    val t = input.trim()
    return when {
        t.startsWith("http://") || t.startsWith("https://") -> t
        t.contains('.') && !t.contains(' ') -> "https://$t"
        else -> "https://duckduckgo.com/?q=" + Uri.encode(t)
    }
}

fun openExternal(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

@Composable
fun ImageThumb(path: String, modifier: Modifier = Modifier) {
    val bitmap by produceState(Images.cachedThumb(path)?.asImageBitmap(), path) {
        if (value == null) value = withContext(Dispatchers.IO) { Images.thumb(path, 720)?.asImageBitmap() }
    }
    bitmap?.let {
        Image(bitmap = it, contentDescription = "Screenshot", modifier = modifier, contentScale = ContentScale.Crop)
    }
}

/** Full-screen, scrollable view of a screenshot. Tap anywhere to close. */
@Composable
fun ImageViewer(path: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val bitmap by produceState<ImageBitmap?>(null, path) {
            value = withContext(Dispatchers.IO) { Images.decodeFile(path, 3000)?.asImageBitmap() }
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(onClick = onDismiss)
        ) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                bitmap?.let {
                    Image(
                        bitmap = it,
                        contentDescription = "Screenshot",
                        modifier = Modifier.fillMaxWidth(),
                        contentScale = ContentScale.FillWidth,
                    )
                }
            }
        }
    }
}

@Composable
fun ItemCard(item: Item, onOpenLink: (String) -> Unit, onOpenImage: (String) -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val requestNotifications = rememberNotificationPermissionRequest()
    var editing by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Row(Modifier.padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 12.dp)) {
            Checkbox(checked = item.done, onCheckedChange = { Store.setItemDone(item.id, it) })
            Column(
                Modifier.weight(1f).padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (item.description.isNotBlank()) {
                    Text(item.description, style = MaterialTheme.typography.titleSmall)
                }
                if (item.content.isNotBlank() && item.content.trim() != item.url) {
                    Text(
                        item.content,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                item.url?.let { url ->
                    Text(
                        url,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { onOpenLink(url) },
                    )
                }
                item.imagePath?.let { path ->
                    ImageThumb(
                        path,
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenImage(path) },
                    )
                }
                if (item.mode == Mode.ACTION && (item.dueAt != null || item.gatesDoom)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        item.dueAt?.let { due ->
                            val overdue = !item.done && due < System.currentTimeMillis()
                            Text(
                                "⏰ " + formatDate(due) + if (overdue) " (overdue)" else "",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (item.gatesDoom) {
                            Text(
                                "🔒 Before doom",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    }
                }
                Text(
                    formatDate(item.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Edit") },
                        onClick = {
                            menuOpen = false
                            editing = true
                        },
                    )
                    if (item.mode == Mode.ACTION) {
                        DropdownMenuItem(
                            text = { Text(if (item.dueAt == null) "Set reminder…" else "Change reminder…") },
                            onClick = {
                                menuOpen = false
                                pickDateTime(context, item.dueAt) { time ->
                                    requestNotifications()
                                    Store.setReminder(item.id, time)
                                }
                            },
                        )
                        if (item.dueAt != null) {
                            DropdownMenuItem(
                                text = { Text("Remove reminder") },
                                onClick = {
                                    menuOpen = false
                                    Store.setReminder(item.id, null)
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(if (item.gatesDoom) "Don't require before doom" else "Require before doom") },
                            onClick = {
                                menuOpen = false
                                Store.setGatesDoom(item.id, !item.gatesDoom)
                            },
                        )
                    }
                    val other = if (item.mode == Mode.DOOM) Mode.ACTION else Mode.DOOM
                    DropdownMenuItem(
                        text = { Text(if (other == Mode.ACTION) "Move to Action" else "Move to Doom") },
                        onClick = {
                            menuOpen = false
                            Store.moveItem(item.id, other)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        onClick = {
                            menuOpen = false
                            Store.deleteItem(item.id)
                        },
                    )
                }
            }
        }
    }

    if (editing) EditItemDialog(item) { editing = false }
}

/** Edit an item's description, note text and link. Screenshots stay attached as they are. */
@Composable
fun EditItemDialog(item: Item, onDismiss: () -> Unit) {
    var description by remember { mutableStateOf(item.description) }
    // Shared links often arrive as the whole note text; don't show the URL twice.
    var content by remember { mutableStateOf(if (item.content.trim() == item.url) "" else item.content) }
    var link by remember { mutableStateOf(item.url.orEmpty()) }
    val hasSomething = description.isNotBlank() || content.isNotBlank() || link.isNotBlank() || item.imagePath != null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit item") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Note") },
                    minLines = 2,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it },
                    label = { Text("Link") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = hasSomething,
                onClick = {
                    val url = link.trim().takeIf { it.isNotEmpty() }?.let { normalizeLink(it) }
                    Store.editItem(item.id, description.trim(), content.trim(), url)
                    onDismiss()
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun AddItemDialog(mode: Mode, onDismiss: () -> Unit) {
    var description by remember { mutableStateOf("") }
    var link by remember { mutableStateOf("") }
    var dueAt by remember { mutableStateOf<Long?>(null) }
    var gatesDoom by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val requestNotifications = rememberNotificationPermissionRequest()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (mode == Mode.DOOM) "Save for doom time" else "New action item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (mode == Mode.ACTION) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = gatesDoom, onCheckedChange = { gatesDoom = it })
                        Text("Must be done before doom time", style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            pickDateTime(context, dueAt) { time ->
                                requestNotifications()
                                dueAt = time
                            }
                        }) {
                            Text(dueAt?.let { "⏰ " + formatDate(it) } ?: "⏰ Remind me…")
                        }
                        if (dueAt != null) {
                            TextButton(onClick = { dueAt = null }) { Text("Clear") }
                        }
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("What is it?") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it },
                    label = { Text("Link (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = description.isNotBlank() || link.isNotBlank(),
                onClick = {
                    val url = link.trim().takeIf { it.isNotEmpty() }?.let { normalizeLink(it) }
                    Store.addItem(
                        mode, description.trim(), "", url, null,
                        dueAt = if (mode == Mode.ACTION) dueAt else null,
                        gatesDoom = mode == Mode.ACTION && gatesDoom,
                    )
                    onDismiss()
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
