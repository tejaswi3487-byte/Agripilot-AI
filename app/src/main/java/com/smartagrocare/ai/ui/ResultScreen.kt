package com.smartagrocare.ai.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.smartagrocare.ai.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartagrocare.ai.data.AppPrefs
import com.smartagrocare.ai.data.AppSettings
import com.smartagrocare.ai.data.ScanRepository
import com.smartagrocare.ai.data.db.SensorReading
import com.smartagrocare.ai.engine.ConfidenceLevel
import com.smartagrocare.ai.engine.DiseaseLibrary
import com.smartagrocare.ai.engine.ImagePreprocessor
import com.smartagrocare.ai.engine.DetectorProvider
import com.smartagrocare.ai.engine.ScoredPrediction
import com.smartagrocare.ai.engine.confidenceLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class ResultState(
    val bitmap: Bitmap? = null,
    val predictions: List<ScoredPrediction> = emptyList(),
    val isDemo: Boolean = false,
    val failed: Boolean = false,
    val saved: Boolean = false,
    val sensor: SensorReading? = null,
)

@Composable
fun ResultScreen(
    imagePath: String,
    languageTag: String,
    onGetAdvisory: () -> Unit,
    onRetake: () -> Unit,
) {
    val context = LocalContext.current
    val repository = remember(context) { ScanRepository(context) }
    val prefs = remember(context) { AppPrefs(context) }
    val settings by prefs.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    var state by remember { mutableStateOf<ResultState?>(null) }

    LaunchedEffect(imagePath) {
        state = withContext(Dispatchers.Default) {
            try {
                DiseaseLibrary.load(context)
                val bitmap = ImagePreprocessor.loadBitmap(context, imagePath)
                val detector = DetectorProvider.create(context, forceDemo = settings.demoMode)
                val result = try {
                    val raw = detector.detect(bitmap)
                    val scored = raw.map {
                        ScoredPrediction(label = it.label, confidence = it.confidence, info = DiseaseLibrary.find(it.label))
                    }
                    ResultState(bitmap = bitmap, predictions = scored, isDemo = detector.isDemo)
                } finally {
                    detector.close()
                }
                var scanId: Long? = null
                val saved = try {
                    scanId = repository.saveScan(bitmap, result.predictions, result.isDemo)
                    true
                } catch (_: Throwable) {
                    false
                }
                val sensor = scanId?.let {
                    try {
                        repository.attachSensorToScan(it)
                    } catch (_: Throwable) {
                        null
                    }
                }
                result.copy(saved = saved, sensor = sensor)
            } catch (_: Throwable) {
                ResultState(failed = true)
            }
        }
    }

    val current = state
    if (current == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.analyzing),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        return
    }

    if (current.failed || current.predictions.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.photo_error),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onRetake,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                ) {
                    Text(stringResource(R.string.retake), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        return
    }

    val top = current.predictions.first()
    val badgeColor = when (confidenceLevel(top.confidence)) {
        ConfidenceLevel.HIGH -> Color(0xFF1B5E20)
        ConfidenceLevel.MEDIUM -> Color(0xFFFF8F00)
        ConfidenceLevel.LOW -> Color(0xFF757575)
    }
    val badgeWord = when (confidenceLevel(top.confidence)) {
        ConfidenceLevel.HIGH -> stringResource(R.string.confidence_good)
        ConfidenceLevel.MEDIUM -> stringResource(R.string.confidence_medium)
        ConfidenceLevel.LOW -> stringResource(R.string.confidence_low)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(
            text = stringResource(R.string.result_title),
            style = MaterialTheme.typography.displayLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(12.dp))

        current.bitmap?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = stringResource(R.string.result_title),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(RoundedCornerShape(20.dp)),
            )
            Spacer(Modifier.height(12.dp))
        }

        if (current.isDemo) {
            Text(
                text = stringResource(R.string.demo_mode),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onTertiary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.tertiary)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
            Spacer(Modifier.height(8.dp))
        }

        Text(
            text = "${top.info.crop.get(languageTag)} · ${top.info.disease.get(languageTag)}",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "${top.info.crop.en} · ${top.info.disease.en}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.confidence_label),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${badgeWord} · ${(top.confidence * 100).toInt()}%",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(badgeColor)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
            if (current.saved) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.saved),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        if (current.sensor != null) {
            SensorChips(reading = current.sensor)
            Spacer(Modifier.height(8.dp))
        }

        Text(
            text = top.info.symptoms.get(languageTag),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(16.dp))

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.top_predictions),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(8.dp))
                current.predictions.forEach { pred ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${pred.info.crop.get(languageTag)} · ${pred.info.disease.get(languageTag)}",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = "${pred.info.disease.en} · ${(pred.confidence * 100).toInt()}%",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { pred.confidence.coerceIn(0f, 1f) },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        Button(
            onClick = onGetAdvisory,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            Text(stringResource(R.string.get_advisory), style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onRetake,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            Text(stringResource(R.string.retake), style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(8.dp))
    }
}
