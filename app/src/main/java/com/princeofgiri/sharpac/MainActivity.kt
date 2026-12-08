package com.princeofgiri.sharpac

import android.content.DialogInterface
import android.content.res.ColorStateList
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.princeofgiri.sharpac.ir.AcPreferences
import com.princeofgiri.sharpac.ir.CarrierStatus
import com.princeofgiri.sharpac.ir.IrTransmitter
import com.princeofgiri.sharpac.protocol.AcCommand
import com.princeofgiri.sharpac.protocol.AcController
import com.princeofgiri.sharpac.protocol.AcMode
import com.princeofgiri.sharpac.protocol.AcUpdate
import com.princeofgiri.sharpac.protocol.FanSpeed
import com.princeofgiri.sharpac.protocol.HorizontalSwing
import com.princeofgiri.sharpac.protocol.RemoteNotice
import com.princeofgiri.sharpac.protocol.SharpFrameEncoder
import com.princeofgiri.sharpac.protocol.SharpIrPattern
import com.princeofgiri.sharpac.protocol.SharpModel
import com.princeofgiri.sharpac.protocol.SwingMode
import com.princeofgiri.sharpac.protocol.TimerType
import com.princeofgiri.sharpac.ui.DialButton
import com.princeofgiri.sharpac.ui.LcdDisplayView

class MainActivity : AppCompatActivity() {

    private lateinit var preferences: AcPreferences
    private lateinit var controller: AcController
    private lateinit var transmitter: IrTransmitter

    private lateinit var lcd: LcdDisplayView
    private lateinit var modelBadge: TextView
    private lateinit var footerModel: TextView
    private lateinit var warningBanner: View
    private lateinit var warningTitle: TextView
    private lateinit var warningText: TextView

    private lateinit var buttonJet: Button
    private lateinit var buttonClean: Button
    private lateinit var buttonDisplay: Button
    private lateinit var buttonPower: ImageButton
    private lateinit var buttonBaby: ImageButton
    private lateinit var buttonIon: ImageButton
    private lateinit var buttonSwing: Button
    private lateinit var buttonAirflow: Button
    private lateinit var buttonTimerOn: ImageButton
    private lateinit var buttonTimerOff: ImageButton

    private var pendingTransmissions = 0
    private var shuttingDown = false
    private var noEmitterToastShown = false
    private var activeToast: Toast? = null

    private val activeColor by lazy { ContextCompat.getColor(this, R.color.red) }
    private val inkColor by lazy { ContextCompat.getColor(this, R.color.ink) }
    private val warningColor by lazy { ContextCompat.getColor(this, R.color.warning_ink) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        preferences = AcPreferences(this)
        controller = AcController(preferences.loadState())
        transmitter = IrTransmitter(this)

        setContentView(R.layout.activity_main)
        bindViews()
        bindActions()
        applyHaptics(window.decorView)
        configureIrBanner()
        renderState()
        showWelcomeIfNeeded()
    }

    private fun bindViews() {
        lcd = findViewById(R.id.lcd_display)
        modelBadge = findViewById(R.id.model_badge)
        footerModel = findViewById(R.id.footer_model)
        warningBanner = findViewById(R.id.warning_banner)
        warningTitle = findViewById(R.id.warning_title)
        warningText = findViewById(R.id.warning_text)

        buttonJet = findViewById(R.id.button_jet)
        buttonClean = findViewById(R.id.button_clean)
        buttonDisplay = findViewById(R.id.button_display)
        buttonPower = findViewById(R.id.button_power)
        buttonBaby = findViewById(R.id.button_baby)
        buttonIon = findViewById(R.id.button_ion)
        buttonSwing = findViewById(R.id.button_swing)
        buttonAirflow = findViewById(R.id.button_airflow)
        buttonTimerOn = findViewById(R.id.button_timer_on)
        buttonTimerOff = findViewById(R.id.button_timer_off)
    }

    private fun bindActions() {
        findViewById<Button>(R.id.button_comfort).setOnClickListener {
            applyUpdate(controller.presetComfort())
        }
        buttonPower.setOnClickListener {
            applyUpdate(controller.powerToggle())
        }
        buttonBaby.setOnClickListener {
            applyUpdate(controller.presetBaby())
        }
        buttonJet.setOnClickListener {
            applyUpdate(controller.toggleTurbo())
        }
        buttonIon.setOnClickListener {
            val update = controller.toggleIon()
            applyUpdate(
                update,
                getString(if (update.state.ion) R.string.toast_ion_on else R.string.toast_ion_off)
            )
        }

        findViewById<DialButton>(R.id.button_temp_up).setOnClickListener {
            applyUpdate(controller.setTemperature(1))
        }
        findViewById<DialButton>(R.id.button_temp_down).setOnClickListener {
            applyUpdate(controller.setTemperature(-1))
        }
        findViewById<DialButton>(R.id.button_dry).setOnClickListener {
            val update = controller.enterDry()
            applyUpdate(update, getString(R.string.toast_mode_set, modeLabel(update.state.mode)))
        }
        findViewById<DialButton>(R.id.button_mode).apply {
            setOnClickListener {
                val update = controller.cycleMode()
                applyUpdate(update, getString(R.string.toast_mode_set, modeLabel(update.state.mode)))
            }
            setOnLongClickListener {
                showModeDialog()
                true
            }
        }
        findViewById<DialButton>(R.id.button_fan).apply {
            setOnClickListener {
                val update = controller.cycleFan()
                applyUpdate(update, getString(R.string.toast_fan_set, fanLabel(update.state.fan)))
            }
            setOnLongClickListener {
                showFanDialog()
                true
            }
        }

        buttonSwing.setOnClickListener {
            val update = controller.toggleSwing()
            applyUpdate(
                update,
                getString(
                    if (update.state.swing == SwingMode.AUTO) {
                        R.string.toast_swing_on
                    } else {
                        R.string.toast_swing_off
                    }
                )
            )
        }
        buttonAirflow.setOnClickListener { showHorizontalSwingDialog() }
        buttonAirflow.setOnLongClickListener {
            val update = controller.toggleHorizontalSwing()
            applyUpdate(
                update,
                getString(
                    if (update.state.horizontalSwing == HorizontalSwing.AUTO) {
                        R.string.toast_swing_h_on
                    } else {
                        R.string.toast_swing_h_off
                    }
                )
            )
            true
        }
        buttonSwing.setOnLongClickListener {
            showVerticalSwingDialog()
            true
        }
        buttonTimerOn.setOnClickListener { showTimerDialog(TimerType.ON) }
        buttonTimerOff.setOnClickListener { showTimerDialog(TimerType.OFF) }
        buttonClean.setOnClickListener {
            applyUpdate(controller.toggleClean())
        }
        findViewById<Button>(R.id.button_cancel).setOnClickListener {
            applyUpdate(controller.cancel())
        }
        buttonDisplay.setOnClickListener {
            val update = controller.toggleAux()
            val text = if (update.state.model == SharpModel.A907) {
                getString(
                    if (update.state.auxOn) R.string.toast_econo_on else R.string.toast_econo_off
                )
            } else {
                getString(
                    if (update.state.auxOn) R.string.toast_display_on else R.string.toast_display_off
                )
            }
            applyUpdate(update, text)
        }
        findViewById<Button>(R.id.button_reset).setOnClickListener {
            confirmReset()
        }
        findViewById<ImageButton>(R.id.button_settings).setOnClickListener {
            showSettingsDialog()
        }
    }

    private fun applyUpdate(update: AcUpdate, customToast: String? = null) {
        preferences.saveState(update.state)
        renderState()

        val notice = update.notice?.let(::noticeText)
        if (notice != null) {
            toast(notice)
        } else if (!customToast.isNullOrBlank()) {
            toast(customToast)
        }

        val frame = update.frame
        if (frame != null) {
            if (transmitter.hasEmitter) {
                sendFrame(frame)
            } else {
                showNoEmitterFeedback()
            }
        }
    }

    private fun sendFrame(frame: ByteArray) {
        if (!transmitter.hasEmitter) return
        val repeats = if (preferences.sendTwice) 2 else 1
        val pattern = SharpIrPattern.build(frame, repeats)

        pendingTransmissions++
        lcd.setSending(true)
        transmitter.transmit(pattern) { error ->
            if (shuttingDown) return@transmit
            pendingTransmissions = (pendingTransmissions - 1).coerceAtLeast(0)
            if (pendingTransmissions == 0) {
                lcd.setSending(false)
            }
            if (error != null) {
                val detail = error.message?.takeIf { it.isNotBlank() }
                    ?: error.javaClass.simpleName
                toast(getString(R.string.ir_error, detail))
            }
        }
    }

    private fun sendCurrentState() {
        if (!transmitter.hasEmitter) {
            showNoEmitterFeedback()
            return
        }
        val update = controller.sendCurrentState()
        val frame = update.frame ?: return
        sendFrame(frame)
        toast(getString(R.string.toast_state_sent))
    }

    private fun showNoEmitterFeedback() {
        if (noEmitterToastShown) return
        noEmitterToastShown = true
        toast(getString(R.string.ir_unavailable_title))
    }

    private fun renderState() {
        val state = controller.state
        lcd.setAcState(state)

        modelBadge.text = state.model.displayName
        footerModel.text = getString(R.string.footer_model_format, state.model.displayName)

        tintIcon(buttonIon, state.power && state.ion)
        tintLabeledIcon(buttonSwing, state.swing != SwingMode.OFF)
        tintLabeledIcon(buttonAirflow, state.horizontalSwing != HorizontalSwing.OFF)
        tintIcon(buttonTimerOn, state.timer.enabled && state.timer.type == TimerType.ON)
        tintIcon(buttonTimerOff, state.timer.enabled && state.timer.type == TimerType.OFF)

        buttonJet.setTextColor(if (state.turbo) activeColor else inkColor)
        buttonClean.setTextColor(if (state.clean) activeColor else inkColor)
        buttonDisplay.setTextColor(if (state.auxOn) activeColor else inkColor)
        buttonPower.imageTintList = ColorStateList.valueOf(activeColor)
    }

    private fun tintIcon(button: ImageButton, selected: Boolean) {
        button.imageTintList = ColorStateList.valueOf(if (selected) activeColor else inkColor)
    }

    private fun tintLabeledIcon(button: Button, selected: Boolean) {
        val color = if (selected) activeColor else inkColor
        button.setTextColor(color)
        button.compoundDrawableTintList = ColorStateList.valueOf(color)
    }

    private fun configureIrBanner() {
        when {
            !transmitter.hasEmitter -> {
                warningBanner.visibility = View.VISIBLE
                warningTitle.text = getString(R.string.ir_unavailable_title)
                warningText.text = getString(R.string.ir_unavailable_text)
                warningText.setTextColor(warningColor)
            }

            transmitter.carrierStatus == CarrierStatus.UNSUPPORTED -> {
                warningBanner.visibility = View.VISIBLE
                warningTitle.text = getString(R.string.ir_carrier_warning_title)
                warningText.text = getString(R.string.ir_carrier_warning)
                warningText.setTextColor(warningColor)
            }

            else -> warningBanner.visibility = View.GONE
        }
    }

    private fun showWelcomeIfNeeded() {
        if (!preferences.isFirstLaunch) return
        preferences.isFirstLaunch = false
        AlertDialog.Builder(this)
            .setTitle(R.string.welcome_title)
            .setMessage(R.string.welcome_message)
            .setPositiveButton(R.string.welcome_ok, null)
            .setNeutralButton(R.string.welcome_help) { _, _ -> showHelpDialog() }
            .show()
    }

    private fun showTimerDialog(type: TimerType) {
        val view = layoutInflater.inflate(R.layout.dialog_timer, null)
        val hoursPicker = view.findViewById<NumberPicker>(R.id.timer_hours)
        val minutesPicker = view.findViewById<NumberPicker>(R.id.timer_minutes)
        val message = view.findViewById<TextView>(R.id.timer_message)

        hoursPicker.minValue = 0
        hoursPicker.maxValue = 12
        hoursPicker.wrapSelectorWheel = false
        minutesPicker.minValue = 0
        minutesPicker.maxValue = 1
        minutesPicker.displayedValues = arrayOf("00", "30")
        minutesPicker.wrapSelectorWheel = false

        val current = controller.state.timer
        if (current.enabled && current.type == type) {
            hoursPicker.value = (current.minutes / 60).coerceIn(0, 12)
            minutesPicker.value = if (current.minutes % 60 >= 30) 1 else 0
        } else {
            hoursPicker.value = 1
            minutesPicker.value = 0
        }

        val verb = getString(
            if (type == TimerType.ON) R.string.dialog_timer_on_verb else R.string.dialog_timer_off_verb
        )
        message.text = getString(R.string.dialog_timer_hint, verb)

        val dialog = AlertDialog.Builder(this)
            .setTitle(
                if (type == TimerType.ON) {
                    R.string.dialog_timer_title_on
                } else {
                    R.string.dialog_timer_title_off
                }
            )
            .setView(view)
            .setPositiveButton(R.string.dialog_timer_set, null)
            .setNeutralButton(R.string.dialog_timer_clear, null)
            .setNegativeButton(R.string.cancel, null)
            .create()
        dialog.show()

        dialog.getButton(DialogInterface.BUTTON_POSITIVE)?.setOnClickListener {
            val total = hoursPicker.value * 60 + minutesPicker.value * 30
            dialog.dismiss()
            if (total < 30) {
                applyUpdate(controller.clearTimer())
            } else {
                applyUpdate(controller.setTimer(type, total))
            }
        }
        dialog.getButton(DialogInterface.BUTTON_NEUTRAL)?.setOnClickListener {
            dialog.dismiss()
            applyUpdate(controller.clearTimer())
        }
    }

    private fun showModeDialog() {
        val state = controller.state
        val modes = state.availableModes()
        showChoiceDialog(
            titleRes = R.string.dialog_mode_title,
            labels = modes.map(::modeLabel),
            checkedIndex = modes.indexOf(state.mode)
        ) { index ->
            val update = controller.setMode(modes[index])
            applyUpdate(update, getString(R.string.toast_mode_set, modeLabel(update.state.mode)))
        }
    }

    private fun showFanDialog() {
        val state = controller.state
        val speeds = state.availableFanSpeeds()
        showChoiceDialog(
            titleRes = R.string.dialog_fan_title,
            labels = speeds.map(::fanLabel),
            checkedIndex = speeds.indexOf(state.fan)
        ) { index ->
            val update = controller.setFan(speeds[index])
            applyUpdate(update, getString(R.string.toast_fan_set, fanLabel(update.state.fan)))
        }
    }

    private fun showVerticalSwingDialog() {
        val state = controller.state
        val options = mutableListOf(
            SwingMode.AUTO,
            SwingMode.HIGHEST,
            SwingMode.MIDDLE,
            SwingMode.LOW
        )
        if (state.model.supportsHeat && state.effectiveMode() == AcMode.HEAT) {
            options.add(SwingMode.COANDA)
        }
        options.add(SwingMode.OFF)
        showChoiceDialog(
            titleRes = R.string.dialog_swing_v_title,
            hint = getString(R.string.dialog_swing_v_hint),
            labels = options.map(::swingLabel),
            checkedIndex = options.indexOf(state.swing)
        ) { index ->
            val update = controller.setSwing(options[index])
            applyUpdate(
                update,
                getString(R.string.toast_swing_v_set, swingLabel(update.state.swing))
            )
        }
    }

    private fun showHorizontalSwingDialog() {
        val state = controller.state
        val options = listOf(
            HorizontalSwing.LEFT,
            HorizontalSwing.MIDDLE,
            HorizontalSwing.RIGHT,
            HorizontalSwing.AUTO,
            HorizontalSwing.OFF
        )
        showChoiceDialog(
            titleRes = R.string.dialog_airflow_title,
            hint = getString(R.string.dialog_airflow_hint),
            labels = options.map(::horizontalSwingLabel),
            checkedIndex = options.indexOf(state.horizontalSwing)
        ) { index ->
            val update = controller.setHorizontalSwing(options[index])
            applyUpdate(
                update,
                getString(
                    R.string.toast_airflow_set,
                    horizontalSwingLabel(update.state.horizontalSwing)
                )
            )
        }
    }

    /**
     * Diagnostic for the undocumented horizontal-swing nibble. Each entry
     * sends a complete, valid state frame with a different byte 8 high nibble
     * and special command. The dialog stays open so the user can try them all
     * and report which one moves the left/right louver.
     */
    private fun showHorizontalDiagnosticDialog() {
        val view = layoutInflater.inflate(R.layout.dialog_diagnostic, null)
        val container = view.findViewById<LinearLayout>(R.id.diagnostic_buttons)
        val status = view.findViewById<TextView>(R.id.diagnostic_status)
        val sweepButton = view.findViewById<Button>(R.id.diagnostic_sweep)

        val candidates = listOf(
            HorizontalCandidate("H1", "Kiri", 0x20, 0x00),
            HorizontalCandidate("H2", "Tengah", 0x10, 0x00),
            HorizontalCandidate("H3", "Kanan", 0x30, 0x00),
            HorizontalCandidate("H4", "Ayun", 0xF0, 0x00),
            HorizontalCandidate("H5", "Kiri", 0x20, 0x06),
            HorizontalCandidate("H6", "Tengah", 0x10, 0x06),
            HorizontalCandidate("H7", "Kanan", 0x30, 0x06),
            HorizontalCandidate("H8", "Ayun", 0xF0, 0x06)
        )

        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.diagnose_title)
            .setView(view)
            .setNegativeButton(R.string.settings_close, null)
            .create()

        val handler = Handler(Looper.getMainLooper())
        var sweepIndex = 0
        val sweep = object : Runnable {
            override fun run() {
                if (sweepIndex >= candidates.size) {
                    status.text = getString(R.string.diagnose_sweep_done)
                    sweepButton.text = getString(R.string.diagnose_sweep_repeat)
                    sweepButton.isEnabled = true
                    return
                }
                val candidate = candidates[sweepIndex]
                status.text = getString(
                    R.string.diagnose_sweep_sending,
                    candidate.code,
                    sweepIndex + 1,
                    candidates.size
                )
                if (!sendHorizontalCandidate(candidate)) {
                    status.text = getString(R.string.ir_unavailable_title)
                    sweepButton.isEnabled = true
                    return
                }
                sweepIndex++
                handler.postDelayed(this, 4_000)
            }
        }

        sweepButton.setOnClickListener {
            handler.removeCallbacks(sweep)
            sweepIndex = 0
            sweepButton.isEnabled = false
            sweepButton.text = getString(R.string.diagnose_sweep)
            sweep.run()
        }
        dialog.setOnDismissListener { handler.removeCallbacks(sweep) }
        dialog.show()

        candidates.forEach { candidate ->
            val button = Button(this).apply {
                text = getString(
                    R.string.diagnose_candidate,
                    candidate.code,
                    candidate.label,
                    candidate.horizontalBits,
                    candidate.special
                )
                textSize = 12f
                setOnClickListener {
                    if (sendHorizontalCandidate(candidate)) {
                        status.text = getString(R.string.diagnose_sent, candidate.code)
                    }
                }
            }
            container.addView(
                button,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(44)
                )
            )
        }
    }

    private fun sendHorizontalCandidate(candidate: HorizontalCandidate): Boolean {
        if (!transmitter.hasEmitter) {
            showNoEmitterFeedback()
            return false
        }
        val base = controller.state.copy(
            power = true,
            mode = AcMode.COOL,
            temperature = 25,
            fan = FanSpeed.AUTO,
            clean = false,
            turbo = false,
            swing = SwingMode.OFF,
            horizontalSwing = HorizontalSwing.OFF
        )
        val frame = SharpFrameEncoder.encode(
            base,
            AcCommand.NONE,
            wasPoweredOn = controller.state.power
        )
        sendFrame(
            SharpFrameEncoder.withHorizontalOverride(
                frame,
                candidate.horizontalBits,
                candidate.special
            )
        )
        return true
    }

    private data class HorizontalCandidate(
        val code: String,
        val label: String,
        val horizontalBits: Int,
        val special: Int
    )

    /**
     * AlertDialog cannot show a message and a single-choice list at the same
     * time, and the framework list indicators are not themed with colorAccent
     * on all API levels. A small RadioGroup gives both a hint and consistent
     * red buttons.
     */
    private fun showChoiceDialog(
        titleRes: Int,
        labels: List<String>,
        checkedIndex: Int,
        hint: String? = null,
        onSelected: (Int) -> Unit
    ) {
        val view = layoutInflater.inflate(R.layout.dialog_choice, null)
        val hintView = view.findViewById<TextView>(R.id.choice_hint)
        val group = view.findViewById<RadioGroup>(R.id.choice_group)

        if (hint.isNullOrBlank()) {
            hintView.visibility = View.GONE
        } else {
            hintView.visibility = View.VISIBLE
            hintView.text = hint
        }

        val tint = ColorStateList.valueOf(activeColor)
        val textColor = ContextCompat.getColor(this, R.color.ink_dark)
        val params = RadioGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        labels.forEachIndexed { index, label ->
            val radio = RadioButton(this).apply {
                id = View.generateViewId()
                text = label
                textSize = 15f
                setTextColor(textColor)
                buttonTintList = tint
                setPadding(0, dp(7), 0, dp(7))
                isChecked = index == checkedIndex
            }
            group.addView(radio, params)
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle(titleRes)
            .setView(view)
            .setNegativeButton(R.string.cancel, null)
            .create()
        dialog.show()

        group.setOnCheckedChangeListener { _, checkedId ->
            val index = group.indexOfChild(group.findViewById(checkedId))
            if (index >= 0) {
                dialog.dismiss()
                onSelected(index)
            }
        }
    }

    private fun confirmReset() {
        AlertDialog.Builder(this)
            .setTitle(R.string.confirm_reset_title)
            .setMessage(R.string.confirm_reset_message)
            .setPositiveButton(R.string.confirm_reset_yes) { _, _ ->
                applyUpdate(controller.reset())
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showSettingsDialog() {
        val view = layoutInflater.inflate(R.layout.dialog_settings, null)
        val modelGroup = view.findViewById<RadioGroup>(R.id.model_group)
        val repeat = view.findViewById<CheckBox>(R.id.settings_repeat)
        val haptics = view.findViewById<CheckBox>(R.id.settings_haptics)
        val carrier = view.findViewById<TextView>(R.id.settings_carrier_status)

        when (controller.state.model) {
            SharpModel.A903 -> modelGroup.check(R.id.model_a903)
            SharpModel.A907 -> modelGroup.check(R.id.model_a907)
            SharpModel.A705 -> modelGroup.check(R.id.model_a705)
        }

        repeat.isChecked = preferences.sendTwice
        haptics.isChecked = preferences.haptics

        carrier.text = when {
            !transmitter.hasEmitter -> getString(R.string.ir_unavailable_title)
            transmitter.carrierStatus == CarrierStatus.SUPPORTED -> {
                getString(R.string.settings_carrier_ok)
            }

            transmitter.carrierStatus == CarrierStatus.UNSUPPORTED -> {
                getString(R.string.settings_carrier_bad)
            }

            else -> getString(R.string.settings_carrier_unknown)
        }
        carrier.setTextColor(
            if (!transmitter.hasEmitter || transmitter.carrierStatus == CarrierStatus.UNSUPPORTED) {
                warningColor
            } else {
                ContextCompat.getColor(this, R.color.ink_soft)
            }
        )

        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.settings_title)
            .setView(view)
            .setPositiveButton(R.string.settings_close, null)
            .create()
        dialog.show()

        modelGroup.setOnCheckedChangeListener { _, checkedId ->
            val model = when (checkedId) {
                R.id.model_a903 -> SharpModel.A903
                R.id.model_a907 -> SharpModel.A907
                R.id.model_a705 -> SharpModel.A705
                else -> return@setOnCheckedChangeListener
            }
            if (model != controller.state.model) {
                applyUpdate(controller.setModel(model))
            }
        }
        repeat.setOnCheckedChangeListener { _, checked ->
            preferences.sendTwice = checked
        }
        haptics.setOnCheckedChangeListener { _, checked ->
            preferences.haptics = checked
            applyHaptics(window.decorView)
        }

        view.findViewById<Button>(R.id.settings_send_state).setOnClickListener {
            dialog.dismiss()
            sendCurrentState()
        }
        view.findViewById<Button>(R.id.settings_diagnose_horizontal).setOnClickListener {
            dialog.dismiss()
            showHorizontalDiagnosticDialog()
        }
        view.findViewById<Button>(R.id.settings_help).setOnClickListener {
            dialog.dismiss()
            showHelpDialog()
        }
        view.findViewById<Button>(R.id.settings_about).setOnClickListener {
            dialog.dismiss()
            showAboutDialog()
        }
        view.findViewById<Button>(R.id.settings_licenses).setOnClickListener {
            dialog.dismiss()
            showLicensesDialog()
        }
    }

    private fun showHelpDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.help_title)
            .setMessage(R.string.help_text)
            .setPositiveButton(R.string.settings_close, null)
            .show()
    }

    private fun showAboutDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.about_title)
            .setMessage(getString(R.string.about_text, BuildConfig.VERSION_NAME))
            .setPositiveButton(R.string.settings_close, null)
            .show()
    }

    private fun showLicensesDialog() {
        val text = try {
            assets.open("THIRD-PARTY-NOTICES.txt").bufferedReader().use { it.readText() }
        } catch (t: Throwable) {
            getString(R.string.licenses_read_error, t.message ?: t.javaClass.simpleName)
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.licenses_title)
            .setMessage(text)
            .setPositiveButton(R.string.settings_close, null)
            .show()
    }

    private fun noticeText(notice: RemoteNotice): String = when (notice) {
        RemoteNotice.PowerOn -> getString(R.string.toast_power_on)
        RemoteNotice.PowerOff -> getString(R.string.toast_power_off)
        RemoteNotice.TemperatureMinimum -> getString(R.string.toast_temp_min)
        RemoteNotice.TemperatureMaximum -> getString(R.string.toast_temp_max)
        RemoteNotice.TemperatureUnavailable -> getString(R.string.toast_temp_unavailable)
        RemoteNotice.ComfortApplied -> getString(R.string.toast_comfort)
        RemoteNotice.BabyApplied -> getString(R.string.toast_baby)
        RemoteNotice.TurboOn -> getString(R.string.toast_jet_on)
        RemoteNotice.TurboOff -> getString(R.string.toast_jet_off)
        RemoteNotice.TimerCleared -> getString(R.string.toast_timer_cleared)
        RemoteNotice.NothingToCancel -> getString(R.string.toast_nothing_to_cancel)
        RemoteNotice.CleanOn -> getString(R.string.toast_clean_on)
        RemoteNotice.CleanOff -> getString(R.string.toast_clean_off)
        RemoteNotice.ResetDone -> getString(R.string.reset_done)
        is RemoteNotice.ModelChanged -> {
            getString(R.string.toast_model_changed, notice.model.displayName)
        }

        is RemoteNotice.TimerSet -> {
            val format = if (notice.type == TimerType.ON) {
                R.string.toast_timer_on_set
            } else {
                R.string.toast_timer_off_set
            }
            getString(format, durationLabel(notice.minutes))
        }
    }

    private fun durationLabel(minutes: Int): String {
        val hours = minutes / 60
        val remainder = minutes % 60
        return when {
            hours == 0 -> getString(R.string.minutes_only, remainder)
            remainder == 0 -> getString(R.string.hours_only, hours)
            else -> getString(R.string.hours_minutes, hours, remainder)
        }
    }

    private fun modeLabel(mode: AcMode): String = getString(
        when (mode) {
            AcMode.AUTO -> R.string.mode_auto
            AcMode.COOL -> R.string.mode_cool
            AcMode.DRY -> R.string.mode_dry
            AcMode.HEAT -> R.string.mode_heat
            AcMode.FAN -> R.string.mode_fan
        }
    )

    private fun fanLabel(fan: FanSpeed): String = getString(
        when (fan) {
            FanSpeed.AUTO -> R.string.fan_auto
            FanSpeed.LOW -> R.string.fan_low
            FanSpeed.MEDIUM -> R.string.fan_medium
            FanSpeed.HIGH -> R.string.fan_high
            FanSpeed.MAX -> R.string.fan_max
        }
    )

    private fun swingLabel(mode: SwingMode): String = getString(
        when (mode) {
            SwingMode.OFF -> R.string.swing_off
            SwingMode.AUTO -> R.string.swing_auto
            SwingMode.HIGHEST -> R.string.swing_highest
            SwingMode.MIDDLE -> R.string.swing_middle
            SwingMode.LOW -> R.string.swing_low
            SwingMode.COANDA -> R.string.swing_coanda
        }
    )

    private fun horizontalSwingLabel(mode: HorizontalSwing): String = getString(
        when (mode) {
            HorizontalSwing.OFF -> R.string.swing_h_off
            HorizontalSwing.LEFT -> R.string.swing_h_left
            HorizontalSwing.MIDDLE -> R.string.swing_h_middle
            HorizontalSwing.RIGHT -> R.string.swing_h_right
            HorizontalSwing.AUTO -> R.string.swing_h_auto
        }
    )

    private fun applyHaptics(view: View) {
        view.isHapticFeedbackEnabled = preferences.haptics
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                applyHaptics(view.getChildAt(index))
            }
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun toast(message: String) {
        activeToast?.cancel()
        activeToast = Toast.makeText(this, message, Toast.LENGTH_SHORT).also { it.show() }
    }

    override fun onDestroy() {
        shuttingDown = true
        transmitter.shutdown()
        activeToast?.cancel()
        super.onDestroy()
    }
}
