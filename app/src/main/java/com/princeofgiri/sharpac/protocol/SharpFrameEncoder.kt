package com.princeofgiri.sharpac.protocol

/**
 * Encoder for the Sharp air-conditioner IR protocol.
 *
 * Frame layout (13 bytes, LSB first, 38 kHz):
 *   AA 5A CF 10 | temp/model | power | mode/clean/fan | timer |
 *   swing | 80 | command | model2/ion | checksum
 *
 * Reimplemented from IRremoteESP8266's ir_Sharp.cpp (GNU LGPL-2.1) and validated
 * against its captured test vectors.
 */
object SharpFrameEncoder {
    const val FRAME_SIZE = 13
    const val FREQUENCY_HZ = 38_000

    const val HDR_MARK = 3_800
    const val HDR_SPACE = 1_900
    const val BIT_MARK = 470
    const val ONE_SPACE = 1_400
    const val ZERO_SPACE = 500
    const val GAP = 100_000

    private const val B0 = 0xAA
    private const val B1 = 0x5A
    private const val B2 = 0xCF
    private const val B3 = 0x10
    private const val B9 = 0x80
    private const val LAST_LOW_NIBBLE = 0x01

    private const val SPECIAL_POWER = 0x00
    private const val SPECIAL_TURBO = 0x01
    private const val SPECIAL_TEMP = 0x04
    private const val SPECIAL_FAN = 0x05
    private const val SPECIAL_SWING = 0x06
    private const val SPECIAL_TIMER = 0xC0
    private const val SPECIAL_TIMER_HALF_HOUR = 0xDE

    private const val POWER_ON_FROM_OFF = 1
    private const val POWER_OFF = 2
    private const val POWER_ON = 3
    private const val POWER_SPECIAL_ON = 6
    private const val POWER_SPECIAL_OFF = 7
    private const val POWER_TIMER = 8

    /**
     * Build a complete 13-byte state frame.
     *
     * @param wasPoweredOn power state before the button press. Sharp uses a
     *   distinct "power on from off" value, and clean/preset commands need it
     *   to power the unit on correctly.
     */
    fun encode(
        state: AcState,
        command: AcCommand,
        wasPoweredOn: Boolean = state.power
    ): ByteArray {
        val s = state.normalized()
        val out = ByteArray(FRAME_SIZE)

        out[0] = B0.toByte()
        out[1] = B1.toByte()
        out[2] = B2.toByte()
        out[3] = B3.toByte()

        val clean = s.clean
        val effectiveMode = s.effectiveMode()
        val tempApplies = !clean && (effectiveMode == AcMode.COOL || effectiveMode == AcMode.HEAT)
        if (tempApplies) {
            val base = if (s.model == SharpModel.A705) 0xD0 else 0xC0
            out[4] = (base or (s.temperature - AcState.MIN_TEMP).coerceIn(0, 15)).toByte()
        } else {
            out[4] = 0
        }

        val powerSpecial = powerSpecialFor(s, command, wasPoweredOn)
        out[5] = ((powerSpecial shl 4) or LAST_LOW_NIBBLE).toByte()

        val fanBits = if (clean) nativeFan(s.model, FanSpeed.AUTO) else nativeFan(s.model, s.fan)
        var byte6 = effectiveMode.protocolBits or (fanBits shl 4)
        if (clean) byte6 = byte6 or 0x08
        out[6] = byte6.toByte()

        var timerSpecial = SPECIAL_TIMER
        if (s.timer.enabled) {
            val halfHours = (s.timer.minutes.coerceIn(30, 720) / 30).coerceAtMost(24)
            val hours = halfHours / 2
            val typeBit = if (s.timer.type == TimerType.ON) 1 else 0
            val enabledBit = 1
            out[7] = (hours or (typeBit shl 6) or (enabledBit shl 7)).toByte()
            if (halfHours % 2 == 1) timerSpecial = SPECIAL_TIMER_HALF_HOUR
        }

        out[8] = (0x08 or s.swing.protocolBits or s.horizontalSwing.protocolBits).toByte()
        out[9] = B9.toByte()
        out[10] = specialFor(s, command, timerSpecial).toByte()

        val modelBase = if (s.model == SharpModel.A907) 0xE0 else 0xF0
        out[11] = (modelBase or (if (s.ion) 0x04 else 0)).toByte()
        out[12] = LAST_LOW_NIBBLE.toByte()

        val checksum = checksum(out)
        out[12] = (((checksum shl 4) or (out[12].toInt() and 0x0F))).toByte()
        return out
    }

    /** 4-bit checksum stored in the high nibble of the last byte. */
    fun checksum(frame: ByteArray): Int {
        require(frame.size == FRAME_SIZE)
        var sum = 0
        for (i in 0 until FRAME_SIZE - 1) sum = sum xor (frame[i].toInt() and 0xFF)
        sum = sum xor (frame[FRAME_SIZE - 1].toInt() and 0x0F)
        sum = sum xor ((sum shr 4) and 0x0F)
        return sum and 0x0F
    }

    fun isValid(frame: ByteArray): Boolean {
        if (frame.size != FRAME_SIZE) return false
        val expected = checksum(frame)
        return (frame[FRAME_SIZE - 1].toInt() shr 4 and 0x0F) == expected
    }

    /**
     * Replaces the horizontal-swing nibble and the special command byte, then
     * repairs the checksum. Used by the diagnostic screen: the horizontal
     * encoding is not documented in IRremoteESP8266, so the app can try the
     * likely J-Tech/Sharp values on the real unit.
     */
    fun withHorizontalOverride(
        frame: ByteArray,
        horizontalBits: Int,
        special: Int
    ): ByteArray {
        require(frame.size == FRAME_SIZE) { "Sharp frame must be $FRAME_SIZE bytes" }
        val copy = frame.copyOf()
        copy[8] = ((copy[8].toInt() and 0x0F) or (horizontalBits and 0xF0)).toByte()
        copy[10] = special.toByte()
        copy[12] = (copy[12].toInt() and 0x0F).toByte()
        val sum = checksum(copy)
        copy[12] = ((sum shl 4) or (copy[12].toInt() and 0x0F)).toByte()
        return copy
    }

    fun nativeFan(model: SharpModel, fan: FanSpeed): Int = when (model) {
        SharpModel.A907 -> when (fan) {
            FanSpeed.AUTO -> 0b010
            FanSpeed.LOW -> 0b100
            FanSpeed.MEDIUM -> 0b011
            FanSpeed.HIGH -> 0b101
            FanSpeed.MAX -> 0b111
        }

        SharpModel.A903, SharpModel.A705 -> when (fan) {
            FanSpeed.AUTO -> 0b010
            FanSpeed.LOW -> 0b011
            FanSpeed.MEDIUM -> 0b101
            FanSpeed.HIGH -> 0b111
            FanSpeed.MAX -> 0b111
        }
    }

    private fun powerSpecialFor(
        state: AcState,
        command: AcCommand,
        wasPoweredOn: Boolean
    ): Int = when (command) {
        AcCommand.POWER_ON -> if (wasPoweredOn) POWER_ON else POWER_ON_FROM_OFF
        AcCommand.POWER_OFF -> POWER_OFF
        AcCommand.TIMER -> POWER_TIMER
        AcCommand.TURBO -> if (state.turbo) POWER_SPECIAL_ON else POWER_SPECIAL_OFF
        AcCommand.DISPLAY -> if (state.auxOn) POWER_SPECIAL_ON else POWER_SPECIAL_OFF
        AcCommand.CLEAN -> when {
            state.clean && !wasPoweredOn -> POWER_ON_FROM_OFF
            state.power -> POWER_ON
            else -> POWER_OFF
        }
        AcCommand.PRESET -> if (!wasPoweredOn) POWER_ON_FROM_OFF else POWER_ON
        else -> if (state.power) POWER_ON else POWER_OFF
    }

    private fun specialFor(
        state: AcState,
        command: AcCommand,
        timerSpecial: Int
    ): Int = when (command) {
        AcCommand.POWER_ON, AcCommand.POWER_OFF, AcCommand.MODE,
        AcCommand.ION, AcCommand.CLEAN, AcCommand.CANCEL, AcCommand.NONE,
        AcCommand.SWING_H -> SPECIAL_POWER
        AcCommand.TEMP, AcCommand.DISPLAY, AcCommand.PRESET -> SPECIAL_TEMP
        AcCommand.FAN -> SPECIAL_FAN
        AcCommand.SWING -> SPECIAL_SWING
        AcCommand.TURBO -> SPECIAL_TURBO
        AcCommand.TIMER -> if (state.timer.enabled) timerSpecial else SPECIAL_POWER
    }
}

/** Turns a Sharp frame into the alternating mark/space pattern Android expects. */
object SharpIrPattern {
    fun build(frame: ByteArray, repeats: Int = 1): IntArray {
        require(frame.size == SharpFrameEncoder.FRAME_SIZE) {
            "Sharp frame must be ${SharpFrameEncoder.FRAME_SIZE} bytes"
        }
        require(repeats >= 1) { "At least one repeat is required" }

        val pattern = ArrayList<Int>(212 * repeats)
        repeat(repeats) {
            pattern.add(SharpFrameEncoder.HDR_MARK)
            pattern.add(SharpFrameEncoder.HDR_SPACE)
            for (byte in frame) {
                val value = byte.toInt() and 0xFF
                for (bit in 0 until 8) {
                    pattern.add(SharpFrameEncoder.BIT_MARK)
                    pattern.add(
                        if ((value shr bit) and 1 == 1) {
                            SharpFrameEncoder.ONE_SPACE
                        } else {
                            SharpFrameEncoder.ZERO_SPACE
                        }
                    )
                }
            }
            pattern.add(SharpFrameEncoder.BIT_MARK)
            pattern.add(SharpFrameEncoder.GAP)
        }
        return pattern.toIntArray()
    }
}
