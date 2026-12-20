package com.smartagrocare.ai.ui

import android.content.res.Configuration
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import java.util.Locale

/** App-wide font scale from Settings (1.0 = S, 1.15 = M, 1.3 = L, 1.45 = XL). */
val LocalAppFontScale = compositionLocalOf { 1f }

/**
 * Runs [content] with the app's chosen language and font size, so stringResource uses the right strings.
 * Also use it inside bottom sheets, which do not always inherit the language.
 */
@Composable
fun LocalizedApp(languageTag: String, content: @Composable () -> Unit) {
    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val resultRegistryOwner = requireNotNull(LocalActivityResultRegistryOwner.current)
    val backDispatcherOwner = requireNotNull(LocalOnBackPressedDispatcherOwner.current)
    val viewModelStoreOwner = requireNotNull(LocalViewModelStoreOwner.current)
    val lifecycleOwner = requireNotNull(LocalLifecycleOwner.current)
    val appFontScale = LocalAppFontScale.current
    val density = LocalDensity.current
    val (localizedContext, localizedConfig) = remember(languageTag, baseConfig) {
        val locale = Locale.forLanguageTag(languageTag)
        val config = Configuration(baseConfig).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        baseContext.createConfigurationContext(config) to config
    }
    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfig,
        LocalDensity provides Density(density.density, density.fontScale * appFontScale),
        LocalActivityResultRegistryOwner provides resultRegistryOwner,
        LocalOnBackPressedDispatcherOwner provides backDispatcherOwner,
        LocalViewModelStoreOwner provides viewModelStoreOwner,
        LocalLifecycleOwner provides lifecycleOwner,
        content = content,
    )
}
