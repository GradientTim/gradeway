/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.velocity.listeners

import com.velocitypowered.api.event.PostOrder
import com.velocitypowered.api.event.Subscribe
import com.velocitypowered.api.event.connection.DisconnectEvent
import com.velocitypowered.api.event.connection.LoginEvent
import dev.gradienttim.gradeway.GradewayLifecycle
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.utilities.result.isSuccess
import dev.gradienttim.gradeway.utilities.result.onFailure

class ConnectionListener(val gradeway: GradewayLifecycle<*>) {
    @Subscribe(order = PostOrder.EARLY, priority = Short.MAX_VALUE)
    fun onLogin(event: LoginEvent) {
        val player = event.player
        val firstJoin = gradeway.players.create(Actor.System, player.uniqueId, player.username).isSuccess

        gradeway.players.removeExpiredRoles(Actor.System, player.uniqueId)
            .onFailure { error ->
                gradeway.logger.error("Failed to remove expired roles for ${player.username}: $error")
            }
        gradeway.players.applyDefaultRole(Actor.System, player.uniqueId, firstJoin)
            .onFailure { error ->
                gradeway.logger.error("Failed to apply the default role for ${player.username}: $error")
            }
    }

    @Subscribe(order = PostOrder.LATE, priority = Short.MIN_VALUE)
    fun onDisconnect(event: DisconnectEvent) {
        gradeway.caches.invalidatePlayer(event.player.uniqueId)
    }
}
