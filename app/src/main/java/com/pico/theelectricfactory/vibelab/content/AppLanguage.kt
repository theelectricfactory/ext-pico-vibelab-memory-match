package com.pico.theelectricfactory.vibelab.content

import java.util.Locale

/**
 * The languages the panels are written in. English is the default; Chinese is Simplified Chinese.
 *
 * Only the panels' text follows the language. The logo, the 3D scene and the sounds stay the same.
 */
internal enum class AppLanguage(
    /** How the choice is stored on the device. Never change it, or saved choices are lost. */
    val tag: String,
    /** The locale the panels' strings are looked up in. */
    val locale: Locale,
) {
    English("en", Locale.ENGLISH),
    Chinese("zh", Locale.SIMPLIFIED_CHINESE);

    companion object {
        fun fromTag(tag: String?): AppLanguage? = entries.firstOrNull { it.tag == tag }
    }
}

/**
 * The language the app opens in: the player's own choice if they ever made one, otherwise Chinese on a
 * device set to any Chinese, and English on everything else.
 *
 * [deviceLanguage] is the device locale's ISO 639 language code, such as `"zh"` or `"en"`.
 */
internal fun startingLanguage(saved: AppLanguage?, deviceLanguage: String): AppLanguage =
    saved ?: if (deviceLanguage == AppLanguage.Chinese.locale.language) AppLanguage.Chinese else AppLanguage.English
