package com.princeofgiri.sharpac.ir

import android.content.Context
import com.princeofgiri.sharpac.protocol.AcMode
import com.princeofgiri.sharpac.protocol.AcState
import com.princeofgiri.sharpac.protocol.AcTimer
import com.princeofgiri.sharpac.protocol.FanSpeed
import com.princeofgiri.sharpac.protocol.HorizontalSwing
import com.princeofgiri.sharpac.protocol.SharpModel
import com.princeofgiri.sharpac.protocol.SwingMode
import com.princeofgiri.sharpac.protocol.TimerType

/** Persists logical remote state and app preferences. */
class AcPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("sharp_ac_remote", Context.MODE_PRIVATE)

    var sendTwice: Boolean
        get() = prefs.getBoolean(KEY_SEND_TWICE, false)
        set(value) = prefs.edit().putBoolean(KEY_SEND_TWICE, value).apply()

    var haptics: Boolean
        get() = prefs.getBoolean(KEY_HAPTICS, true)
        set(value) = prefs.edit().putBoolean(KEY_HAPTICS, value).apply()

    var isFirstLaunch: Boolean
        get() = prefs.getBoolean(KEY_FIRST_LAUNCH, true)
        set(value) = prefs.edit().putBoolean(KEY_FIRST_LAUNCH, value).apply()

    fun loadState(): AcState {
        val defaults = AcState()
        val state = AcState(
            model = SharpModel.fromName(prefs.getString(KEY_MODEL, null)),
            power = prefs.getBoolean(KEY_POWER, defaults.power),
            mode = enumOr(prefs.getString(KEY_MODE, null), defaults.mode),
            temperature = prefs.getInt(KEY_TEMP, defaults.temperature),
            fan = enumOr(prefs.getString(KEY_FAN, null), defaults.fan),
            ion = prefs.getBoolean(KEY_ION, defaults.ion),
            clean = prefs.getBoolean(KEY_CLEAN, defaults.clean),
            turbo = prefs.getBoolean(KEY_TURBO, defaults.turbo),
            swing = enumOr(prefs.getString(KEY_SWING, null), defaults.swing),
            horizontalSwing = enumOr(
                prefs.getString(KEY_SWING_H, null),
                defaults.horizontalSwing
            ),
            auxOn = prefs.getBoolean(KEY_AUX, defaults.auxOn),
            timer = AcTimer(
                enabled = prefs.getBoolean(KEY_TIMER_ENABLED, false),
                type = enumOr(prefs.getString(KEY_TIMER_TYPE, null), TimerType.ON),
                minutes = prefs.getInt(KEY_TIMER_MINUTES, 0)
            ),
            previousFan = enumOr(prefs.getString(KEY_PREVIOUS_FAN, null), defaults.previousFan)
        )
        return state.normalized()
    }

    fun saveState(state: AcState) {
        val s = state.normalized()
        prefs.edit()
            .putString(KEY_MODEL, s.model.name)
            .putBoolean(KEY_POWER, s.power)
            .putString(KEY_MODE, s.mode.name)
            .putInt(KEY_TEMP, s.temperature)
            .putString(KEY_FAN, s.fan.name)
            .putBoolean(KEY_ION, s.ion)
            .putBoolean(KEY_CLEAN, s.clean)
            .putBoolean(KEY_TURBO, s.turbo)
            .putString(KEY_SWING, s.swing.name)
            .putString(KEY_SWING_H, s.horizontalSwing.name)
            .putBoolean(KEY_AUX, s.auxOn)
            .putBoolean(KEY_TIMER_ENABLED, s.timer.enabled)
            .putString(KEY_TIMER_TYPE, s.timer.type.name)
            .putInt(KEY_TIMER_MINUTES, s.timer.minutes)
            .putString(KEY_PREVIOUS_FAN, s.previousFan.name)
            .apply()
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, default: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: default

    private companion object {
        const val KEY_MODEL = "model"
        const val KEY_POWER = "power"
        const val KEY_MODE = "mode"
        const val KEY_TEMP = "temperature"
        const val KEY_FAN = "fan"
        const val KEY_ION = "ion"
        const val KEY_CLEAN = "clean"
        const val KEY_TURBO = "turbo"
        const val KEY_SWING = "swing"
        const val KEY_SWING_H = "swing_h"
        const val KEY_AUX = "aux"
        const val KEY_TIMER_ENABLED = "timer_enabled"
        const val KEY_TIMER_TYPE = "timer_type"
        const val KEY_TIMER_MINUTES = "timer_minutes"
        const val KEY_PREVIOUS_FAN = "previous_fan"
        const val KEY_SEND_TWICE = "send_twice"
        const val KEY_HAPTICS = "haptics"
        const val KEY_FIRST_LAUNCH = "first_launch"
    }
}
