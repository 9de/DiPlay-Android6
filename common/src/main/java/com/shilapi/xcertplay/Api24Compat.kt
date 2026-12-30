// SPDX-License-Identifier: AGPL-3.0-only
package com.shilapi.xcertplay

import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * API 24 locale helpers for the Android 6.0 (API 23) iQ 5 port.
 * Configuration.getLocales()/setLocales() and LocaleList arrived in Android 7.0 (API 24);
 * on API 23 the deprecated single-locale Configuration.locale is used instead.
 */
@Suppress("DEPRECATION")
fun Configuration.primaryLocale(): Locale =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) locales[0] else locale

@Suppress("DEPRECATION")
fun Configuration.primaryLocaleOrNull(): Locale? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        if (locales.isEmpty) null else locales[0]
    } else {
        locale
    }

@Suppress("DEPRECATION")
fun Configuration.localeTags(): String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) locales.toLanguageTags() else locale.toString()

@Suppress("DEPRECATION")
fun Configuration.copyLocaleFrom(other: Configuration): Configuration = apply {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        setLocales(other.locales)
        other.locales[0]?.let { setLayoutDirection(it) }
    } else {
        setLocale(other.locale)
        setLayoutDirection(other.locale)
    }
}

@Suppress("DEPRECATION")
fun Configuration.setPrimaryLocale(locale: Locale): Configuration = apply {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        setLocales(LocaleList(locale))
    } else {
        setLocale(locale)
    }
    setLayoutDirection(locale)
}
