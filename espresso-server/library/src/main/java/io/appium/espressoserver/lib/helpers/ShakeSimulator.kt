/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * See the NOTICE file distributed with this work for additional
 * information regarding copyright ownership.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.appium.espressoserver.lib.helpers

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorEventListener2
import android.hardware.SensorManager
import android.os.SystemClock
import android.util.SparseArray
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import io.appium.espressoserver.lib.handlers.exceptions.AppiumException
import io.appium.espressoserver.lib.helpers.ReflectionUtils.extractMethod
import java.lang.reflect.Field
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.util.IdentityHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.LockSupport

/**
 * Emulates a device shake inside the app process by feeding synthetic accelerometer events
 * to the listeners registered by the app. There is no public API for that, so the internal
 * event dispatching of the system sensor manager is called via reflection.
 * Real events of the affected sensors are muted for the duration of the shake, otherwise they
 * would be interleaved with the synthetic ones and break the shake detection.
 */
object ShakeSimulator {
    private val SUPPORTED_TYPES = setOf(
        Sensor.TYPE_ACCELEROMETER,
        Sensor.TYPE_LINEAR_ACCELERATION,
        Sensor.TYPE_ACCELEROMETER_UNCALIBRATED
    )
    private val sampleIntervalNs = TimeUnit.MILLISECONDS.toNanos(ShakeWaveform.SAMPLE_INTERVAL_MS)
    private val getHandleMethod: Method by lazy { extractMethod(Sensor::class.java, "getHandle") }

    @Volatile
    private var injecting = false

    private class RealEventsFilter(val delegate: SensorEventListener) : SensorEventListener2 {
        override fun onSensorChanged(event: SensorEvent) {
            if (injecting || event.sensor?.type !in SUPPORTED_TYPES) {
                delegate.onSensorChanged(event)
            }
        }

        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = delegate.onAccuracyChanged(sensor, accuracy)

        override fun onFlushCompleted(sensor: Sensor) {
            (delegate as? SensorEventListener2)?.onFlushCompleted(sensor)
        }
    }

    @Synchronized
    fun shake(durationMs: Int) {
        // Event queues with the original listeners replaced by the filtering ones
        val muted = IdentityHashMap<Any, SensorEventListener>()
        try {
            doShake(durationMs, muted)
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                muted.forEach { (queue, original) -> findField(queue.javaClass, "mListener").set(queue, original) }
            }
        }
    }

    private fun doShake(durationMs: Int, muted: IdentityHashMap<Any, SensorEventListener>) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val maxRange = (instrumentation.targetContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager)
            ?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.maximumRange
            ?: Float.POSITIVE_INFINITY
        val samples = ShakeWaveform.generate(durationMs, maxRange)
        val startNs = System.nanoTime()
        val baseTimestampNs = SystemClock.elapsedRealtimeNanos()
        samples.forEachIndexed { i, sample ->
            val offsetNs = i * sampleIntervalNs
            val waitNs = startNs + offsetNs - System.nanoTime()
            if (waitNs > 0) {
                LockSupport.parkNanos(waitNs)
            }
            var delivered = 0
            var failure: Throwable? = null
            instrumentation.runOnMainSync {
                try {
                    delivered = dispatch(sample, baseTimestampNs + offsetNs, muted)
                } catch (e: Throwable) {
                    failure = e
                }
            }
            failure?.let {
                throw AppiumException(
                    "Cannot emulate the shake. Make sure hidden API restrictions are disabled " +
                        "(see the 'ignoreHiddenApiPolicyError' capability): ${it.message}", it
                )
            }
            if (i == 0 && delivered == 0) {
                throw AppiumException(
                    "The app has no listeners registered for the accelerometer. " +
                        "Make sure the shake detector is active before calling the command"
                )
            }
        }
    }

    private fun dispatch(
        sample: ShakeWaveform.Sample, timestampNs: Long, muted: IdentityHashMap<Any, SensorEventListener>
    ): Int = sensorManagers().sumOf { dispatch(it, sample, timestampNs, muted) }

    // Each context caches its own sensor manager instance with its own listeners
    private fun sensorManagers(): List<SensorManager> {
        val targetContext = InstrumentationRegistry.getInstrumentation().targetContext
        val contexts = mutableListOf(targetContext, targetContext.applicationContext)
        val monitor = ActivityLifecycleMonitorRegistry.getInstance()
        Stage.values().filter { it != Stage.DESTROYED }
            .forEach { contexts.addAll(monitor.getActivitiesInStage(it)) }
        return contexts
            .mapNotNull { it.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }
            .distinct()
    }

    private fun dispatch(
        manager: SensorManager,
        sample: ShakeWaveform.Sample,
        timestampNs: Long,
        muted: IdentityHashMap<Any, SensorEventListener>
    ): Int {
        val listeners = findField(manager.javaClass, "mSensorListeners").get(manager) as Map<*, *>
        val queues = synchronized(listeners) { listeners.values.filterNotNull() }
        if (queues.isEmpty()) {
            return 0
        }
        val sensorsByHandle = manager.getSensorList(Sensor.TYPE_ALL)
            .filter { it.type in SUPPORTED_TYPES }
            .associateBy { getHandleMethod.invoke(it) as Int }
        var delivered = 0
        for (queue in queues) {
            val dispatchMethod = extractMethod(
                queue.javaClass, "dispatchSensorEvent",
                Int::class.javaPrimitiveType!!, FloatArray::class.java,
                Int::class.javaPrimitiveType!!, Long::class.javaPrimitiveType!!
            )
            @Suppress("UNCHECKED_CAST")
            val events = findField(queue.javaClass, "mSensorsEvents").get(queue) as SparseArray<Any>
            val registered = synchronized(events) {
                (0 until events.size()).map { events.keyAt(it) to getValuesSize(events.valueAt(it)) }
            }
            val targets = registered.filter { sensorsByHandle.containsKey(it.first) }
            if (targets.isNotEmpty()) {
                muteRealEvents(queue, muted)
            }
            for ((handle, valuesSize) in targets) {
                val values = toValues(sensorsByHandle.getValue(handle).type, sample, valuesSize)
                injecting = true
                try {
                    dispatchMethod.invoke(
                        queue, handle, values, SensorManager.SENSOR_STATUS_ACCURACY_HIGH, timestampNs
                    )
                    delivered++
                } catch (e: InvocationTargetException) {
                    // An exception in the app listener must not break the whole shake
                    AndroidLogger.warn("The sensor listener has thrown an exception: ${e.targetException}")
                } finally {
                    injecting = false
                }
            }
        }
        return delivered
    }

    private fun muteRealEvents(queue: Any, muted: IdentityHashMap<Any, SensorEventListener>) {
        if (muted.containsKey(queue)) {
            return
        }
        val field = findField(queue.javaClass, "mListener")
        val original = field.get(queue) as SensorEventListener
        field.set(queue, RealEventsFilter(original))
        muted[queue] = original
    }

    private fun getValuesSize(event: Any): Int =
        (findField(event.javaClass, "values").get(event) as FloatArray).size

    private fun toValues(sensorType: Int, sample: ShakeWaveform.Sample, size: Int): FloatArray {
        val values = FloatArray(size.coerceAtLeast(3))
        values[0] = sample.x
        values[1] = sample.y
        values[2] = if (sensorType == Sensor.TYPE_LINEAR_ACCELERATION) sample.z - ShakeWaveform.GRAVITY else sample.z
        return values
    }

    private fun findField(clazz: Class<*>, name: String): Field {
        var current: Class<*>? = clazz
        while (current != null) {
            try {
                return current.getDeclaredField(name).apply { isAccessible = true }
            } catch (e: NoSuchFieldException) {
                current = current.superclass
            }
        }
        throw NoSuchFieldException("Field '$name' is not defined for ${clazz.name}")
    }
}
