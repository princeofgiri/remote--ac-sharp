package com.princeofgiri.sharpac.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharpFrameEncoderTest {

    private fun bytes(vararg values: Int): ByteArray =
        ByteArray(values.size) { values[it].toByte() }

    private fun assertFrame(vararg values: Int, actual: ByteArray) {
        val expected = bytes(*values)
        assertArrayEquals(
            "Frame differs. Expected ${expected.toHex()}, got ${actual.toHex()}",
            expected,
            actual
        )
        assertTrue("Checksum must be valid", SharpFrameEncoder.isValid(actual))
    }

    private fun ByteArray.toHex(): String = joinToString(" ") {
        "%02X".format(it.toInt() and 0xFF)
    }

    @Test
    fun `a903 power on matches captured remote state`() {
        val state = AcState(
            model = SharpModel.A903,
            power = true,
            mode = AcMode.COOL,
            temperature = 27,
            fan = FanSpeed.LOW,
            ion = true
        )
        val frame = SharpFrameEncoder.encode(state, AcCommand.POWER_ON, wasPoweredOn = false)
        assertFrame(
            0xAA, 0x5A, 0xCF, 0x10, 0xCC, 0x11, 0x32, 0x00, 0x08, 0x80, 0x00, 0xF4, 0x61,
            actual = frame
        )
    }

    @Test
    fun `a903 power off matches captured remote state`() {
        val state = AcState(
            model = SharpModel.A903,
            power = false,
            mode = AcMode.COOL,
            temperature = 27,
            fan = FanSpeed.LOW,
            ion = true
        )
        val frame = SharpFrameEncoder.encode(state, AcCommand.POWER_OFF, wasPoweredOn = true)
        assertFrame(
            0xAA, 0x5A, 0xCF, 0x10, 0xCC, 0x21, 0x32, 0x00, 0x08, 0x80, 0x00, 0xF4, 0x51,
            actual = frame
        )
    }

    @Test
    fun `a705 power on uses its temperature base`() {
        val state = AcState(
            model = SharpModel.A705,
            power = true,
            mode = AcMode.COOL,
            temperature = 16,
            fan = FanSpeed.AUTO
        )
        val frame = SharpFrameEncoder.encode(state, AcCommand.POWER_ON, wasPoweredOn = false)
        assertFrame(
            0xAA, 0x5A, 0xCF, 0x10, 0xD1, 0x11, 0x22, 0x00, 0x08, 0x80, 0x00, 0xF0, 0xF1,
            actual = frame
        )
    }

    @Test
    fun `a907 cool 28 matches captured state`() {
        val state = AcState(
            model = SharpModel.A907,
            power = true,
            mode = AcMode.COOL,
            temperature = 28,
            fan = FanSpeed.AUTO
        )
        val frame = SharpFrameEncoder.encode(state, AcCommand.TEMP, wasPoweredOn = true)
        assertFrame(
            0xAA, 0x5A, 0xCF, 0x10, 0xCD, 0x31, 0x22, 0x00, 0x08, 0x80, 0x04, 0xE0, 0x51,
            actual = frame
        )
    }

    @Test
    fun `a907 fan low matches captured state`() {
        val state = AcState(
            model = SharpModel.A907,
            power = true,
            mode = AcMode.COOL,
            temperature = 28,
            fan = FanSpeed.LOW
        )
        val frame = SharpFrameEncoder.encode(state, AcCommand.FAN, wasPoweredOn = true)
        assertFrame(
            0xAA, 0x5A, 0xCF, 0x10, 0xCD, 0x31, 0x42, 0x00, 0x08, 0x80, 0x05, 0xE0, 0x21,
            actual = frame
        )
    }

    @Test
    fun `clean on uses dry auto state`() {
        val state = AcState(
            model = SharpModel.A903,
            power = true,
            mode = AcMode.COOL,
            temperature = 25,
            fan = FanSpeed.HIGH,
            clean = true
        )
        val frame = SharpFrameEncoder.encode(state, AcCommand.CLEAN, wasPoweredOn = false)
        assertFrame(
            0xAA, 0x5A, 0xCF, 0x10, 0x00, 0x11, 0x2B, 0x00, 0x08, 0x80, 0x00, 0xF0, 0xA1,
            actual = frame
        )
    }

    @Test
    fun `off timer 8 hours 30 minutes matches captured state`() {
        val state = AcState(
            model = SharpModel.A903,
            power = true,
            mode = AcMode.COOL,
            temperature = 21,
            fan = FanSpeed.HIGH,
            ion = true,
            timer = AcTimer(true, TimerType.OFF, 8 * 60 + 30)
        )
        val frame = SharpFrameEncoder.encode(state, AcCommand.TIMER, wasPoweredOn = true)
        assertFrame(
            0xAA, 0x5A, 0xCF, 0x10, 0xC6, 0x81, 0x72, 0x88, 0x08, 0x80, 0xDE, 0xF4, 0x21,
            actual = frame
        )
    }

    @Test
    fun `on timer 12 hours matches captured state`() {
        val state = AcState(
            model = SharpModel.A903,
            power = true,
            mode = AcMode.COOL,
            temperature = 21,
            fan = FanSpeed.HIGH,
            ion = true,
            timer = AcTimer(true, TimerType.ON, 12 * 60)
        )
        val frame = SharpFrameEncoder.encode(state, AcCommand.TIMER, wasPoweredOn = true)
        assertFrame(
            0xAA, 0x5A, 0xCF, 0x10, 0xC6, 0x81, 0x72, 0xCC, 0x08, 0x80, 0xC0, 0xF4, 0xD1,
            actual = frame
        )
    }

    @Test
    fun `swing toggle matches captured state`() {
        val state = AcState(
            model = SharpModel.A903,
            power = true,
            mode = AcMode.COOL,
            temperature = 25,
            fan = FanSpeed.AUTO,
            ion = true,
            swing = SwingMode.AUTO
        )
        val frame = SharpFrameEncoder.encode(state, AcCommand.SWING, wasPoweredOn = true)
        assertFrame(
            0xAA, 0x5A, 0xCF, 0x10, 0xCA, 0x31, 0x22, 0x00, 0x0F, 0x80, 0x06, 0xF4, 0x21,
            actual = frame
        )
    }

    @Test
    fun `horizontal swing uses byte 8 high nibble`() {
        val state = AcState(
            model = SharpModel.A903,
            power = true,
            mode = AcMode.COOL,
            temperature = 25,
            fan = FanSpeed.AUTO,
            horizontalSwing = HorizontalSwing.LEFT
        )
        val frame = SharpFrameEncoder.encode(state, AcCommand.SWING_H, wasPoweredOn = true)
        assertEquals(0x28, frame[8].toInt() and 0xFF)
        assertEquals(0x00, frame[10].toInt() and 0xFF)
        assertTrue(SharpFrameEncoder.isValid(frame))
    }

    @Test
    fun `horizontal auto combines with vertical auto`() {
        val state = AcState(
            model = SharpModel.A903,
            power = true,
            mode = AcMode.COOL,
            temperature = 25,
            swing = SwingMode.AUTO,
            horizontalSwing = HorizontalSwing.AUTO
        )
        val frame = SharpFrameEncoder.encode(state, AcCommand.SWING_H, wasPoweredOn = true)
        assertEquals(0xFF, frame[8].toInt() and 0xFF)
        assertTrue(SharpFrameEncoder.isValid(frame))
    }

    @Test
    fun `diagnostic override repairs checksum`() {
        val frame = SharpFrameEncoder.encode(
            AcState(power = true, mode = AcMode.COOL, temperature = 25),
            AcCommand.NONE,
            wasPoweredOn = true
        )
        val patched = SharpFrameEncoder.withHorizontalOverride(frame, 0xF0, 0x06)
        assertEquals(0xF8, patched[8].toInt() and 0xFF)
        assertEquals(0x06, patched[10].toInt() and 0xFF)
        assertTrue(SharpFrameEncoder.isValid(patched))
    }

    @Test
    fun `controller sets and toggles horizontal swing`() {
        val controller = AcController(AcState(power = true))
        val left = controller.setHorizontalSwing(HorizontalSwing.LEFT)
        assertEquals(HorizontalSwing.LEFT, left.state.horizontalSwing)
        assertNotNull(left.frame)
        assertEquals(0x28, left.frame!![8].toInt() and 0xFF)

        val auto = controller.toggleHorizontalSwing()
        assertEquals(HorizontalSwing.AUTO, auto.state.horizontalSwing)
        assertEquals(0xF8, auto.frame!![8].toInt() and 0xFF)

        val off = controller.toggleHorizontalSwing()
        assertEquals(HorizontalSwing.OFF, off.state.horizontalSwing)
    }

    @Test
    fun `checksum detects corruption`() {
        val frame = SharpFrameEncoder.encode(
            AcState(power = true, mode = AcMode.COOL, temperature = 24),
            AcCommand.TEMP,
            wasPoweredOn = true
        )
        assertTrue(SharpFrameEncoder.isValid(frame))
        frame[6] = (frame[6] + 1).toByte()
        assertFalse(SharpFrameEncoder.isValid(frame))
    }

    @Test
    fun `pattern has one complete sharp frame`() {
        val frame = SharpFrameEncoder.encode(
            AcState(power = true, mode = AcMode.COOL, temperature = 25),
            AcCommand.POWER_ON,
            wasPoweredOn = false
        )
        val pattern = SharpIrPattern.build(frame, repeats = 1)

        assertEquals(212, pattern.size)
        assertEquals(SharpFrameEncoder.HDR_MARK, pattern[0])
        assertEquals(SharpFrameEncoder.HDR_SPACE, pattern[1])
        // 0xAA: LSB first = 0,1,0,1,0,1,0,1
        assertEquals(SharpFrameEncoder.BIT_MARK, pattern[2])
        assertEquals(SharpFrameEncoder.ZERO_SPACE, pattern[3])
        assertEquals(SharpFrameEncoder.BIT_MARK, pattern[4])
        assertEquals(SharpFrameEncoder.ONE_SPACE, pattern[5])
        assertEquals(SharpFrameEncoder.BIT_MARK, pattern[210])
        assertEquals(SharpFrameEncoder.GAP, pattern[211])
    }

    @Test
    fun `pattern can repeat`() {
        val frame = SharpFrameEncoder.encode(AcState(power = true), AcCommand.POWER_ON, false)
        val pattern = SharpIrPattern.build(frame, repeats = 2)
        assertEquals(424, pattern.size)
        assertEquals(SharpFrameEncoder.HDR_MARK, pattern[212])
        assertEquals(SharpFrameEncoder.HDR_SPACE, pattern[213])
    }

    @Test
    fun `controller power cycle updates state and sends frames`() {
        val controller = AcController(AcState(model = SharpModel.A903))
        val on = controller.powerToggle()
        assertTrue(on.state.power)
        assertNotNull(on.frame)
        assertEquals(0x11, on.frame!![5].toInt() and 0xFF)

        val off = controller.powerToggle()
        assertFalse(off.state.power)
        assertNotNull(off.frame)
        assertEquals(0x21, off.frame!![5].toInt() and 0xFF)
    }

    @Test
    fun `temperature is limited and unavailable in dry mode`() {
        val controller = AcController(
            AcState(model = SharpModel.A903, power = true, mode = AcMode.COOL, temperature = 30)
        )
        val max = controller.setTemperature(1)
        assertEquals(RemoteNotice.TemperatureMaximum, max.notice)
        assertNull(max.frame)

        controller.setMode(AcMode.DRY)
        val unavailable = controller.setTemperature(-1)
        assertEquals(RemoteNotice.TemperatureUnavailable, unavailable.notice)
        assertNull(unavailable.frame)
    }

    @Test
    fun `mode cycle respects model capabilities`() {
        val a903 = AcController(AcState(model = SharpModel.A903, mode = AcMode.COOL))
        a903.cycleMode()
        assertEquals(AcMode.DRY, a903.state.mode)
        a903.cycleMode()
        assertEquals(AcMode.FAN, a903.state.mode)
        a903.cycleMode()
        assertEquals(AcMode.COOL, a903.state.mode)

        val a907 = AcController(AcState(model = SharpModel.A907, mode = AcMode.COOL))
        a907.cycleMode()
        assertEquals(AcMode.DRY, a907.state.mode)
        a907.cycleMode()
        assertEquals(AcMode.HEAT, a907.state.mode)
        a907.cycleMode()
        assertEquals(AcMode.AUTO, a907.state.mode)
    }

    @Test
    fun `jet toggles turbo and restores fan`() {
        val controller = AcController(
            AcState(
                model = SharpModel.A903,
                power = true,
                mode = AcMode.COOL,
                temperature = 25,
                fan = FanSpeed.MEDIUM
            )
        )
        val on = controller.toggleTurbo()
        assertTrue(on.state.turbo)
        assertEquals(FanSpeed.HIGH, on.state.fan)
        assertNotNull(on.frame)
        assertEquals(0x61, on.frame!![5].toInt() and 0xFF) // power special 6

        val off = controller.toggleTurbo()
        assertFalse(off.state.turbo)
        assertEquals(FanSpeed.MEDIUM, off.state.fan)
        assertEquals(0x71, off.frame!![5].toInt() and 0xFF) // power special 7
    }

    @Test
    fun `timer can be set and cancelled`() {
        val controller = AcController(
            AcState(model = SharpModel.A903, power = true, mode = AcMode.COOL)
        )
        val set = controller.setTimer(TimerType.OFF, 95)
        assertTrue(set.state.timer.enabled)
        assertEquals(90, set.state.timer.minutes)
        assertNotNull(set.frame)
        assertEquals(0x81, set.frame!![5].toInt() and 0xFF) // timer power special

        val clear = controller.clearTimer()
        assertFalse(clear.state.timer.enabled)
        assertNotNull(clear.frame)
    }

    @Test
    fun `clean mode is reflected in the frame`() {
        val controller = AcController(
            AcState(model = SharpModel.A903, power = false, mode = AcMode.COOL, temperature = 25)
        )
        val cleanOn = controller.toggleClean()
        assertTrue(cleanOn.state.power)
        assertTrue(cleanOn.state.clean)
        val frame = cleanOn.frame!!
        assertEquals(0x2B, frame[6].toInt() and 0xFF)
        assertEquals(0x11, frame[5].toInt() and 0xFF)
        assertTrue(SharpFrameEncoder.isValid(frame))

        val cleanOff = controller.toggleClean()
        assertFalse(cleanOff.state.clean)
        assertNotNull(cleanOff.frame)
    }

    @Test
    fun `switching to cooling only model maps unsupported modes`() {
        val controller = AcController(
            AcState(model = SharpModel.A907, power = true, mode = AcMode.HEAT)
        )
        controller.setModel(SharpModel.A903)
        assertEquals(SharpModel.A903, controller.state.model)
        assertEquals(AcMode.FAN, controller.state.mode)
    }

    @Test
    fun `reset restores defaults but keeps model`() {
        val controller = AcController(
            AcState(
                model = SharpModel.A705,
                power = true,
                mode = AcMode.DRY,
                temperature = 20,
                ion = true
            )
        )
        val update = controller.reset()
        assertNull(update.frame)
        assertEquals(SharpModel.A705, update.state.model)
        assertFalse(update.state.power)
        assertEquals(AcMode.COOL, update.state.mode)
        assertEquals(25, update.state.temperature)
    }
}
