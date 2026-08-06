package com.example.keepaccount

import android.content.Context

object SaveAnimationPreferences {
    private const val PREFERENCES_NAME = "keep_account_settings"
    private const val KEY_SAVE_ANIMATION_ENABLED = "save_animation_enabled"
    private const val KEY_SAVE_ANIMATION_EFFECT = "save_animation_effect"

    fun isEnabled(context: Context): Boolean = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_SAVE_ANIMATION_ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SAVE_ANIMATION_ENABLED, enabled)
            .apply()
    }

    fun selectedEffect(context: Context): SaveAnimationEffect {
        val value = context.applicationContext
            .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SAVE_ANIMATION_EFFECT, null)
        return SaveAnimationEffect.fromPreference(value)
    }

    fun setSelectedEffect(context: Context, effect: SaveAnimationEffect) {
        context.applicationContext
            .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SAVE_ANIMATION_EFFECT, effect.preferenceValue)
            .apply()
    }
}

enum class SaveAnimationEffect(val preferenceValue: String) {
    CANNON_GUNDAM("cannon_gundam"),
    DIRECT_FIREWORKS("direct_fireworks"),
    LAUNCH_FIREWORKS("launch_fireworks"),
    ;

    companion object {
        fun fromPreference(value: String?): SaveAnimationEffect =
            entries.firstOrNull { it.preferenceValue == value } ?: CANNON_GUNDAM
    }
}
