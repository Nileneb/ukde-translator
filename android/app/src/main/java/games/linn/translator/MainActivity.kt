package games.linn.translator

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import games.linn.translator.input.CameraScreen
import games.linn.translator.ui.ConversationScreen
import games.linn.translator.ui.ErrorLine
import games.linn.translator.ui.StatusBanner
import games.linn.translator.ui.TextScreen
import games.linn.translator.ui.TranslatorViewModel

class MainActivity : ComponentActivity() {
    private val vm: TranslatorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleShare(intent)
        setContent { AppTheme { App(vm) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    private fun handleShare(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND) intent.getStringExtra(Intent.EXTRA_TEXT)?.let(vm::setInput)
    }
}

private val Blue = Color(0xFF0057B7)
private val Yellow = Color(0xFFFFD700)

@Composable
private fun AppTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme()) darkColorScheme(primary = Yellow, secondary = Color(0xFF7FB2FF))
    else lightColorScheme(primary = Blue, secondary = Color(0xFFB38F00))
    MaterialTheme(colorScheme = scheme) { Surface(Modifier.fillMaxSize(), content = content) }
}

@Composable
private fun App(vm: TranslatorViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current

    var pendingTab by rememberSaveable { mutableIntStateOf(-1) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && pendingTab >= 0) tab = pendingTab
        pendingTab = -1
    }
    fun open(target: Int, perm: String?) {
        if (perm == null || ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED) tab = target
        else { pendingTab = target; permission.launch(perm) }
    }
    val micGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) { if (!micGranted) micPermission.launch(Manifest.permission.RECORD_AUDIO) }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        PrimaryTabRow(selectedTabIndex = tab) {
            Tab(tab == 0, { open(0, null) }, text = { Text("Text") })
            Tab(tab == 1, { open(1, Manifest.permission.RECORD_AUDIO) }, text = { Text("Gespräch · Розмова") })
            Tab(tab == 2, { open(2, Manifest.permission.CAMERA) }, text = { Text("Kamera") })
        }
        StatusBanner(state, vm::loadModels, vm::downloadModels)
        ErrorLine(state.error, vm::dismissError)
        when (tab) {
            0 -> TextScreen(state, vm, onCamera = { open(2, Manifest.permission.CAMERA) })
            1 -> ConversationScreen(state, vm)
            2 -> CameraScreen(
                label = state.direction.source.label,
                onCaptured = { vm.recognize(it); tab = 0 },
                onError = vm::showError,
            )
        }
    }
}
