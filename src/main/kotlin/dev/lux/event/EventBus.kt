package dev.lux.event

import dev.lux.Lux
import dev.lux.event.priority.EventPriority
import dev.lux.event.priority.PriorityComparator
import java.util.concurrent.ConcurrentHashMap

object EventBus {
    val listeners = ConcurrentHashMap<Class<out Event>, Array<EventListener<*>>>()

    fun _registerListener(listener: EventListener<*>) {
        listeners.compute(listener.eventClass) { _, old ->
            (old?.toList().orEmpty() + listener).sortedWith(PriorityComparator).toTypedArray()
        }
    }

    fun _unregisterListener(listener: EventListener<*>) {
        listeners.compute(listener.eventClass) { _, old ->
            old?.filter { it !== listener }?.takeIf(Collection<*>::isNotEmpty)?.toTypedArray()
        }
    }

    @JvmStatic
    fun <T : Event> post(event: T): Boolean {
        val eventListeners = listeners[event.javaClass] ?: return event.isCanceled
        var context: EventContext<T>? = null

        @Suppress("UNCHECKED_CAST")
        for (i in eventListeners.indices) try {
            val typedListener = eventListeners[i] as EventListener<T>
            if (event.isCanceled && !typedListener.receiveCancelled) continue
            val currentContext = context ?: EventContext(event, typedListener).also { context = it }
            currentContext.listener = typedListener
            typedListener.callback.invoke(currentContext)
        } catch (exception: Exception) {
            Lux.logger.error("EventBus error while dispatching ${event.javaClass.simpleName}", exception)
        }

        return event.isCanceled
    }

    inline fun <reified T : Event> listener(
        priority: EventPriority = EventPriority.NORMAL,
        receiveCancelled: Boolean = false,
        noinline callback: EventContext<T>.() -> Unit
    ) = EventListener(T::class.java, priority, receiveCancelled, callback)

    inline fun <reified T : Event> register(
        priority: EventPriority = EventPriority.NORMAL,
        receiveCancelled: Boolean = false,
        noinline callback: EventContext<T>.() -> Unit
    ) = listener<T>(priority, receiveCancelled, callback).register()
}
