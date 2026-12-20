package com.smartagrocare.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartagrocare.ai.data.AppPrefs
import com.smartagrocare.ai.data.AppSettings
import com.smartagrocare.ai.ui.LanguagePickerScreen
import com.smartagrocare.ai.ui.LocalAppFontScale
import com.smartagrocare.ai.ui.LocalizedApp
import com.smartagrocare.ai.ui.SmartAgroApp
import com.smartagrocare.ai.ui.theme.SmartAgroTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SmartAgroTheme {
                val prefs = remember { AppPrefs(applicationContext) }
                val language by prefs.language.collectAsStateWithLifecycle(initialValue = null)
                val settings by prefs.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
                val scope = rememberCoroutineScope()

                when (val tag = language) {
                    null -> Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    "" -> LanguagePickerScreen(
                        onSelected = { selected -> scope.launch { prefs.setLanguage(selected) } }
                    )

                    else -> CompositionLocalProvider(LocalAppFontScale provides settings.fontScaleFactor) {
                        LocalizedApp(languageTag = tag) {
                            SmartAgroApp(languageTag = tag)
                        }
                    }
                }
            }
        }
    }
}
