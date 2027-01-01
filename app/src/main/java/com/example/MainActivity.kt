package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.ContinueApp
import com.example.ui.ContinueViewModel
import com.example.ui.Outside
import com.example.ui.Screen
import com.example.ui.theme.ContinueTheme
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private val viewModel: ContinueViewModel by viewModels { ContinueViewModel.Factory(application) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setRecentsScreenshotEnabled(false)
        if (savedInstanceState == null) handle(intent)
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val viewer = state.screen as? Screen.Viewer
            val onPicture = viewer?.steps?.getOrNull(viewer.index)?.part?.imageFile != null ||
                (state.screen as? Screen.Done)?.ending?.imageFile != null
            val dark = state.settings.nightAmberMode || onPicture
            LaunchedEffect(dark) {
                val clear = Color.Transparent.toArgb()
                val style = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
                enableEdgeToEdge(style, style)
            }
            LaunchedEffect(state.leaving) {
                if (state.leaving) {
                    moveTaskToBack(true)
                    viewModel.left()
                }
            }
            ContinueTheme(nightAmberMode = state.settings.nightAmberMode) {
                ContinueApp(state, viewModel, outside())
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    private fun handle(intent: Intent) {
        // Reopening from Recents repeats the old intent. That must not open a card or share again.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        when (intent.action) {
            ACTION_OPEN_SLOT -> intent.data?.schemeSpecificPart?.let { viewModel.showFuture(it, fromReminder = true) }
            Intent.ACTION_SEND -> {
                val image = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (image != null) viewModel.receiveImages(listOf(image)) else if (!text.isNullOrBlank()) viewModel.openPaste(null, text)
            }
            Intent.ACTION_SEND_MULTIPLE ->
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let(viewModel::receiveImages)
        }
    }

    /** Everything that needs another app: the photo picker, files and the notification permission. */
    @androidx.compose.runtime.Composable
    private fun outside(): Outside {
        var target by rememberSaveable { mutableStateOf("") }
        val many = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(30)) { uris ->
            if (uris.isNotEmpty()) {
                if (target.startsWith("slot:")) viewModel.addImageSet(target.drop(5), uris) else viewModel.addImagesTo(target.drop(4), uris)
            }
        }
        val one = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                if (target.startsWith("part:")) viewModel.setPartImage(target.drop(5), uri) else viewModel.setSlotPhoto(target.drop(6), uri)
            }
        }
        val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { it?.let(viewModel::export) }
        val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(viewModel::import) }
        val allow = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.refresh() }
        val images = PickVisualMediaRequest.Builder()
            .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly)
            .setOrderedSelection(true)
            .build()
        return Outside(
            imagesForSlot = { target = "slot:$it"; many.launch(images) },
            imagesForSet = { target = "set:$it"; many.launch(images) },
            imageForPart = { target = "part:$it"; one.launch(images) },
            photoForSlot = { target = "photo:$it"; one.launch(images) },
            export = { export.launch("continue-private-${LocalDate.now()}.zip") },
            import = { import.launch(arrayOf("application/zip", "application/json", "application/octet-stream", "text/plain")) },
            askForNotifications = { allow.launch(Manifest.permission.POST_NOTIFICATIONS) },
            notificationSettings = {
                startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
            }
        )
    }

    companion object { const val ACTION_OPEN_SLOT = "app.continu3.OPEN_SLOT" }
}
