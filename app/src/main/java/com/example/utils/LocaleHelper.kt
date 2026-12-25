package com.example.utils

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.ui.unit.LayoutDirection
import java.util.Locale

object LocaleHelper {
    fun layoutDirectionFor(langCode: String): LayoutDirection {
        return if (langCode == "ur") LayoutDirection.Rtl else LayoutDirection.Ltr
    }

    fun configurationFor(base: Context, langCode: String): Configuration {
        val locale = when (langCode) {
            "ur" -> Locale("ur", "PK")
            "hi" -> Locale("hi", "IN")
            else -> Locale.ENGLISH
        }
        Locale.setDefault(locale)
        return Configuration(base.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
    }

    /**
     * Wraps [base] in a ContextWrapper that preserves the underlying Activity chain
     * (so `findActivity()`, CredentialManager, BiometricPrompt, and startActivity work)
     * while overriding resources and assets for the selected runtime locale.
     */
    fun wrapContext(base: Context, langCode: String): Context {
        val config = configurationFor(base, langCode)
        val configContext = base.createConfigurationContext(config)
        return object : ContextWrapper(base) {
            override fun getResources(): Resources = configContext.resources
            override fun getAssets(): AssetManager = configContext.assets
            override fun getTheme(): Resources.Theme = base.theme
        }
    }

    fun displayNameFor(langCode: String): String = when (langCode) {
        "ur" -> "اردو (Urdu)"
        "hi" -> "हिंदी (Hindi)"
        else -> "English"
    }
}
