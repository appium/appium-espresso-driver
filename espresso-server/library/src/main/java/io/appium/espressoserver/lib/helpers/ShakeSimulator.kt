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
 * Emulates a shake by feeding synthetic accelerometer events to the app's sensor listeners
 * via the internals of the system sensor manager. Real events of these sensors are muted meanwhile.
 */
object ShakeSimulator {
    private val SUPPORTED_TYPES = setOf(
        Sensor.TYPE_ACCELEROMETER,
        Sensor.TYPE_LINEAR_ACCELERATION,
        Sensor.TYPE_ACCELEROMETER_UNCALIBRATED
    )
    private val sampleIntervalNs = TimeUnit.MILLISECONDS.toNanos(ShakeWaveform.SAMPLE_INTERVAL_MS)

    private val getHandleMethod: Method by lazy { extractMethod(Sensor::class.java, "getHandle") }
    private val queueClass: Class<*> by lazy { Class.forName("android.hardware.SystemSensorManager\$SensorEventQueue") }
    private val managerListenersField: Field by lazy {
        findField(Class.forName("android.hardware.SystemSensorManager"), "mSensorListeners")
    }
    private val queueEventsField: Field by lazy { findField(queueClass, "mSensorsEvents") }
    private val queueListenerField: Field by lazy { findField(queueClass, "mListener") }
    private val queueDispatchMethod: Method by lazy {
        extractMethod(
            queueClass, "dispatchSensorEvent",
            Int::class.javaPrimitiveType!!, FloatArray::class.java,
            Int::class.javaPrimitiveType!!, Long::class.javaPrimitiveType!!
        )
    }

    @Volatile
    private var injecting = false

    private class RealEventsFilter(val delegate: SensorEventListener) : SensorEventListener2 {
        @Volatile
        var muting = true

        override fun onSensorChanged(event: SensorEvent) {
            if (!muting || injecting || event.sensor?.type !in SUPPORTED_TYPES) {
                delegate.onSensorChanged(event)
            }
        }

        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = delegate.onAccuracyChanged(sensor, accuracy)

        override fun onFlushCompleted(sensor: Sensor) {
            (delegate as? SensorEventListener2)?.onFlushCompleted(sensor)
        }
    }

    /** State of a single shake: muted event queues and the per-manager sensor lookups */
    private class Session {
        val muted = IdentityHashMap<Any, RealEventsFilter>()
        val sensorsByHandle = IdentityHashMap<SensorManager, Map<Int, Sensor>>()
    }

    @Synchronized
    fun shake(durationMs: Int) {
        val session = Session()
        try {
            doShake(durationMs, session)
        } finally {
            restoreListeners(session)
        }
    }

    // Must never throw to not mask the original failure
    private fun restoreListeners(session: Session) {
        session.muted.values.forEach { it.muting = false }
        try {
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                session.muted.forEach { (queue, filter) ->
                    try {
                        queueListenerField.set(queue, filter.delegate)
                    } catch (e: Exception) {
                        AndroidLogger.error("Cannot restore the original sensor listener", e)
                    }
                }
            }
        } catch (e: Exception) {
            AndroidLogger.error("Cannot restore the original sensor listeners", e)
        }
    }

    private fun doShake(durationMs: Int, session: Session) {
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
            var targetsFound = 0
            var failure: Throwable? = null
            instrumentation.runOnMainSync {
                try {
                    targetsFound = dispatch(sample, baseTimestampNs + offsetNs, session)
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
            if (i == 0 && targetsFound == 0) {
                throw AppiumException(
                    "The app has no listeners registered for the accelerometer. " +
                        "Make sure the shake detector is active before calling the command"
                )
            }
        }
    }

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

    /** @return the number of sensor registrations the sample was dispatched to */
    private fun dispatch(sample: ShakeWaveform.Sample, timestampNs: Long, session: Session): Int =
        sensorManagers().sumOf { dispatch(it, sample, timestampNs, session) }

    private fun dispatch(manager: SensorManager, sample: ShakeWaveform.Sample, timestampNs: Long, session: Session): Int {
        val listeners = managerListenersField.get(manager) as Map<*, *>
        val queues = synchronized(listeners) { listeners.values.filterNotNull() }
        if (queues.isEmpty()) {
            return 0
        }
        val sensorsByHandle = session.sensorsByHandle.getOrPut(manager) {
            manager.getSensorList(Sensor.TYPE_ALL)
                .filter { it.type in SUPPORTED_TYPES }
                .associateBy { getHandleMethod.invoke(it) as Int }
        }
        var found = 0
        for (queue in queues) {
            @Suppress("UNCHECKED_CAST")
            val events = queueEventsField.get(queue) as SparseArray<SensorEvent>
            val targets = synchronized(events) {
                (0 until events.size())
                    .filter { sensorsByHandle.containsKey(events.keyAt(it)) }
                    .map { events.keyAt(it) to events.valueAt(it).values.size }
            }
            if (targets.isEmpty()) {
                continue
            }
            muteRealEvents(queue, session)
            for ((handle, valuesSize) in targets) {
                found++
                val values = toValues(sensorsByHandle.getValue(handle).type, sample, valuesSize)
                injecting = true
                try {
                    queueDispatchMethod.invoke(
                        queue, handle, values, SensorManager.SENSOR_STATUS_ACCURACY_HIGH, timestampNs
                    )
                } catch (e: InvocationTargetException) {
                    // An exception in the app listener must not break the whole shake
                    AndroidLogger.warn("The sensor listener has thrown an exception: ${e.targetException}")
                } finally {
                    injecting = false
                }
            }
        }
        return found
    }

    private fun muteRealEvents(queue: Any, session: Session) {
        if (session.muted.containsKey(queue)) {
            return
        }
        val filter = RealEventsFilter(queueListenerField.get(queue) as SensorEventListener)
        queueListenerField.set(queue, filter)
        session.muted[queue] = filter
    }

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
