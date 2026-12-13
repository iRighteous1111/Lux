package dev.lux.features

import dev.lux.event.Event
import dev.lux.event.EventBus
import dev.lux.event.EventContext
import dev.lux.event.EventListener
import dev.lux.event.priority.EventPriority

open class Feature(
    val description: String? = null,
    name: String? = null,
    toggled: Boolean = true
) : Shortcuts {
    val name: String = name ?: this::class.simpleName.orEmpty()
    @JvmField
    var enabled: Boolean = toggled
    open val category: FeatureCategory = initCategory()
    val listeners = mutableSetOf<EventListener<*>>()

    fun initialize() {
        init()
        if (enabled) onEnable() else onDisable()
    }

    open fun init() = Unit

    open fun onEnable() = listeners.forEach(EventListener<*>::register)

    open fun onDisable() = listeners.forEach(EventListener<*>::unregister)

    open fun toggle() {
        enabled = !enabled
        if (enabled) onEnable() else onDisable()
    }

    protected inline fun <reified T : Event> register(
        priority: EventPriority = EventPriority.NORMAL,
        receiveCancelled: Boolean = false,
        noinline block: EventContext<T>.() -> Unit
    ): EventListener<T> {
        val listener = EventBus.listener(priority, receiveCancelled, block)
        listeners.add(listener)
        return listener
    }

    private fun initCategory(): FeatureCategory {
        val parts = this::class.java.`package`!!.name.split(".")
        val categoryName = parts[parts.indexOf("impl") + 1].uppercase()
        return runCatching { FeatureCategory.valueOf(categoryName) }
            .getOrElse { error("Category does not exist: $categoryName") }
    }
}
