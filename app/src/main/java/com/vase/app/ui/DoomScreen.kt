package com.vase.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.vase.app.data.DoomTimer
import com.vase.app.data.Item
import com.vase.app.data.Mode
import com.vase.app.data.Store
import com.vase.app.data.Timers
import java.time.LocalDate
import java.time.ZoneId

/** Edit these to change the quick links in the doom browser. */
private val QUICK_LINKS = listOf(
    "Zvi" to "https://thezvi.substack.com",
    "LessWrong" to "https://www.lesswrong.com",
    "METR" to "https://metr.org",
)

private enum class Phase { READY, RUNNING, LOCKED }

private fun DoomTimer.State.phase(): Phase = when (this) {
    DoomTimer.State.Ready -> Phase.READY
    is DoomTimer.State.Running -> Phase.RUNNING
    DoomTimer.State.Locked -> Phase.LOCKED
}

@Composable
fun DoomScreen() {
    val nowState = rememberNowState()
    fun currentState() = Timers.doom.state(maxOf(nowState.value, Timers.lastChange))

    // Only switches when the phase changes, not on every tick of the clock.
    val phase by remember { derivedStateOf { currentState().phase() } }
    val data by Store.data.collectAsState()
    val queued = remember(data.items) { data.items.filter { it.mode == Mode.DOOM && !it.done } }
    val blockers = remember(data.items) { data.items.filter { it.mode == Mode.ACTION && it.gatesDoom && !it.done } }
    var showAdd by remember { mutableStateOf(false) }

    when (phase) {
        Phase.RUNNING -> DoomSession(
            remainingMs = { (currentState() as? DoomTimer.State.Running)?.remainingMs ?: 0L },
            queued = queued,
        )
        Phase.READY -> DoomGate(queued, blockers, locked = false, nowState = nowState, onAdd = { showAdd = true })
        Phase.LOCKED -> DoomGate(queued, blockers, locked = true, nowState = nowState, onAdd = { showAdd = true })
    }

    if (showAdd) AddItemDialog(Mode.DOOM) { showAdd = false }
}

/**
 * Shown before the hour starts and after it ends. Saved doom items are listed by
 * description only, so the content itself waits for doom time.
 */
@Composable
private fun DoomGate(
    queued: List<Item>,
    blockers: List<Item>,
    locked: Boolean,
    nowState: State<Long>,
    onAdd: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Doom mode", style = MaterialTheme.typography.headlineMedium)
                    if (locked) {
                        Text("Done for today.", style = MaterialTheme.typography.titleLarge)
                        UnlockCountdown(nowState)
                    } else {
                        Text(
                            "One hour a day to read about AI risk. Once started, the hour keeps running. " +
                                "When it ends, or when you stop it, Doom mode locks until midnight.",
                        )
                        if (blockers.isNotEmpty()) {
                            ElevatedCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp)) {
                                    Text(
                                        "🔒 Clear these first",
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
                                    )
                                    blockers.forEach { task ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Checkbox(
                                                checked = false,
                                                onCheckedChange = { Store.setItemDone(task.id, true) },
                                            )
                                            Text(
                                                task.label(),
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Button(
                            onClick = { Timers.startDoom() },
                            enabled = blockers.isEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (blockers.isEmpty()) "Start today's doom hour" else "Locked until your tasks are done")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (queued.isEmpty()) "Nothing saved for doom time." else "Saved for doom time (${queued.size})",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            items(queued, key = { it.id }) { item ->
                Text(
                    "• " + item.previewLabel(),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        FloatingActionButton(
            onClick = onAdd,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        ) {
            Icon(Icons.Default.Add, contentDescription = "Save something for doom time")
        }
    }
}

@Composable
private fun UnlockCountdown(nowState: State<Long>) {
    val now by nowState
    val midnight = LocalDate.now().plusDays(1)
        .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    Text(
        "Doom mode unlocks at midnight, in ${formatDuration(midnight - now)}. " +
            "Anything you stumble upon until then, save it here and it will wait for you.",
    )
}

@Composable
private fun DoomSession(remainingMs: () -> Long, queued: List<Item>) {
    val context = LocalContext.current
    val pageBackground = MaterialTheme.colorScheme.surface.toArgb()
    val address = remember { mutableStateOf("") }
    val canGoBack = remember { mutableStateOf(false) }
    val loadProgress = remember { mutableIntStateOf(100) }

    // The WebView is only created when the first page is opened, so starting the hour is instant
    // and there is never an empty, unpainted WebView on screen.
    var webView by remember { mutableStateOf<WebView?>(null) }
    var showHome by remember { mutableStateOf(true) }
    var showSaved by remember { mutableStateOf(false) }
    var confirmStop by remember { mutableStateOf(false) }
    var openImage by remember { mutableStateOf<String?>(null) }

    fun open(url: String) {
        val view = webView ?: createDoomWebView(context, pageBackground, address, canGoBack, loadProgress)
            .also { webView = it }
        address.value = url
        loadProgress.intValue = 0
        view.loadUrl(url)
        showHome = false
        showSaved = false
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.apply {
                stopLoading()
                destroy()
            }
        }
    }

    BackHandler(enabled = showSaved) { showSaved = false }
    BackHandler(enabled = !showSaved && !showHome && webView != null) {
        if (canGoBack.value) webView?.goBack() else showHome = true
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TimeLeft(remainingMs, Modifier.weight(1f))
            if (!showHome || showSaved) {
                TextButton(onClick = {
                    showHome = true
                    showSaved = false
                }) { Text("Home") }
            }
            TextButton(onClick = { showSaved = !showSaved }) {
                Text(if (showSaved) "Back" else "Saved (${queued.size})")
            }
            TextButton(onClick = { confirmStop = true }) { Text("Stop") }
        }
        LinearProgressIndicator(
            progress = { (remainingMs().toFloat() / DoomTimer.SESSION_MS).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
        )
        if (!showSaved) {
            AddressBar(
                current = if (showHome) "" else address.value,
                showQuickLinks = !showHome,
                onGo = { open(toBrowserUrl(it)) },
            )
        }
        if (!showHome && !showSaved && loadProgress.intValue < 100) {
            LinearProgressIndicator(
                progress = { loadProgress.intValue / 100f },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            // Once created, the WebView stays in place (covered by Home or Saved when they are open)
            // so the page and its history survive switching back and forth.
            webView?.let { view -> AndroidView(factory = { view }, modifier = Modifier.fillMaxSize()) }
            if (showHome && !showSaved) {
                Surface(Modifier.fillMaxSize()) {
                    StartPage(queued, onOpen = { open(it) }, onOpenImage = { openImage = it })
                }
            }
            if (showSaved) {
                Surface(Modifier.fillMaxSize()) {
                    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                        if (queued.isEmpty()) {
                            item { Text("Nothing saved yet.", Modifier.padding(20.dp)) }
                        }
                        items(queued, key = { it.id }) { item ->
                            ItemCard(item, onOpenLink = { open(it) }, onOpenImage = { openImage = it })
                        }
                    }
                }
            }
        }
    }

    if (confirmStop) {
        AlertDialog(
            onDismissRequest = { confirmStop = false },
            title = { Text("Stop for today?") },
            text = { Text("Doom mode will stay locked until midnight. You can't restart it today.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmStop = false
                    Timers.stopDoom()
                }) { Text("Stop") }
            },
            dismissButton = { TextButton(onClick = { confirmStop = false }) { Text("Keep reading") } },
        )
    }

    openImage?.let { path -> ImageViewer(path) { openImage = null } }
}

/** The only part of the session screen that redraws every second. */
@Composable
private fun TimeLeft(remainingMs: () -> Long, modifier: Modifier) {
    Text(
        "${formatDuration(remainingMs())} left",
        style = MaterialTheme.typography.titleMedium,
        modifier = modifier,
    )
}

/** What the doom browser shows before any page is open: quick links, then everything saved. */
@Composable
private fun StartPage(queued: List<Item>, onOpen: (String) -> Unit, onOpenImage: (String) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp)) {
        item {
            Text(
                "Quick links",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }
        items(QUICK_LINKS, key = { it.second }) { (label, url) ->
            OutlinedCard(
                onClick = { onOpen(url) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(label, style = MaterialTheme.typography.titleSmall)
                    Text(
                        url.removePrefix("https://"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            Text(
                if (queued.isEmpty()) "Nothing saved for doom time." else "Saved for doom time (${queued.size})",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 4.dp),
            )
        }
        items(queued, key = { it.id }) { item -> ItemCard(item, onOpenLink = onOpen, onOpenImage = onOpenImage) }
    }
}

@Composable
private fun AddressBar(current: String, showQuickLinks: Boolean, onGo: (String) -> Unit) {
    var text by remember(current) { mutableStateOf(current) }
    val focusManager = LocalFocusManager.current
    Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            singleLine = true,
            placeholder = { Text("Search or type an address") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = {
                if (text.isNotBlank()) {
                    onGo(text)
                    focusManager.clearFocus()
                }
            }),
            modifier = Modifier.fillMaxWidth(),
        )
        if (showQuickLinks) Row {
            QUICK_LINKS.forEach { (label, url) ->
                TextButton(onClick = {
                    onGo(url)
                    focusManager.clearFocus()
                }) { Text(label) }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createDoomWebView(
    context: Context,
    backgroundColor: Int,
    address: MutableState<String>,
    canGoBack: MutableState<Boolean>,
    loadProgress: MutableIntState,
): WebView = WebView(context).apply {
    // Matches the app background instead of flashing black or white before the first paint.
    setBackgroundColor(backgroundColor)
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    webChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) {
            loadProgress.intValue = newProgress
        }
    }
    webViewClient = object : WebViewClient() {
        // Keep http(s) pages inside the doom browser; block app/intent links.
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val scheme = request.url.scheme ?: return true
            return scheme != "http" && scheme != "https"
        }

        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
            super.onPageStarted(view, url, favicon)
            if (url != null) address.value = url
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
            super.doUpdateVisitedHistory(view, url, isReload)
            address.value = url.orEmpty()
            canGoBack.value = view.canGoBack()
        }
    }
}
