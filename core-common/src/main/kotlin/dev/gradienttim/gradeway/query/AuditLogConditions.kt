/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query

import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.constants.TargetConstants
import dev.gradienttim.gradeway.database.models.log.AuditLogsTable
import java.util.*
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.core.or

internal object AuditLogConditions {
  /** Matches changes to the player itself and to its roles, permissions and attributes. */
  fun changesToPlayer(playerId: UUID): Op<Boolean> =
    changesTo(playerId, TargetConstants.PLAYER_ATTRIBUTE, "playerId")

  /** Matches changes to the role itself and to its groups, parents, permissions and attributes. */
  fun changesToRole(roleId: UUID): Op<Boolean> =
    changesTo(roleId, TargetConstants.ROLE_ATTRIBUTE, "roleId")

  fun changesByPlayer(playerId: UUID): Op<Boolean> {
    val actor = Actor.Player(playerId)
    return (AuditLogsTable.actorType eq actor.type) and
      (AuditLogsTable.actorIdentifier eq actor.identifier())
  }

  // The target of an attribute entry is the attribute, only its snapshot names the owner.
  private fun changesTo(id: UUID, attributeType: String, ownerField: String): Op<Boolean> {
    val owner = "%\"$ownerField\":\"$id\"%"
    return (AuditLogsTable.targetId eq id) or
      ((AuditLogsTable.targetType eq attributeType) and
        ((AuditLogsTable.before like owner) or (AuditLogsTable.after like owner)))
  }
}
