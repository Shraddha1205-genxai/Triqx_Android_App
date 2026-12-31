package com.example.triqx.data.local

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Automatic follows the phone's own light or dark setting. */
enum class ThemeMode { Automatic, Light, Dark }

/** The chosen appearance. In its own file, because sign-out clears the other settings. */
@Singleton
class ThemeStore @Inject constructor(@ApplicationContext context: Context) {

    private val prefs = context.getSharedPreferences("triqx_appearance_prefs", Context.MODE_PRIVATE)

    private val _mode = MutableStateFlow(
        ThemeMode.entries.find { it.name == prefs.getString("theme_mode", null) } ?: ThemeMode.Automatic
    )
    val mode: StateFlow<ThemeMode> = _mode.asStateFlow()

    fun setMode(mode: ThemeMode) {
        prefs.edit().putString("theme_mode", mode.name).apply()
        _mode.value = mode
    }
}
