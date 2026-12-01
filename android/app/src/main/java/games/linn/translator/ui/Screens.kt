package games.linn.translator.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import games.linn.translator.engine.Direction
import games.linn.translator.engine.Lang

@Composable
fun StatusBanner(state: UiState, onRetry: () -> Unit, onDownload: () -> Unit) {
    when (val s = state.status) {
        ModelStatus.Loading -> Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.size(8.dp))
            Text("Modelle werden geladen … / Завантаження моделей …")
        }
        is ModelStatus.Missing -> Card(Modifier.fillMaxWidth().padding(12.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text("Sprachmodelle fehlen · Мовні моделі відсутні", fontWeight = FontWeight.Bold)
                if (s.canDownload) {
                    Text("Einmaliger Download, danach komplett offline. WLAN empfohlen.\n" +
                        "Одноразове завантаження, далі повністю офлайн. Рекомендовано Wi‑Fi.",
                        style = MaterialTheme.typography.bodySmall)
                    Button(onClick = onDownload) { Text("Herunterladen · Завантажити") }
                } else {
                    Text("Kopieren nach:\n${s.path}", style = MaterialTheme.typography.bodySmall)
                    Text(s.items.joinToString(), style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = onRetry) { Text("Erneut prüfen") }
            }
        }
        is ModelStatus.Downloading -> Column(Modifier.fillMaxWidth().padding(12.dp)) {
            val pct = if (s.total > 0) s.done.toFloat() / s.total else 0f
            Text("Download ${"%.0f".format(pct * 100)} % · ${s.done / 1_000_000} / ${s.total / 1_000_000} MB")
            LinearProgressIndicator(progress = { pct }, modifier = Modifier.fillMaxWidth())
            Text(s.file, style = MaterialTheme.typography.labelSmall)
        }
        is ModelStatus.Failed -> Card(Modifier.fillMaxWidth().padding(12.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text("Fehler beim Laden", fontWeight = FontWeight.Bold)
                Text(s.message, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onRetry) { Text("Erneut versuchen") }
            }
        }
        ModelStatus.Ready -> if (!state.speechReady) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

@Composable
fun DirectionBar(direction: Direction, onSwap: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("${direction.source.flag} ${direction.source.label}", Modifier.weight(1f), textAlign = TextAlign.Center)
        FilledTonalButton(onClick = onSwap) { Text("⇄", fontSize = 20.sp) }
        Text("${direction.target.flag} ${direction.target.label}", Modifier.weight(1f), textAlign = TextAlign.Center)
    }
}

@Composable
fun TextScreen(state: UiState, vm: TranslatorViewModel, onCamera: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize()) {
        DirectionBar(state.direction, vm::swap)
        OutlinedTextField(
            value = state.input,
            onValueChange = vm::setInput,
            modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp).padding(horizontal = 12.dp),
            placeholder = { Text(if (state.direction.source == Lang.UK) "Введіть текст …" else "Text eingeben …") },
            textStyle = MaterialTheme.typography.bodyLarge,
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MicButton(state, state.direction.source, vm, speak = false)
            FilledTonalButton(onClick = onCamera) { Text("📷") }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = vm::clear) { Text("✕") }
        }
        Card(Modifier.fillMaxWidth().heightIn(min = 120.dp).padding(horizontal = 12.dp)) {
            Column(Modifier.padding(12.dp)) {
                if (state.translating || state.transcribing) LinearProgressIndicator(Modifier.fillMaxWidth())
                SelectionContainer {
                    Text(state.output, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.verticalScroll(rememberScrollState()))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(onClick = { vm.speak() }, enabled = state.speechReady && state.output.isNotBlank()) {
                Text(if (state.speaking) "■" else "🔊")
            }
            FilledTonalButton(onClick = { copy(context, state.output); vm.commitToHistory() }, enabled = state.output.isNotBlank()) { Text("Kopieren") }
            Spacer(Modifier.weight(1f))
            Text(state.timing, style = MaterialTheme.typography.labelSmall)
        }
        Text("Verlauf", Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.titleSmall)
        LazyColumn(Modifier.weight(1f)) {
            items(state.history) { h ->
                Column(Modifier.fillMaxWidth().clickable { vm.restore(h) }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Text(h.source, maxLines = 2, style = MaterialTheme.typography.bodyMedium)
                    Text(h.target, maxLines = 2, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
fun MicButton(state: UiState, lang: Lang, vm: TranslatorViewModel, speak: Boolean, big: Boolean = false) {
    val active = state.listening == lang
    val colors = if (active) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
    else ButtonDefaults.buttonColors()
    Button(
        onClick = { vm.listen(lang, speak) },
        enabled = state.speechReady && (state.listening == null || active) && !state.transcribing,
        colors = colors,
        modifier = if (big) Modifier.fillMaxWidth().height(72.dp) else Modifier,
    ) {
        Text(if (active) "■ ${lang.flag}  ${"▮".repeat((state.level * 8).toInt().coerceIn(0, 8))}" else "🎤 ${lang.flag}",
            fontSize = if (big) 22.sp else 16.sp)
    }
}

/** Face-to-face mode: the top half is rotated for the person opposite. */
@Composable
fun ConversationScreen(state: UiState, vm: TranslatorViewModel) {
    Column(Modifier.fillMaxSize()) {
        Half(state, vm, Lang.UK, Modifier.weight(1f).rotate(180f))
        Box(Modifier.fillMaxWidth().height(2.dp).background(MaterialTheme.colorScheme.outline))
        Half(state, vm, Lang.DE, Modifier.weight(1f))
    }
}

@Composable
private fun Half(state: UiState, vm: TranslatorViewModel, lang: Lang, modifier: Modifier) {
    // Each side reads the text in its own language: what it said, or what the other side said translated.
    val mine = when {
        state.direction.source == lang -> state.input
        else -> state.output
    }
    Column(modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Text(lang.label, style = MaterialTheme.typography.labelLarge)
        Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)).padding(12.dp)) {
            Text(mine, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.verticalScroll(rememberScrollState()))
            if (state.transcribing || state.translating) CircularProgressIndicator(Modifier.align(Alignment.TopEnd).size(18.dp), strokeWidth = 2.dp)
        }
        MicButton(state, lang, vm, speak = true, big = true)
    }
}

@Composable
fun ErrorLine(message: String?, onDismiss: () -> Unit) {
    if (message == null) return
    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.errorContainer).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(message, Modifier.weight(1f), color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
        Box(Modifier.size(28.dp).background(MaterialTheme.colorScheme.error, CircleShape).clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center) { Text("✕", color = MaterialTheme.colorScheme.onError) }
    }
}

private fun copy(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("translation", text))
}
