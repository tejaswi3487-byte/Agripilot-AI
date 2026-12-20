package com.smartagrocare.ai.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.smartagrocare.ai.data.ScanRepository
import com.smartagrocare.ai.data.db.ScanRecord
import com.smartagrocare.ai.data.db.SensorReading
import com.smartagrocare.ai.engine.Advisory
import com.smartagrocare.ai.engine.AdvisoryEngine
import com.smartagrocare.ai.engine.QuestionChip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AdvisoryScreen(languageTag: String, onStartScan: () -> Unit) {
    val context = LocalContext.current
    val repository = remember(context) { ScanRepository(context) }
    val scans by repository.scans.collectAsStateWithLifecycle(initialValue = emptyList())
    val sensorFlow = remember(repository) { repository.latestSensorReading() }
    val latestSensor by sensorFlow.collectAsStateWithLifecycle(initialValue = null)
    val scan = scans.firstOrNull()

    if (scan == null) {
        EmptyAdvisory(onStartScan = onStartScan)
    } else {
        AdvisoryContent(
            scan = scan,
            languageTag = languageTag,
            repository = repository,
            sensor = latestSensor,
        )
    }
}

@Composable
private fun EmptyAdvisory(onStartScan: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Filled.MenuBook,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(64.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.history_empty),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.history_empty_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onStartScan,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            Text(stringResource(R.string.start_scan), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun AdvisoryContent(
    scan: ScanRecord,
    languageTag: String,
    repository: ScanRepository,
    sensor: SensorReading?,
) {
    val context = LocalContext.current
    val isHindi = languageTag.startsWith("hi")
    val crop = if (isHindi) scan.cropHi else scan.cropEn
    val disease = if (isHindi) scan.diseaseHi else scan.diseaseEn

    var advisory by remember(scan.id, languageTag, sensor?.id) { mutableStateOf<Advisory?>(null) }
    var saved by remember(scan.id, languageTag, sensor?.id) { mutableStateOf(false) }
    var ttsMessage by remember { mutableStateOf<String?>(null) }
    var answers by remember(scan.id, languageTag, sensor?.id) { mutableStateOf<List<Pair<String, String>>>(emptyList()) }

    val prefs = remember(context) { AppPrefs(context) }
    val settings by prefs.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    var autoPlayed by remember(scan.id, languageTag, sensor?.id) { mutableStateOf(false) }
    val speaker = remember { TtsSpeaker(context) }
    DisposableEffect(Unit) {
        onDispose { speaker.shutdown() }
    }

    val fallbackMsg = stringResource(R.string.tts_fallback)
    val unavailableMsg = stringResource(R.string.tts_unavailable)
    val doseLabel = stringResource(R.string.q_dose)
    val organicLabel = stringResource(R.string.q_organic)
    val nextCropLabel = stringResource(R.string.q_next)

    LaunchedEffect(scan.id, languageTag, sensor?.id) {
        advisory = null
        saved = false
        val generated = withContext(Dispatchers.Default) {
            AdvisoryEngine.generate(context, scan, languageTag, sensor)
        }
        advisory = generated
        saved = withContext(Dispatchers.IO) {
            try {
                repository.saveAdvisoryIfMissing(scan.id, languageTag, generated.fullText)
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    LaunchedEffect(speaker.isUnavailable) {
        if (speaker.isUnavailable) ttsMessage = unavailableMsg
    }

    val loadedAdvisory = advisory
    LaunchedEffect(loadedAdvisory, speaker.isReady, settings.ttsAutoplay) {
        if (loadedAdvisory != null && settings.ttsAutoplay && speaker.isReady && !autoPlayed) {
            autoPlayed = true
            val usedFallback = speaker.speak(loadedAdvisory.fullText, languageTag)
            if (usedFallback) ttsMessage = fallbackMsg
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(
            text = "$crop · $disease",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "${scan.cropEn} · ${scan.diseaseEn}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))

        val current = advisory
        if (current == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.advisory_loading),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        } else {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    current.sections.forEachIndexed { index, section ->
                        Text(
                            text = section.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = section.body,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (index < current.sections.lastIndex) {
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            Button(
                onClick = {
                    if (speaker.isSpeaking) {
                        speaker.stop()
                    } else {
                        val usedFallback = speaker.speak(current.fullText, languageTag)
                        if (speaker.isUnavailable) {
                            ttsMessage = unavailableMsg
                        } else if (usedFallback) {
                            ttsMessage = fallbackMsg
                        } else {
                            ttsMessage = null
                        }
                    }
                },
                enabled = !speaker.isUnavailable,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.VolumeUp,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(if (speaker.isSpeaking) R.string.stop else R.string.listen),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            ttsMessage?.let { message ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (saved) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.advisory_saved),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.ask_questions),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChipItem(
                    label = doseLabel,
                    onClick = {
                        val answer = AdvisoryEngine.answer(current, QuestionChip.DOSE)
                        answers = answers + (doseLabel to answer)
                    },
                )
                ChipItem(
                    label = organicLabel,
                    onClick = {
                        val answer = AdvisoryEngine.answer(current, QuestionChip.ORGANIC)
                        answers = answers + (organicLabel to answer)
                    },
                )
                ChipItem(
                    label = nextCropLabel,
                    onClick = {
                        val answer = AdvisoryEngine.answer(current, QuestionChip.NEXT_CROP)
                        answers = answers + (nextCropLabel to answer)
                    },
                )
            }
            Spacer(Modifier.height(8.dp))

            answers.forEach { (question, answer) ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = question,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = answer,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChipItem(label: String, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
            )
        },
    )
}
