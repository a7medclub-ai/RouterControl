package com.wecontrol.router

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wecontrol.router.data.model.AppLanguage
import com.wecontrol.router.ui.navigation.AppRoot
import com.wecontrol.router.ui.state.MainViewModel
import com.wecontrol.router.ui.theme.RouterControlTheme
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val language by viewModel.language.collectAsStateWithLifecycle()
            val theme by viewModel.theme.collectAsStateWithLifecycle()

            LaunchedEffect(language) {
                val targetLocales = when (language) {
                    AppLanguage.ARABIC -> LocaleListCompat.forLanguageTags("ar")
                    AppLanguage.ENGLISH -> LocaleListCompat.forLanguageTags("en")
                    AppLanguage.SYSTEM -> LocaleListCompat.getEmptyLocaleList()
                }
                val currentTags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
                if (currentTags != targetLocales.toLanguageTags()) {
                    AppCompatDelegate.setApplicationLocales(targetLocales)
                }
            }

            val layoutDirection = when (language) {
                AppLanguage.ARABIC -> LayoutDirection.Rtl
                AppLanguage.ENGLISH -> LayoutDirection.Ltr
                AppLanguage.SYSTEM -> {
                    if (Locale.getDefault().language == "ar") LayoutDirection.Rtl
                    else LayoutDirection.Ltr
                }
            }

            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                RouterControlTheme(appTheme = theme) {
                    AppRoot(viewModel = viewModel)
                }
            }
        }
    }
}
