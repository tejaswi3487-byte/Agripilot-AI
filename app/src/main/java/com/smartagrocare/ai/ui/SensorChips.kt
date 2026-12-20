package com.smartagrocare.ai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.smartagrocare.ai.R
import com.smartagrocare.ai.data.db.SensorReading

/** Shows only the soil values that are present. Draws nothing when reading is null. */
@Composable
fun SensorChips(
    reading: SensorReading?,
    modifier: Modifier = Modifier,
) {
    if (reading == null) return
    val items = ArrayList<Pair<String, String>>()
    reading.ph?.let { items.add(stringResource(R.string.soil_ph_short) to formatSensorValue(it)) }
    reading.nitrogen?.let { items.add(stringResource(R.string.soil_n_short) to formatSensorValue(it)) }
    reading.phosphorus?.let { items.add(stringResource(R.string.soil_p_short) to formatSensorValue(it)) }
    reading.potassium?.let { items.add(stringResource(R.string.soil_k_short) to formatSensorValue(it)) }
    reading.moisture?.let { items.add(stringResource(R.string.soil_moisture_short) to "${formatSensorValue(it)}%") }
    if (items.isEmpty()) return

    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items.forEach { (label, value) ->
            Text(
                text = "$label $value",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}
