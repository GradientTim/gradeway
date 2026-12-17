/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.event

/**
 * Receives the events of a subscription made with [dev.gradienttim.gradeway.managers.EventManager.subscribe].
 */
fun interface EventListener<in TEvent : Event<*>> {
    /**
     * Called on the firing thread with each event that matches the subscribed type.
     */
    fun onEvent(event: TEvent)
}
