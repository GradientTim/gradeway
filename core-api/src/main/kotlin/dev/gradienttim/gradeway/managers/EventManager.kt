/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.managers

import dev.gradienttim.gradeway.event.Event
import dev.gradienttim.gradeway.event.EventListener
import dev.gradienttim.gradeway.event.EventPriority
import dev.gradienttim.gradeway.event.EventSubscription

/**
 * Gradeway's platform independent event bus.
 *
 * Each [EventListener] is subscribed to an event type. A listener receives every fired event
 * that is an instance of its type, so subscribing to [dev.gradienttim.gradeway.event.PostEvent] or
 * [Event] receives all post events or all events. Listeners run on the thread that fires the event,
 * ordered by [EventPriority], and an exception thrown by one listener does not affect the others.
 */
interface EventManager {
    /**
     * Subscribes [listener] to every event that is an instance of [type].
     *
     * @param owner The plugin or object the subscription belongs to, used by [unsubscribeAll].
     * @param type The event type to listen to.
     * @param priority When the listener runs relative to the other listeners.
     * @param listener Called with each matching event.
     * @return A handle to cancel the subscription.
     */
    fun <TEvent : Event<*>> subscribe(
        owner: Any,
        type: Class<TEvent>,
        priority: EventPriority,
        listener: EventListener<TEvent>,
    ): EventSubscription

    /**
     * Subscribes [listener] to every event that is an instance of [type] with [EventPriority.NORMAL].
     *
     * @see subscribe
     */
    fun <TEvent : Event<*>> subscribe(
        owner: Any,
        type: Class<TEvent>,
        listener: EventListener<TEvent>,
    ): EventSubscription = subscribe(owner, type, EventPriority.NORMAL, listener)

    /**
     * Cancels every subscription of [owner], e.g. when that plugin is disabled.
     */
    fun unsubscribeAll(owner: Any)

    /**
     * Fires [event] to every matching listener.
     *
     * Gradeway fires its own events; other plugins normally only subscribe.
     */
    fun <TEvent : Event<*>> fire(event: TEvent)
}

/**
 * Subscribes [listener] to every event that is an instance of [TEvent].
 *
 * @see EventManager.subscribe
 */
inline fun <reified TEvent : Event<*>> EventManager.subscribe(
    owner: Any,
    priority: EventPriority = EventPriority.NORMAL,
    listener: EventListener<TEvent>,
): EventSubscription = subscribe(owner, TEvent::class.java, priority, listener)
