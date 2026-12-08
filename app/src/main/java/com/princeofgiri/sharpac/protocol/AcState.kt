package com.princeofgiri.sharpac.protocol

/**
 * Protocol variants used by Sharp air conditioners. The remote in the photo is
 * most likely an A903/A705-era cooling-only remote (no Heat button, has Display),
 * so A903 is the default. A907 adds Auto and Heat.
 */
enum class SharpModel(val displayName: String) {
    A903("A903"),
    A907("A907"),
    A705("A705");

    val supportsHeat: Boolean get() = this == A907
    val supportsAutoMode: Boolean get() = this == A907

    companion object {
        fun fromName(name: String?): SharpModel =
            values().firstOrNull { it.name.equals(name, ignoreCase = true) } ?: A903
    }
}

enum class AcMode {
    AUTO,
    COOL,
    DRY,
    HEAT,
    FAN;

    val protocolBits: Int
        get() = when (this) {
            AUTO, FAN -> 0b00
            HEAT -> 0b01
            COOL -> 0b10
            DRY -> 0b11
        }
}

enum class FanSpeed {
    AUTO,
    LOW,
    MEDIUM,
    HIGH,
    MAX
}

enum class SwingMode {
    OFF,
    AUTO,
    HIGHEST,
    MIDDLE,
    LOW,
    COANDA;

    val protocolBits: Int
        get() = when (this) {
            OFF -> 0b000
            HIGHEST -> 0b001
            MIDDLE -> 0b011
            LOW -> 0b100
            COANDA -> 0b110
            AUTO -> 0b111
        }
}

/**
 * Horizontal (left/right) louver position. The Sharp/J-Tech protocol stores
 * this in the high nibble of byte 8; IRremoteESP8266 only documents the
 * vertical bits, so these values come from the J-Tech Sharp variant and are
 * verified on-device with the diagnostic screen.
 */
enum class HorizontalSwing {
    OFF,
    LEFT,
    MIDDLE,
    RIGHT,
    AUTO;

    val protocolBits: Int
        get() = when (this) {
            OFF -> 0x00
            LEFT -> 0x20
            MIDDLE -> 0x10
            RIGHT -> 0x30
            AUTO -> 0xF0
        }
}

enum class TimerType { ON, OFF }

data class AcTimer(
    val enabled: Boolean = false,
    val type: TimerType = TimerType.ON,
    val minutes: Int = 0
) {
    fun normalized(): AcTimer {
        if (!enabled || minutes < 30) return AcTimer()
        val rounded = (minutes / 30) * 30
        return copy(minutes = rounded.coerceIn(30, 720))
    }
}

/**
 * Logical state of the remote. The protocol always transmits the complete
 * state, so this is enough to reconstruct a valid Sharp frame.
 */
data class AcState(
    val model: SharpModel = SharpModel.A903,
    val power: Boolean = false,
    val mode: AcMode = AcMode.COOL,
    val temperature: Int = 25,
    val fan: FanSpeed = FanSpeed.AUTO,
    val ion: Boolean = false,
    val clean: Boolean = false,
    val turbo: Boolean = false,
    val swing: SwingMode = SwingMode.OFF,
    /** Left/right louver position, encoded in byte 8's high nibble. */
    val horizontalSwing: HorizontalSwing = HorizontalSwing.OFF,
    /**
     * Display light on A903/A705. On A907 the same protocol bit is used for
     * the Econo toggle, so the UI labels it accordingly.
     */
    val auxOn: Boolean = false,
    val timer: AcTimer = AcTimer(),
    /** Fan speed to restore when JET is switched off. */
    val previousFan: FanSpeed = FanSpeed.AUTO
) {
    fun normalized(): AcState {
        var model = model
        var mode = mode
        var fan = fan

        if (!model.supportsHeat && mode == AcMode.HEAT) mode = AcMode.FAN
        if (!model.supportsAutoMode && mode == AcMode.AUTO) mode = AcMode.FAN
        if (model.supportsAutoMode && mode == AcMode.FAN) mode = AcMode.AUTO
        if (model != SharpModel.A907 && fan == FanSpeed.MAX) fan = FanSpeed.HIGH
        if (fan == FanSpeed.MAX && mode == AcMode.AUTO) fan = FanSpeed.AUTO

        return copy(
            model = model,
            mode = mode,
            fan = fan,
            temperature = temperature.coerceIn(MIN_TEMP, MAX_TEMP),
            timer = timer.normalized()
        )
    }

    /** Modes offered by the selected protocol variant, in cycle order. */
    fun availableModes(): List<AcMode> = if (model.supportsHeat) {
        listOf(AcMode.COOL, AcMode.DRY, AcMode.HEAT, AcMode.AUTO)
    } else {
        listOf(AcMode.COOL, AcMode.DRY, AcMode.FAN)
    }

    fun availableFanSpeeds(): List<FanSpeed> = if (model == SharpModel.A907) {
        listOf(FanSpeed.AUTO, FanSpeed.LOW, FanSpeed.MEDIUM, FanSpeed.HIGH, FanSpeed.MAX)
    } else {
        listOf(FanSpeed.AUTO, FanSpeed.LOW, FanSpeed.MEDIUM, FanSpeed.HIGH)
    }

    fun nextMode(): AcMode {
        val modes = availableModes()
        val index = modes.indexOf(mode).let { if (it < 0) 0 else it }
        return modes[(index + 1) % modes.size]
    }

    fun nextFan(): FanSpeed {
        val speeds = availableFanSpeeds()
        val index = speeds.indexOf(fan).let { if (it < 0) 0 else it }
        return speeds[(index + 1) % speeds.size]
    }

    /** Temperature is ignored by Sharp in Auto, Dry, Fan and Clean. */
    fun temperatureAdjustable(): Boolean =
        !clean && (mode == AcMode.COOL || mode == AcMode.HEAT)

    /** Clean is encoded by the AC as Dry with auto fan. */
    fun effectiveMode(): AcMode = if (clean) AcMode.DRY else mode

    fun displayTemperature(): Int? =
        if (temperatureAdjustable()) temperature else null

    companion object {
        const val MIN_TEMP = 15
        const val MAX_TEMP = 30
    }
}

/** Button/command code carried in byte 10 of a Sharp frame. */
enum class AcCommand {
    POWER_ON,
    POWER_OFF,
    TEMP,
    MODE,
    FAN,
    ION,
    SWING,
    SWING_H,
    TURBO,
    TIMER,
    CLEAN,
    DISPLAY,
    PRESET,
    CANCEL,
    NONE
}
