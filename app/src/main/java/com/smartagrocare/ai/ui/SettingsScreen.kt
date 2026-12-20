package com.smartagrocare.ai.ui

import android.os.StatFs
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartagrocare.ai.R
import com.smartagrocare.ai.data.AppPrefs
import com.smartagrocare.ai.data.AppSettings
import com.smartagrocare.ai.engine.DetectorProvider
import com.smartagrocare.ai.data.ScanRepository
import com.smartagrocare.ai.engine.ModelStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

@Composable
fun SettingsScreen(languageTag: String) {
    val context = LocalContext.current
    val prefs = remember(context) { AppPrefs(context) }
    val settings by prefs.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val scope = rememberCoroutineScope()
    val language = languageTag
    val currentLanguageName = languageName(language)

    var showLanguageDialog by rememberSaveable { mutableStateOf(false) }
    var showModelDialog by rememberSaveable { mutableStateOf(false) }
    var showVoicePicker by rememberSaveable { mutableStateOf(false) }
    var showResetConfirm by rememberSaveable { mutableStateOf(false) }
    var showFeedback by rememberSaveable { mutableStateOf(false) }
    var showTutorial by rememberSaveable { mutableStateOf(false) }

    // Dialog text is captured here, because dialogs do not inherit the app language.
    val chooseLanguageTitle = stringResource(R.string.choose_language)
    val closeLabel = stringResource(R.string.close)
    val manageTitle = stringResource(R.string.manage_models)
    val manageBody = stringResource(R.string.manage_models_body)

    var hasModel by remember { mutableStateOf(DetectorProvider.hasModel(context)) }
    var modelInstalled by remember { mutableStateOf(ModelStore.isInstalled(context)) }
    var downloadState by remember { mutableStateOf<ModelStore.DownloadState>(ModelStore.DownloadState.Idle) }
    var modelSize by remember { mutableStateOf(ModelStore.installedSizeText(context)) }
    var modelHash by remember { mutableStateOf<String?>(null) }
    val voices = remember { try { TtsSpeaker(context.applicationContext).availableVoices() } catch (_: Throwable) { emptyList<String>() } }

    LaunchedEffect(modelInstalled) {
        modelSize = ModelStore.installedSizeText(context)
        modelHash = withContext(Dispatchers.IO) { ModelStore.sha256(context)?.take(16) }
    }
    val storageText by produceState<Pair<String, String>?>(initialValue = null) {
        value = withContext(Dispatchers.IO) {
            try {
                val filesDir = context.filesDir
                val used = filesDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                val stat = StatFs(filesDir.path)
                val free = max(stat.availableBytes, 0L)
                "%.1f MB".format(used / 1048576.0) to "%.0f MB".format(free / 1048576.0)
            } catch (_: Throwable) {
                null
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.displayLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(12.dp))

        // Language
        SettingsCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.language_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = currentLanguageName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = { showLanguageDialog = true },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
            ) {
                Text(stringResource(R.string.change_language), style = MaterialTheme.typography.labelLarge)
            }
        }
        Spacer(Modifier.height(10.dp))

        // Font size
        SettingsCard {
            Text(
                text = stringResource(R.string.font_size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("S", "M", "L", "XL").forEach { size ->
                    val selected = settings.fontScale == size
                    FilterChip(
                        selected = selected,
                        onClick = { scope.launch { prefs.setFontScale(size) } },
                        label = {
                            Text(
                                text = size,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            )
                        },
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.font_preview),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(10.dp))

        // AI model
        SettingsCard {
            Text(
                text = stringResource(R.string.model_section),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.tier_label),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "auto" to R.string.tier_auto,
                    "light" to R.string.tier_light,
                    "full" to R.string.tier_full,
                ).forEach { (key, labelRes) ->
                    val selected = settings.modelTier == key
                    FilterChip(
                        selected = selected,
                        onClick = { scope.launch { prefs.setModelTier(key) } },
                        label = {
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        },
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(if (hasModel) R.string.model_found else R.string.model_missing),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            storageText?.let { (used, free) ->
                Text(
                    text = stringResource(R.string.storage_used, used),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Text(
                    text = stringResource(R.string.storage_free, free),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(6.dp))
            if (modelInstalled) {
                Text(
                    text = stringResource(R.string.model_download_done),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                modelSize?.let {
                    Text(
                        text = stringResource(R.string.model_size_label, it),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                modelHash?.let {
                    Text(
                        text = stringResource(R.string.model_sha_label, it),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { ModelStore.delete(context) }
                            if (ok) {
                                modelInstalled = false
                                hasModel = DetectorProvider.hasModel(context)
                                downloadState = ModelStore.DownloadState.Idle
                            }
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                ) {
                    Text(stringResource(R.string.model_delete_btn), style = MaterialTheme.typography.labelLarge)
                }
            } else {
                Text(
                    text = stringResource(R.string.model_download_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                val running = downloadState as? ModelStore.DownloadState.Running
                Button(
                    onClick = {
                        if (running != null) return@Button
                        scope.launch {
                            downloadState = ModelStore.DownloadState.Running(0, 0)
                            val result = ModelStore.download(context) { done, total ->
                                downloadState = ModelStore.DownloadState.Running(done, total)
                            }
                            if (result.isSuccess) {
                                downloadState = ModelStore.DownloadState.Done
                                modelInstalled = true
                                hasModel = DetectorProvider.hasModel(context)
                            } else {
                                downloadState = ModelStore.DownloadState.Failed(
                                    result.exceptionOrNull()?.message ?: "error",
                                )
                            }
                        }
                    },
                    enabled = running == null,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                ) {
                    Text(stringResource(R.string.model_download_btn), style = MaterialTheme.typography.labelLarge)
                }
                if (running != null) {
                    Spacer(Modifier.height(8.dp))
                    if (running.total > 0) {
                        LinearProgressIndicator(
                            progress = { running.percent / 100f },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.model_downloading, running.percent),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val failed = downloadState as? ModelStore.DownloadState.Failed
                if (failed != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.model_download_failed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        text = failed.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = { showModelDialog = true },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text(stringResource(R.string.manage_models), style = MaterialTheme.typography.labelLarge)
            }
        }
        Spacer(Modifier.height(10.dp))

        // Toggles
        SettingsCard {
            Text(
                text = stringResource(R.string.options_section),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            ToggleRow(
                label = stringResource(R.string.pest_detection),
                checked = settings.pestDetection,
                onChange = { scope.launch { prefs.setPestDetection(it) } },
            )
            ToggleRow(
                label = stringResource(R.string.tts_autoplay),
                checked = settings.ttsAutoplay,
                onChange = { scope.launch { prefs.setTtsAutoplay(it) } },
            )
            ToggleRow(
                label = stringResource(R.string.gps_label),
                checked = settings.gps,
                onChange = { scope.launch { prefs.setGps(it) } },
            )
            ToggleRow(
                label = stringResource(R.string.demo_mode),
                checked = settings.demoMode,
                onChange = { scope.launch { prefs.setDemoMode(it) } },
            )
            // Dark mode chips
            Text(text = "Dark mode", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("system", "light", "dark").forEach { m ->
                    FilterChip(selected = settings.darkMode == m, onClick = { scope.launch { prefs.setDarkMode(m) } }, label = { Text(m) })
                }
            }
            ToggleRow(label = "High contrast", checked = settings.highContrast, onChange = { scope.launch { prefs.setHighContrast(it) } })
            ToggleRow(label = "Color-blind friendly", checked = settings.colorBlind, onChange = { scope.launch { prefs.setColorBlind(it) } })
            ToggleRow(label = "Vibration feedback", checked = settings.vibration, onChange = { scope.launch { prefs.setVibration(it) } })
            ToggleRow(label = "Slow speech", checked = settings.slowSpeech, onChange = { scope.launch { prefs.setSlowSpeech(it) } })
            ToggleRow(label = "Large tap targets", checked = settings.largeTapTargets, onChange = { scope.launch { prefs.setLargeTapTargets(it) } })
            ToggleRow(label = "Continuous listening", checked = settings.continuousListening, onChange = { scope.launch { prefs.setContinuousListening(it) } })
            ToggleRow(label = "Low-battery mode", checked = settings.lowBatteryMode, onChange = { scope.launch { prefs.setLowBatteryMode(it) } })
            ToggleRow(label = "Read aloud by default", checked = settings.readAloudDefault, onChange = { scope.launch { prefs.setReadAloudDefault(it) } })
            ToggleRow(label = "Wake word", checked = settings.wakeWord, onChange = { scope.launch { prefs.setWakeWord(it) } })
            // TTS voice picker
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = { /* voice picker dialog below */ showVoicePicker = true }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text("TTS voice: ${if (settings.ttsVoice.isEmpty()) "Default" else settings.ttsVoice}")
            }
        }
        Spacer(Modifier.height(10.dp))

        // Data actions
        SettingsCard {
            Text(text = "Data", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = { showResetConfirm = true }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text("Reset all data")
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = { showFeedback = true }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text("Send feedback (offline)")
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = { showTutorial = true }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text("Show tutorial")
            }
        }
        Spacer(Modifier.height(10.dp))

        // About
        SettingsCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Eco,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp),
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.about_version),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.about_text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.about_credits),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.about_team),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.disclaimer),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(16.dp))
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text(chooseLanguageTitle, style = MaterialTheme.typography.titleLarge) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 340.dp)) {
                    items(SUPPORTED_LANGUAGES, key = { it.tag }) { lang ->
                        val selected = lang.tag == language
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showLanguageDialog = false
                                    scope.launch { prefs.setLanguage(lang.tag) }
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = lang.nativeName,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "  ${lang.englishName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text(closeLabel)
                }
            },
        )
    }

    if (showModelDialog) {
        AlertDialog(
            onDismissRequest = { showModelDialog = false },
            title = { Text(manageTitle, style = MaterialTheme.typography.titleLarge) },
            text = { Text(manageBody, style = MaterialTheme.typography.bodyLarge) },
            confirmButton = {
                TextButton(onClick = { showModelDialog = false }) {
                    Text(closeLabel)
                }
            },
        )
    }

    // Voice picker dialog
    if (showVoicePicker) {
        AlertDialog(
            onDismissRequest = { showVoicePicker = false },
            title = { Text("Choose TTS voice") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 340.dp)) {
                    items(listOf("") + voices) { v ->
                        Row(modifier = Modifier.fillMaxWidth().clickable { scope.launch { prefs.setTtsVoice(v); showVoicePicker = false } }.padding(vertical = 8.dp)) {
                            Text(if (v.isEmpty()) "Default" else v)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showVoicePicker = false }) { Text(closeLabel) } },
        )
    }
    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset all data?") },
            text = { Text("This deletes all scans, advisories, history and feedback.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            val repo = ScanRepository(context)
                            repo.deleteAllScans()
                            repo.feedbackDao.deleteAll() // may not exist? check
                        }
                    }
                    showResetConfirm = false
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text(closeLabel) } },
        )
    }
    if (showFeedback) {
        var fb by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showFeedback = false },
            title = { Text("Feedback") },
            text = { OutlinedTextField(value = fb, onValueChange = { fb = it }, modifier = Modifier.fillMaxWidth(), minLines = 3) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { withContext(Dispatchers.IO) { ScanRepository(context).addFeedback(fb) } }
                    showFeedback = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showFeedback = false }) { Text(closeLabel) } },
        )
    }
    if (showTutorial) {
        AlertDialog(
            onDismissRequest = { showTutorial = false },
            title = { Text("Tutorial") },
            text = { Text("1. Open Scan tab.\n2. Point camera at a leaf.\n3. Tap capture.\n4. View result and get advisory.\n5. Use Talk button for voice.") },
            confirmButton = { TextButton(onClick = { showTutorial = false }) { Text(closeLabel) } },
        )
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            content()
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
