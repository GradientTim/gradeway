/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.audit

import dev.gradienttim.gradeway.constants.TargetConstants
import dev.gradienttim.gradeway.utilities.Typed
import java.util.*

data class Target @JvmOverloads constructor(
    override val type: String,
    val id: UUID,
    val secondaryId: UUID? = null,
) : Typed {
    companion object {
        @JvmStatic
        fun group(
            groupId: UUID,
        ) = Target(TargetConstants.GROUP, groupId)

        @JvmStatic
        fun groupPermission(
            groupId: UUID,
            permissionId: UUID,
        ) = Target(TargetConstants.GROUP_PERMISSION, groupId, permissionId)

        @JvmStatic
        fun groupPermissionTemplate(
            groupId: UUID,
            templateId: UUID,
        ) = Target(TargetConstants.GROUP_PERMISSION_TEMPLATE, groupId, templateId)

        @JvmStatic
        fun permission(
            permissionId: UUID,
        ) = Target(TargetConstants.PERMISSION, permissionId)

        @JvmStatic
        fun permissionTemplate(
            templateId: UUID,
        ) = Target(TargetConstants.PERMISSION_TEMPLATE, templateId)

        @JvmStatic
        fun permissionTemplatePermission(
            templateId: UUID,
            permissionId: UUID,
        ) = Target(TargetConstants.PERMISSION_TEMPLATE_PERMISSION, templateId, permissionId)

        @JvmStatic
        fun player(
            playerId: UUID,
        ) = Target(TargetConstants.PLAYER, playerId)

        @JvmStatic
        fun playerRole(
            playerId: UUID,
            roleId: UUID,
        ) = Target(TargetConstants.PLAYER_ROLE, playerId, roleId)

        @JvmStatic
        fun playerAttribute(
            attributeId: UUID,
        ) = Target(TargetConstants.PLAYER_ATTRIBUTE, attributeId)

        @JvmStatic
        fun playerPermission(
            playerId: UUID,
            permissionId: UUID,
        ) = Target(TargetConstants.PLAYER_PERMISSION, playerId, permissionId)

        @JvmStatic
        fun playerPermissionTemplate(
            playerId: UUID,
            templateId: UUID,
        ) = Target(TargetConstants.PLAYER_PERMISSION_TEMPLATE, playerId, templateId)

        @JvmStatic
        fun role(
            roleId: UUID,
        ) = Target(TargetConstants.ROLE, roleId)

        @JvmStatic
        fun roleGroup(
            roleId: UUID,
            groupId: UUID,
        ) = Target(TargetConstants.ROLE_GROUP, roleId, groupId)

        @JvmStatic
        fun roleParent(
            childId: UUID,
            parentId: UUID,
        ) = Target(TargetConstants.ROLE_PARENT, childId, parentId)

        @JvmStatic
        fun roleAttribute(
            attributeId: UUID,
        ) = Target(TargetConstants.ROLE_ATTRIBUTE, attributeId)

        @JvmStatic
        fun rolePermission(
            roleId: UUID,
            permissionId: UUID,
        ) = Target(TargetConstants.ROLE_PERMISSION, roleId, permissionId)

        @JvmStatic
        fun rolePermissionTemplate(
            roleId: UUID,
            templateId: UUID,
        ) = Target(TargetConstants.ROLE_PERMISSION_TEMPLATE, roleId, templateId)

        @JvmStatic
        fun track(
            trackId: UUID,
        ) = Target(TargetConstants.TRACK, trackId)

        @JvmStatic
        fun trackStage(
            stageId: UUID,
        ) = Target(TargetConstants.TRACK_STAGE, stageId)
    }
}
