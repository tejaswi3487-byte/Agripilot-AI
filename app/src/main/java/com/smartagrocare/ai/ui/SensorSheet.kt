package com.smartagrocare.ai.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.smartagrocare.ai.R
import com.smartagrocare.ai.data.db.SensorReading

fun formatSensorValue(value: Float): String {
    return if (value == value.toLong().toFloat()) value.toLong().toString() else "%.1f".format(value)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SensorSheet(
    initial: SensorReading?,
    languageTag: String,
    onDismiss: () -> Unit,
    onSave: (SensorReading) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        LocalizedApp(languageTag = languageTag) {
            SensorForm(initial = initial, onCancel = onDismiss, onSave = onSave)
        }
    }
}

@Composable
private fun SensorForm(
    initial: SensorReading?,
    onCancel: () -> Unit,
    onSave: (SensorReading) -> Unit,
) {
    var phText by rememberSaveable { mutableStateOf(initial?.ph?.let { formatSensorValue(it) } ?: "") }
    var nText by rememberSaveable { mutableStateOf(initial?.nitrogen?.let { formatSensorValue(it) } ?: "") }
    var pText by rememberSaveable { mutableStateOf(initial?.phosphorus?.let { formatSensorValue(it) } ?: "") }
    var kText by rememberSaveable { mutableStateOf(initial?.potassium?.let { formatSensorValue(it) } ?: "") }
    var moistureText by rememberSaveable { mutableStateOf(initial?.moisture?.let { formatSensorValue(it) } ?: "") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    val needOneMsg = stringResource(R.string.soil_need_one)
    val invalidMsg = stringResource(R.string.soil_invalid)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.soil_data),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = stringResource(R.string.soil_form_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SensorField(
            label = stringResource(R.string.soil_ph_label),
            value = phText,
            onValueChange = { phText = it },
        )
        SensorField(
            label = stringResource(R.string.soil_n_label),
            value = nText,
            onValueChange = { nText = it },
        )
        SensorField(
            label = stringResource(R.string.soil_p_label),
            value = pText,
            onValueChange = { pText = it },
        )
        SensorField(
            label = stringResource(R.string.soil_k_label),
            value = kText,
            onValueChange = { kText = it },
        )
        SensorField(
            label = stringResource(R.string.soil_moisture_label),
            value = moistureText,
            onValueChange = { moistureText = it },
        )

        error?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onCancel,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp),
            ) {
                Text(stringResource(R.string.cancel), style = MaterialTheme.typography.labelLarge)
            }
            Button(
                onClick = {
                    fun parse(text: String): Pair<Float?, Boolean> {
                        if (text.isBlank()) return null to true
                        val v = text.trim().toFloatOrNull() ?: return null to false
                        return v to true
                    }

                    val (ph, okPh) = parse(phText)
                    val (n, okN) = parse(nText)
                    val (p, okP) = parse(pText)
                    val (k, okK) = parse(kText)
                    val (moisture, okM) = parse(moistureText)

                    if (!okPh || !okN || !okP || !okK || !okM) {
                        error = invalidMsg
                        return@Button
                    }
                    if (ph == null && n == null && p == null && k == null && moisture == null) {
                        error = needOneMsg
                        return@Button
                    }
                    if ((ph != null && (ph < 0f || ph > 14f)) || (moisture != null && (moisture < 0f || moisture > 100f))) {
                        error = invalidMsg
                        return@Button
                    }
                    if ((n != null && n < 0f) || (p != null && p < 0f) || (k != null && k < 0f)) {
                        error = invalidMsg
                        return@Button
                    }
                    error = null
                    onSave(
                        SensorReading(
                            scanId = null,
                            ph = ph,
                            nitrogen = n,
                            phosphorus = p,
                            potassium = k,
                            moisture = moisture,
                            source = "manual",
                        )
                    )
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp),
            ) {
                Text(stringResource(R.string.save_btn), style = MaterialTheme.typography.labelLarge)
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun SensorField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it) },
        label = { Text(label, style = MaterialTheme.typography.bodyMedium) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        textStyle = MaterialTheme.typography.bodyLarge,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    )
}
