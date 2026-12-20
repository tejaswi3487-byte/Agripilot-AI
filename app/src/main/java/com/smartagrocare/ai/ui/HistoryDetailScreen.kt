package com.smartagrocare.ai.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.smartagrocare.ai.R
import com.smartagrocare.ai.data.ScanRepository
import com.smartagrocare.ai.data.db.ScanRecord
import com.smartagrocare.ai.data.db.SensorReading
import com.smartagrocare.ai.engine.AdvisoryEngine
import com.smartagrocare.ai.engine.ConfidenceLevel
import com.smartagrocare.ai.engine.ImagePreprocessor
import com.smartagrocare.ai.engine.PdfExporter
import com.smartagrocare.ai.engine.confidenceLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryDetailScreen(
    scanId: Long,
    languageTag: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val repository = remember(context) { ScanRepository(context) }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    var scan by remember { mutableStateOf<ScanRecord?>(null) }
    var advisoryText by remember { mutableStateOf<String?>(null) }
    var sensor by remember { mutableStateOf<SensorReading?>(null) }
    var notFound by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    val copiedMsg = stringResource(R.string.copied)
    val pdfFailedMsg = stringResource(R.string.pdf_failed)
    val deleteTitleText = stringResource(R.string.delete_confirm_title)
    val deleteBodyText = stringResource(R.string.delete_confirm_body)
    val deleteLabel = stringResource(R.string.delete)
    val cancelLabel = stringResource(R.string.cancel)

    LaunchedEffect(scanId, languageTag) {
        val loaded = withContext(Dispatchers.IO) {
            val record = repository.scanById(scanId) ?: return@withContext null
            val reading = repository.sensorFor(scanId)
            val saved = repository.advisoryFor(scanId)
            val text = saved?.text ?: try {
                AdvisoryEngine.generate(context, record, languageTag, reading).fullText
            } catch (_: Throwable) {
                ""
            }
            Triple(record, text, reading)
        }
        if (loaded == null) {
            notFound = true
        } else {
            scan = loaded.first
            advisoryText = loaded.second
            sensor = loaded.third
        }
    }

    val record = scan
    if (record == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (notFound) {
                Text(
                    text = stringResource(R.string.history_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
            } else {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
        return
    }

    val photo by produceState<Bitmap?>(initialValue = null, record.photoPath) {
        value = withContext(Dispatchers.IO) {
            try {
                ImagePreprocessor.loadBitmap(context, record.photoPath)
            } catch (_: Throwable) {
                null
            }
        }
    }
    val isHindi = languageTag.startsWith("hi")
    val crop = if (isHindi) record.cropHi else record.cropEn
    val disease = if (isHindi) record.diseaseHi else record.diseaseEn
    val dateText = remember(record.timestamp, languageTag) {
        SimpleDateFormat("d MMM yyyy, h:mm a", Locale.forLanguageTag(languageTag)).format(Date(record.timestamp))
    }
    val badgeColor = when (confidenceLevel(record.confidence)) {
        ConfidenceLevel.HIGH -> Color(0xFF1B5E20)
        ConfidenceLevel.MEDIUM -> Color(0xFFFF8F00)
        ConfidenceLevel.LOW -> Color(0xFF757575)
    }
    val badgeWord = when (confidenceLevel(record.confidence)) {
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = stringResource(R.string.detail_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            val bmp = photo
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "$crop · $disease",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        Text(
            text = "$crop · $disease",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "${record.cropEn} · ${record.diseaseEn}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "${badgeWord} · ${(record.confidence * 100).toInt()}%",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(badgeColor)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
            if (record.isDemo) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.demo_mode),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onTertiary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.tertiary)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = dateText,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (sensor != null) {
            Spacer(Modifier.height(8.dp))
            SensorChips(reading = sensor)
        }

        Spacer(Modifier.height(12.dp))
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = stringResource(R.string.sha256_label),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = record.sha256.take(20) + "…",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .then(Modifier),
                )
            }
        }
        TextButton(onClick = {
            clipboard.setText(AnnotatedString(record.sha256))
            Toast.makeText(context, copiedMsg, Toast.LENGTH_SHORT).show()
        }) {
            Text(stringResource(R.string.copy_hash), style = MaterialTheme.typography.labelLarge)
        }

        if (!advisoryText.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.advisory_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = advisoryText.orEmpty(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        Button(
            onClick = {
                val text = advisoryText.orEmpty()
                scope.launch {
                    val file = withContext(Dispatchers.IO) {
                        try {
                            PdfExporter.export(context, record, text, sensor, languageTag)
                        } catch (_: Throwable) {
                            null
                        }
                    }
                    if (file == null) {
                        message = pdfFailedMsg
                    } else if (!openPdf(context, file)) {
                        sharePdf(context, file)
                    }
                }
            },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            Text(stringResource(R.string.export_pdf), style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                val text = advisoryText.orEmpty()
                scope.launch {
                    val file = withContext(Dispatchers.IO) {
                        try {
                            PdfExporter.export(context, record, text, sensor, languageTag)
                        } catch (_: Throwable) {
                            null
                        }
                    }
                    if (file == null) message = pdfFailedMsg else sharePdf(context, file)
                }
            },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            Text(stringResource(R.string.share), style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = { showDeleteDialog = true },
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            Text(stringResource(R.string.delete), style = MaterialTheme.typography.labelLarge)
        }
        message?.let {
            Spacer(Modifier.height(8.dp))
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(Modifier.height(16.dp))
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(deleteTitleText, style = MaterialTheme.typography.titleLarge) },
            text = { Text(deleteBodyText, style = MaterialTheme.typography.bodyLarge) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            try {
                                repository.deleteScan(record)
                            } catch (_: Throwable) {
                            }
                        }
                        onBack()
                    }
                }) {
                    Text(deleteLabel, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(cancelLabel)
                }
            },
        )
    }
}

private fun pdfUri(context: Context, file: File) =
    FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)

private fun openPdf(context: Context, file: File): Boolean {
    return try {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(pdfUri(context, file), "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: Throwable) {
        false
    }
}

private fun sharePdf(context: Context, file: File) {
    try {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, pdfUri(context, file))
            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.app_name))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, context.getString(R.string.share)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    } catch (_: Throwable) {
    }
}
