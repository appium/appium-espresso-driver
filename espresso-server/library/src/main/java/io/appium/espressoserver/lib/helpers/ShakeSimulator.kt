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
import android.hardware.SensorAdditionalInfo
import android.hardware.SensorEvent
import android.hardware.SensorEventCallback
import android.hardware.SensorEventListener
import android.hardware.SensorEventListener2
import android.hardware.SensorManager
import android.os.Looper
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
import java.util.Collections
import java.util.IdentityHashMap
import java.util.WeakHashMap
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
    private const val PROBE_TIMEOUT_MS = 1000L

    // Event queue -> whether it is served by the main looper (guarded by the shake lock)
    private val queueOnMainThread = WeakHashMap<Any, Boolean>()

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
    private var injectingThread: Thread? = null

    // A SensorEventCallback subclass is needed to keep the additional info notifications flowing
    private class RealEventsFilter(val delegate: SensorEventListener, @Volatile var muting: Boolean) :
        SensorEventCallback() {
        @Volatile
        var deliveryThread: Thread? = null

        override fun onSensorChanged(event: SensorEvent) {
            val current = Thread.currentThread()
            if (deliveryThread == null) {
                deliveryThread = current
            }
            if (!muting || current === injectingThread || event.sensor?.type !in SUPPORTED_TYPES) {
                delegate.onSensorChanged(event)
            }
        }

        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = delegate.onAccuracyChanged(sensor, accuracy)

        override fun onFlushCompleted(sensor: Sensor) {
            (delegate as? SensorEventListener2)?.onFlushCompleted(sensor)
        }

        override fun onSensorAdditionalInfo(info: SensorAdditionalInfo) {
            (delegate as? SensorEventCallback)?.onSensorAdditionalInfo(info)
        }
    }

    /** A queue with the handles of its supported sensors and their values array sizes */
    private class Target(val queue: Any, val sensors: List<Pair<Int, Int>>)

    /** State of a single shake: muted event queues and the per-manager sensor lookups */
    private class Session {
        val muted = IdentityHashMap<Any, RealEventsFilter>()
        val sensorsByHandle = IdentityHashMap<SensorManager, Map<Int, Sensor>>()
        // Queues whose looper could not be determined
        val unclassified: MutableSet<Any> = Collections.newSetFromMap(IdentityHashMap())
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
        val samples = ShakeWaveform.generate(durationMs)
        try {
            classifyQueues(session)
        } catch (e: Throwable) {
            throw toAppiumError(e)
        }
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
            failure?.let { throw toAppiumError(it) }
            if (i == 0 && targetsFound == 0) {
                throw AppiumException(
                    if (session.unclassified.isEmpty()) {
                        "The app has no accelerometer listeners receiving events on the main thread. " +
                            "Make sure the shake detector is registered with the main looper before calling the command"
                    } else {
                        "The accelerometer listeners of the app received no sensor events within " +
                            "${PROBE_TIMEOUT_MS}ms, so their threads cannot be determined"
                    }
                )
            }
        }
    }

    // Only reflection/access failures get the hidden API hint, other errors are reported as is
    private fun toAppiumError(e: Throwable): AppiumException {
        val reflective = e is ReflectiveOperationException || e is SecurityException ||
            e.cause is ReflectiveOperationException
        return when {
            e is AppiumException && !reflective -> e
            reflective -> AppiumException(
                "Cannot emulate the shake. Make sure hidden API restrictions are disabled " +
                    "(see the 'ignoreHiddenApiPolicyError' capability): ${e.message}", e
            )
            else -> AppiumException("Cannot emulate the shake: ${e.message}", e)
        }
    }

    // Real events of queues served by a background looper would race with the injected ones on
    // the shared SensorEvent instances, so such queues are left alone
    private fun classifyQueues(session: Session) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val mainThread = Looper.getMainLooper().thread
        val probes = IdentityHashMap<Any, RealEventsFilter>()
        instrumentation.runOnMainSync {
            sensorManagers().flatMap { targets(it, session) }
                .filter { !queueOnMainThread.containsKey(it.queue) }
                .forEach { probes[it.queue] = installFilter(it.queue, session, muting = false) }
        }
        val deadlineNs = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(PROBE_TIMEOUT_MS)
        while (probes.values.any { it.deliveryThread == null } && System.nanoTime() < deadlineNs) {
            Thread.sleep(10)
        }
        instrumentation.runOnMainSync {
            probes.forEach { (queue, filter) ->
                val thread = filter.deliveryThread
                if (thread != null) {
                    queueOnMainThread[queue] = thread === mainThread
                } else {
                    session.unclassified.add(queue)
                }
                if (thread === mainThread) {
                    filter.muting = true
                } else {
                    queueListenerField.set(queue, filter.delegate)
                    session.muted.remove(queue)
                }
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

    private fun sensorsByHandle(manager: SensorManager, session: Session): Map<Int, Sensor> =
        session.sensorsByHandle.getOrPut(manager) {
            manager.getSensorList(Sensor.TYPE_ALL)
                .filter { it.type in SUPPORTED_TYPES }
                .associateBy { getHandleMethod.invoke(it) as Int }
        }

    private fun targets(manager: SensorManager, session: Session): List<Target> {
        val listeners = managerListenersField.get(manager) as Map<*, *>
        val queues = synchronized(listeners) { listeners.values.filterNotNull() }
        if (queues.isEmpty()) {
            return emptyList()
        }
        val sensorsByHandle = sensorsByHandle(manager, session)
        return queues.mapNotNull { queue ->
            @Suppress("UNCHECKED_CAST")
            val events = queueEventsField.get(queue) as SparseArray<SensorEvent>
            val sensors = synchronized(events) {
                (0 until events.size())
                    .filter { sensorsByHandle.containsKey(events.keyAt(it)) }
                    .map { events.keyAt(it) to events.valueAt(it).values.size }
            }
            if (sensors.isEmpty()) null else Target(queue, sensors)
        }
    }

    private fun dispatch(manager: SensorManager, sample: ShakeWaveform.Sample, timestampNs: Long, session: Session): Int {
        val sensorsByHandle = sensorsByHandle(manager, session)
        var found = 0
        for (target in targets(manager, session)) {
            val queue = target.queue
            if (queueOnMainThread[queue] != true) {
                continue
            }
            if (!session.muted.containsKey(queue)) {
                installFilter(queue, session, muting = true)
            }
            for ((handle, valuesSize) in target.sensors) {
                found++
                val values = toValues(sensorsByHandle.getValue(handle), sample, valuesSize)
                injectingThread = Thread.currentThread()
                try {
                    queueDispatchMethod.invoke(
                        queue, handle, values, SensorManager.SENSOR_STATUS_ACCURACY_HIGH, timestampNs
                    )
                } catch (e: InvocationTargetException) {
                    // An exception in the app listener must not break the whole shake
                    AndroidLogger.warn("The sensor listener has thrown an exception: ${e.targetException}")
                } finally {
                    injectingThread = null
                }
            }
        }
        return found
    }

    private fun installFilter(queue: Any, session: Session, muting: Boolean): RealEventsFilter {
        val filter = RealEventsFilter(queueListenerField.get(queue) as SensorEventListener, muting)
        queueListenerField.set(queue, filter)
        session.muted[queue] = filter
        return filter
    }

    private fun toValues(sensor: Sensor, sample: ShakeWaveform.Sample, size: Int): FloatArray {
        val z = if (sensor.type == Sensor.TYPE_LINEAR_ACCELERATION) sample.z - ShakeWaveform.GRAVITY else sample.z
        val clamped = ShakeWaveform.Sample(sample.x, sample.y, z).clampedTo(sensor.maximumRange)
        val values = FloatArray(size.coerceAtLeast(3))
        values[0] = clamped.x
        values[1] = clamped.y
        values[2] = clamped.z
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
