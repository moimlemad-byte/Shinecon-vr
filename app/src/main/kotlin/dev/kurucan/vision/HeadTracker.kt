package dev.kurucan.vision

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.opengl.Matrix
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.view.Surface
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Head orientation from gyroscope + accelerometer fusion; predicts ahead by the display latency. */
class HeadTracker(context: Context) : SensorEventListener {
    private val manager = context.getSystemService(SensorManager::class.java)
    private val rotation = manager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
        ?: manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val gyro = manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private var thread: HandlerThread? = null

    private val lock = Any()
    private val quat = floatArrayOf(0f, 0f, 0f, 1f)
    private val rate = FloatArray(3)
    private var stamp = 0L
    private var yawOffset = 0f
    private var recenterPending = true

    private val q = FloatArray(4)
    private val device = FloatArray(16)
    private val tmp = FloatArray(16)
    private val yaw = FloatArray(16)

    val available get() = rotation != null

    fun start() {
        val t = HandlerThread("head").also { it.start(); thread = it }
        val handler = Handler(t.looper)
        rotation?.let { manager.registerListener(this, it, 4000, handler) }
        gyro?.let { manager.registerListener(this, it, 4000, handler) }
    }

    fun stop() {
        manager.unregisterListener(this)
        thread?.quitSafely()
        thread = null
    }

    /** Head rotation speed (rad/s). */
    val turnRate get() = synchronized(lock) { sqrt(rate[0] * rate[0] + rate[1] * rate[1] + rate[2] * rate[2]) }

    fun correctYaw(delta: Float) {
        yawOffset -= delta
    }

    fun recenter() {
        recenterPending = true
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onSensorChanged(e: SensorEvent) {
        synchronized(lock) {
            if (e.sensor.type == Sensor.TYPE_GYROSCOPE) {
                e.values.copyInto(rate, 0, 0, 3)
            } else {
                // getQuaternionFromVector returns w,x,y,z.
                SensorManager.getQuaternionFromVector(q, e.values)
                quat[0] = q[1]; quat[1] = q[2]; quat[2] = q[3]; quat[3] = q[0]
                stamp = e.timestamp
            }
        }
    }

    /** [out]: rotation from head space to world (GL, y up). Called only from the GL thread. */
    fun read(out: FloatArray, displayRotation: Int) {
        val p = FloatArray(4)
        synchronized(lock) {
            if (stamp == 0L) {
                Matrix.setIdentityM(out, 0)
                return
            }
            val dt = ((SystemClock.elapsedRealtimeNanos() - stamp) * 1e-9f + DISPLAY_LATENCY).coerceIn(0f, 0.06f)
            integrate(quat, rate, dt, p)
        }
        quatToMatrix(p, device)
        headFromDevice(device, displayRotation, tmp)
        if (recenterPending) {
            yawOffset = atan2(tmp[8], tmp[10])
            recenterPending = false
        }
        Matrix.setRotateM(yaw, 0, Math.toDegrees(-yawOffset.toDouble()).toFloat(), 0f, 1f, 0f)
        Matrix.multiplyMM(out, 0, yaw, 0, tmp, 0)
    }

    companion object {
        private const val DISPLAY_LATENCY = 0.022f

        /** q * exp(w*dt/2): advance by the body-frame angular velocity. */
        fun integrate(q: FloatArray, w: FloatArray, dt: Float, out: FloatArray) {
            val n = sqrt(w[0] * w[0] + w[1] * w[1] + w[2] * w[2])
            val half = n * dt / 2f
            val s = if (n < 1e-5f) 0f else sin(half) / n
            val x = w[0] * s; val y = w[1] * s; val z = w[2] * s; val c = cos(half)
            out[0] = q[3] * x + q[0] * c + q[1] * z - q[2] * y
            out[1] = q[3] * y - q[0] * z + q[1] * c + q[2] * x
            out[2] = q[3] * z + q[0] * y - q[1] * x + q[2] * c
            out[3] = q[3] * c - q[0] * x - q[1] * y - q[2] * z
        }

        fun quatToMatrix(q: FloatArray, m: FloatArray) {
            val (x, y, z, w) = q
            m[0] = 1 - 2 * (y * y + z * z); m[4] = 2 * (x * y - z * w); m[8] = 2 * (x * z + y * w); m[12] = 0f
            m[1] = 2 * (x * y + z * w); m[5] = 1 - 2 * (x * x + z * z); m[9] = 2 * (y * z - x * w); m[13] = 0f
            m[2] = 2 * (x * z - y * w); m[6] = 2 * (y * z + x * w); m[10] = 1 - 2 * (x * x + y * y); m[14] = 0f
            m[3] = 0f; m[7] = 0f; m[11] = 0f; m[15] = 1f
        }

        /**
         * Converts Android's frame (phone held upright, z up) to the landscape screen and GL world.
         * Columns: the landscape screen's right, up and toward-viewer axes.
         */
        fun headFromDevice(r: FloatArray, displayRotation: Int, out: FloatArray) {
            val s = if (displayRotation == Surface.ROTATION_270) -1f else 1f
            for (c in 0..2) {
                val sx: Float; val sy: Float; val sz: Float
                when (c) {
                    0 -> { sx = -s * r[4]; sy = -s * r[5]; sz = -s * r[6] } // right = -y (ROTATION_90)
                    1 -> { sx = s * r[0]; sy = s * r[1]; sz = s * r[2] } // up = +x
                    else -> { sx = r[8]; sy = r[9]; sz = r[10] }
                }
                out[c * 4] = sx; out[c * 4 + 1] = sz; out[c * 4 + 2] = -sy; out[c * 4 + 3] = 0f
            }
            out[12] = 0f; out[13] = 0f; out[14] = 0f; out[15] = 1f
        }
    }
}
