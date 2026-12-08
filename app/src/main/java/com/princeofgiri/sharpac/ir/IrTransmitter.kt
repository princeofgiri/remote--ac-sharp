package com.princeofgiri.sharpac.ir

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.princeofgiri.sharpac.protocol.SharpFrameEncoder
import java.util.concurrent.Executors

enum class CarrierStatus { SUPPORTED, UNKNOWN, UNSUPPORTED }

/**
 * Thin wrapper around Android's ConsumerIrManager. Transmission is serialized
 * on a worker thread because ConsumerIrManager.transmit() blocks for the
 * duration of the pattern (~0.25 s).
 */
class IrTransmitter(context: Context) {
    private val manager =
        context.applicationContext.getSystemService(Context.CONSUMER_IR_SERVICE)
            as? android.hardware.ConsumerIrManager
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    val hasEmitter: Boolean
        get() = try {
            manager?.hasIrEmitter() == true
        } catch (_: Throwable) {
            false
        }

    val carrierStatus: CarrierStatus
        get() {
            val ir = manager ?: return CarrierStatus.UNSUPPORTED
            return try {
                val ranges = ir.carrierFrequencies
                if (ranges == null || ranges.isEmpty()) {
                    CarrierStatus.UNKNOWN
                } else if (ranges.any { SharpFrameEncoder.FREQUENCY_HZ in it.minFrequency..it.maxFrequency }) {
                    CarrierStatus.SUPPORTED
                } else {
                    CarrierStatus.UNSUPPORTED
                }
            } catch (_: Throwable) {
                CarrierStatus.UNKNOWN
            }
        }

    fun transmit(pattern: IntArray, callback: (Throwable?) -> Unit) {
        val ir = manager
        if (ir == null || !hasEmitter) {
            callback(IllegalStateException("IR blaster tidak tersedia"))
            return
        }
        executor.execute {
            var error: Throwable? = null
            try {
                ir.transmit(SharpFrameEncoder.FREQUENCY_HZ, pattern)
            } catch (t: Throwable) {
                error = t
            }
            mainHandler.post { callback(error) }
        }
    }

    fun shutdown() {
        executor.shutdownNow()
    }
}
