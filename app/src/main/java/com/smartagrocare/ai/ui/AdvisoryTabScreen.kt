package com.smartagrocare.ai.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smartagrocare.ai.R

/** The Advisory tab: switch between the scan advisory and the offline knowledge search. */
@Composable
fun AdvisoryTabScreen(languageTag: String, onStartScan: () -> Unit) {
    var showKnowledge by rememberSaveable { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = !showKnowledge,
                onClick = { showKnowledge = false },
                label = {
                    Text(
                        text = stringResource(R.string.advisory_title),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (!showKnowledge) FontWeight.SemiBold else FontWeight.Normal,
                    )
                },
            )
            FilterChip(
                selected = showKnowledge,
                onClick = { showKnowledge = true },
                label = {
                    Text(
                        text = stringResource(R.string.knowledge_title),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (showKnowledge) FontWeight.SemiBold else FontWeight.Normal,
                    )
                },
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (showKnowledge) {
                KnowledgeScreen(languageTag = languageTag)
            } else {
                AdvisoryScreen(languageTag = languageTag, onStartScan = onStartScan)
            }
        }
    }
}
