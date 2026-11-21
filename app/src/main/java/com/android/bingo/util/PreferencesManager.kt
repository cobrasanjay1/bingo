package com.android.bingo.util

import android.content.Context
import android.content.SharedPreferences

class PreferencesManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("bingo_prefs", Context.MODE_PRIVATE)

    var playerName: String
        get() = prefs.getString("player_name", "Player") ?: "Player"
        set(value) = prefs.edit().putString("player_name", value).apply()

    var serverUrl: String
        get() = prefs.getString("server_url", "https://bingo-q0ln.onrender.com") ?: "https://bingo-q0ln.onrender.com"
        set(value) = prefs.edit().putString("server_url", value).apply()

    var currentTheme: String
        get() = prefs.getString("current_theme", "Midnight") ?: "Midnight"
        set(value) = prefs.edit().putString("current_theme", value).apply()

    var soundEnabled: Boolean
        get() = prefs.getBoolean("sound_enabled", true)
        set(value) = prefs.edit().putBoolean("sound_enabled", value).apply()

    var hapticsEnabled: Boolean
        get() = prefs.getBoolean("haptics_enabled", true)
        set(value) = prefs.edit().putBoolean("haptics_enabled", value).apply()

    var botCount: Int
        get() = prefs.getInt("bot_count", 1)
        set(value) = prefs.edit().putInt("bot_count", value).apply()

    var maxPlayers: Int
        get() = prefs.getInt("max_players", 2)
        set(value) = prefs.edit().putInt("max_players", value).apply()

    var includeDiagonals: Boolean
        get() = prefs.getBoolean("include_diagonals", true)
        set(value) = prefs.edit().putBoolean("include_diagonals", value).apply()

    var turnDurationSeconds: Int
        get() = prefs.getInt("turn_duration_seconds", 30)
        set(value) = prefs.edit().putInt("turn_duration_seconds", value).apply()
}
