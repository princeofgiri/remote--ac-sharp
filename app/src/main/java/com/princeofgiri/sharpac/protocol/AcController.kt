package com.princeofgiri.sharpac.protocol

/** User-facing events that are not part of the IR frame itself. */
sealed class RemoteNotice {
    object PowerOn : RemoteNotice()
    object PowerOff : RemoteNotice()
    object TemperatureMinimum : RemoteNotice()
    object TemperatureMaximum : RemoteNotice()
    object TemperatureUnavailable : RemoteNotice()
    object ComfortApplied : RemoteNotice()
    object BabyApplied : RemoteNotice()
    object TurboOn : RemoteNotice()
    object TurboOff : RemoteNotice()
    data class TimerSet(val type: TimerType, val minutes: Int) : RemoteNotice()
    object TimerCleared : RemoteNotice()
    object NothingToCancel : RemoteNotice()
    object CleanOn : RemoteNotice()
    object CleanOff : RemoteNotice()
    object ResetDone : RemoteNotice()
    data class ModelChanged(val model: SharpModel) : RemoteNotice()
}

data class AcUpdate(
    val state: AcState,
    /** Null when the action only changes local state (e.g. reset). */
    val frame: ByteArray? = null,
    val notice: RemoteNotice? = null
)

/**
 * Pure state machine for the remote. Every meaningful button press updates the
 * logical state and, when needed, produces a full Sharp frame to transmit.
 */
class AcController(initialState: AcState = AcState()) {
    var state: AcState = initialState.normalized()
        private set

    fun powerToggle(): AcUpdate {
        if (state.power) {
            state = state.copy(
                power = false,
                clean = false,
                turbo = false,
                fan = if (state.turbo) state.previousFan else state.fan
            )
            return update(AcCommand.POWER_OFF, wasPoweredOn = true, RemoteNotice.PowerOff)
        }
        state = state.copy(power = true, clean = false)
        return update(AcCommand.POWER_ON, wasPoweredOn = false, RemoteNotice.PowerOn)
    }

    fun setTemperature(delta: Int): AcUpdate {
        if (!state.temperatureAdjustable()) {
            return AcUpdate(state, null, RemoteNotice.TemperatureUnavailable)
        }
        val target = (state.temperature + delta).coerceIn(AcState.MIN_TEMP, AcState.MAX_TEMP)
        if (target == state.temperature) {
            val notice = if (delta > 0) {
                RemoteNotice.TemperatureMaximum
            } else {
                RemoteNotice.TemperatureMinimum
            }
            return AcUpdate(state, null, notice)
        }

        val oldPower = state.power
        state = state.copy(
            temperature = target,
            turbo = false,
            fan = if (state.turbo) state.previousFan else state.fan
        )
        return update(AcCommand.TEMP, oldPower)
    }

    fun cycleMode(): AcUpdate {
        val base = baseForModeChange()
        val next = base.nextMode()
        state = applyMode(base, next)
        return update(AcCommand.MODE, wasPoweredOn = state.power)
    }

    fun setMode(mode: AcMode): AcUpdate {
        val base = baseForModeChange()
        state = applyMode(base, mode)
        return update(AcCommand.MODE, wasPoweredOn = state.power)
    }

    fun enterDry(): AcUpdate = setMode(AcMode.DRY)

    fun cycleFan(): AcUpdate {
        val base = state.copy(
            clean = false,
            turbo = false,
            fan = if (state.turbo) state.previousFan else state.fan
        )
        val next = base.nextFan()
        state = base.copy(fan = next, previousFan = next).normalized()
        return update(AcCommand.FAN, wasPoweredOn = state.power)
    }

    fun setFan(fan: FanSpeed): AcUpdate {
        val base = state.copy(
            clean = false,
            turbo = false,
            fan = if (state.turbo) state.previousFan else state.fan
        )
        state = base.copy(fan = fan, previousFan = fan).normalized()
        return update(AcCommand.FAN, wasPoweredOn = state.power)
    }

    fun toggleIon(): AcUpdate {
        state = state.copy(ion = !state.ion)
        return update(AcCommand.ION, wasPoweredOn = state.power)
    }

    fun toggleSwing(): AcUpdate {
        state = state.copy(
            swing = if (state.swing == SwingMode.AUTO) SwingMode.OFF else SwingMode.AUTO
        )
        return update(AcCommand.SWING, wasPoweredOn = state.power)
    }

    fun setSwing(mode: SwingMode): AcUpdate {
        val safeMode = if (mode == SwingMode.COANDA &&
            !(state.model.supportsHeat && state.effectiveMode() == AcMode.HEAT)
        ) {
            SwingMode.LOW
        } else {
            mode
        }
        state = state.copy(swing = safeMode)
        return update(AcCommand.SWING, wasPoweredOn = state.power)
    }

    fun setHorizontalSwing(mode: HorizontalSwing): AcUpdate {
        state = state.copy(horizontalSwing = mode)
        return update(AcCommand.SWING_H, wasPoweredOn = state.power)
    }

    /** Shortcut for the AIR DIRECTION button: toggle the left/right sweep. */
    fun toggleHorizontalSwing(): AcUpdate {
        state = state.copy(
            horizontalSwing = if (state.horizontalSwing == HorizontalSwing.AUTO) {
                HorizontalSwing.OFF
            } else {
                HorizontalSwing.AUTO
            }
        )
        return update(AcCommand.SWING_H, wasPoweredOn = state.power)
    }

    fun toggleTurbo(): AcUpdate {
        if (state.turbo) {
            state = state.copy(turbo = false, fan = state.previousFan)
            return update(AcCommand.TURBO, wasPoweredOn = state.power, RemoteNotice.TurboOff)
        }

        val oldPower = state.power
        val jetFan = if (state.model == SharpModel.A907) FanSpeed.MAX else FanSpeed.HIGH
        state = state.copy(
            previousFan = state.fan,
            fan = jetFan,
            turbo = true,
            power = true,
            clean = false
        )
        return update(AcCommand.TURBO, wasPoweredOn = oldPower, RemoteNotice.TurboOn)
    }

    fun toggleClean(): AcUpdate {
        if (state.clean) {
            state = state.copy(clean = false)
            return update(
                AcCommand.CLEAN,
                wasPoweredOn = state.power,
                RemoteNotice.CleanOff
            )
        }

        val oldPower = state.power
        state = state.copy(
            clean = true,
            power = true,
            turbo = false
        )
        return update(
            AcCommand.CLEAN,
            wasPoweredOn = oldPower,
            RemoteNotice.CleanOn
        )
    }

    fun toggleAux(): AcUpdate {
        state = state.copy(auxOn = !state.auxOn)
        return update(AcCommand.DISPLAY, wasPoweredOn = state.power)
    }

    fun setTimer(type: TimerType, minutes: Int): AcUpdate {
        if (minutes < 30) return clearTimer()

        val oldPower = state.power
        val normalized = AcTimer(
            enabled = true,
            type = type,
            minutes = (minutes / 30) * 30
        ).normalized()
        state = state.copy(timer = normalized)
        return update(
            AcCommand.TIMER,
            wasPoweredOn = oldPower,
            RemoteNotice.TimerSet(normalized.type, normalized.minutes)
        )
    }

    fun clearTimer(): AcUpdate {
        if (!state.timer.enabled) {
            return AcUpdate(state, null, RemoteNotice.NothingToCancel)
        }
        state = state.copy(timer = AcTimer())
        return update(
            AcCommand.CANCEL,
            wasPoweredOn = state.power,
            RemoteNotice.TimerCleared
        )
    }

    fun cancel(): AcUpdate {
        val hadTimer = state.timer.enabled
        val hadTurbo = state.turbo
        if (!hadTimer && !hadTurbo) {
            return AcUpdate(state, null, RemoteNotice.NothingToCancel)
        }
        state = state.copy(
            timer = AcTimer(),
            turbo = false,
            fan = if (hadTurbo) state.previousFan else state.fan
        )
        return update(
            AcCommand.CANCEL,
            wasPoweredOn = state.power,
            if (hadTimer) RemoteNotice.TimerCleared else RemoteNotice.TurboOff
        )
    }

    fun presetComfort(): AcUpdate {
        val oldPower = state.power
        state = state.copy(
            power = true,
            mode = AcMode.COOL,
            temperature = 25,
            fan = FanSpeed.AUTO,
            swing = SwingMode.AUTO,
            ion = true,
            turbo = false,
            clean = false
        ).normalized()
        return update(AcCommand.PRESET, oldPower, RemoteNotice.ComfortApplied)
    }

    fun presetBaby(): AcUpdate {
        val oldPower = state.power
        state = state.copy(
            power = true,
            mode = AcMode.COOL,
            temperature = 27,
            fan = FanSpeed.LOW,
            swing = SwingMode.HIGHEST,
            ion = true,
            turbo = false,
            clean = false
        ).normalized()
        return update(AcCommand.PRESET, oldPower, RemoteNotice.BabyApplied)
    }

    /** Re-sends the current state without changing anything. */
    fun sendCurrentState(): AcUpdate =
        update(AcCommand.NONE, wasPoweredOn = state.power)

    fun setModel(model: SharpModel): AcUpdate {
        state = state.copy(model = model).normalized()
        return AcUpdate(
            state,
            null,
            RemoteNotice.ModelChanged(state.model)
        )
    }

    fun reset(): AcUpdate {
        state = AcState(model = state.model).normalized()
        return AcUpdate(state, null, RemoteNotice.ResetDone)
    }

    private fun baseForModeChange(): AcState {
        val base = if (state.turbo) {
            state.copy(turbo = false, fan = state.previousFan)
        } else {
            state
        }
        return base.copy(clean = false)
    }

    private fun applyMode(base: AcState, requested: AcMode): AcState {
        val available = base.availableModes()
        val mode = if (requested in available) requested else available.first()
        val forceAutoFan = mode == AcMode.AUTO || mode == AcMode.DRY || mode == AcMode.FAN
        return base.copy(
            mode = mode,
            fan = if (forceAutoFan) FanSpeed.AUTO else base.fan
        ).normalized()
    }

    private fun update(
        command: AcCommand,
        wasPoweredOn: Boolean,
        notice: RemoteNotice? = null
    ): AcUpdate {
        val frame = SharpFrameEncoder.encode(state, command, wasPoweredOn)
        return AcUpdate(state, frame, notice)
    }
}
