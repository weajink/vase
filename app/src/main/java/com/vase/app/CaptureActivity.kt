package com.vase.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.lifecycle.lifecycleScope
import com.vase.app.data.Images
import com.vase.app.data.Mode
import com.vase.app.data.Store
import com.vase.app.ui.VaseTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SharedContent(
    val text: String?,
    val subject: String?,
    val url: String?,
    val imageUri: Uri?,
    val mimeType: String?,
) {
    val isEmpty: Boolean get() = text.isNullOrBlank() && imageUri == null
}

/**
 * The little "Save to Vase" sheet. Opens when you share a screenshot, image, link or text
 * to Vase from any app, and also for quick notes (Quick Settings tile / app shortcut).
 */
class CaptureActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val shared = parse(intent)
        setContent {
            VaseTheme {
                CaptureSheet(
                    shared = shared,
                    onCancel = { finish() },
                    onSave = { mode, description -> save(shared, mode, description) },
                )
            }
        }
    }

    private fun save(shared: SharedContent, mode: Mode, description: String) {
        lifecycleScope.launch {
            val imagePath = shared.imageUri?.let { uri ->
                withContext(Dispatchers.IO) { Images.copyToStore(this@CaptureActivity, uri, shared.mimeType) }
            }
            if (shared.imageUri != null && imagePath == null) {
                Toast.makeText(this@CaptureActivity, "Couldn't copy the image", Toast.LENGTH_SHORT).show()
            }
            Store.addItem(mode, description, shared.text.orEmpty().trim(), shared.url, imagePath)
            val message = if (mode == Mode.DOOM) "Saved for doom time" else "Saved to Action"
            Toast.makeText(this@CaptureActivity, message, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    companion object {
        const val ACTION_QUICK_NOTE = "com.vase.app.QUICK_NOTE"
        private val URL_REGEX = Regex("""https?://\S+""")

        fun parse(intent: Intent?): SharedContent {
            if (intent == null || intent.action != Intent.ACTION_SEND) {
                return SharedContent(null, null, null, null, null)
            }
            val type = intent.type
            val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
            val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
            val uri: Uri? = if (type?.startsWith("image/") == true) {
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
            } else {
                null
            }
            val url = text?.let { URL_REGEX.find(it)?.value }
            return SharedContent(text, subject, url, uri, type)
        }
    }
}

@Composable
private fun CaptureSheet(
    shared: SharedContent,
    onCancel: () -> Unit,
    onSave: (Mode, String) -> Unit,
) {
    val context = LocalContext.current
    var description by remember { mutableStateOf(shared.subject.orEmpty()) }
    var saving by remember { mutableStateOf(false) }
    val preview by produceState<ImageBitmap?>(null, shared.imageUri) {
        val uri = shared.imageUri ?: return@produceState
        value = withContext(Dispatchers.IO) { Images.decodeUri(context, uri, 900)?.asImageBitmap() }
    }
    val canSave = !saving && (description.isNotBlank() || !shared.isEmpty)

    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center,
    ) {
        Card(Modifier.padding(20.dp).fillMaxWidth()) {
            Column(
                Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    if (shared.isEmpty) "Quick note" else "Save to Vase",
                    style = MaterialTheme.typography.titleLarge,
                )
                preview?.let {
                    Image(
                        bitmap = it,
                        contentDescription = "Screenshot preview",
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Fit,
                    )
                }
                shared.text?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Where should it go?", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        enabled = canSave,
                        onClick = {
                            saving = true
                            onSave(Mode.DOOM, description.trim())
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("Doom") }
                    Button(
                        enabled = canSave,
                        onClick = {
                            saving = true
                            onSave(Mode.ACTION, description.trim())
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("Action") }
                }
                TextButton(onClick = onCancel, modifier = Modifier.align(Alignment.End)) { Text("Cancel") }
            }
        }
    }
}
