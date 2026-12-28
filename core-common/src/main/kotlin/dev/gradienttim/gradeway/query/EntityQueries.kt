/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.database.models.group.*
import dev.gradienttim.gradeway.database.models.log.AuditLogRow
import dev.gradienttim.gradeway.database.models.log.AuditLogsTable
import dev.gradienttim.gradeway.database.models.permission.*
import dev.gradienttim.gradeway.database.models.player.*
import dev.gradienttim.gradeway.database.models.role.*
import dev.gradienttim.gradeway.database.models.track.TrackRow
import dev.gradienttim.gradeway.database.models.track.TrackStageRow
import dev.gradienttim.gradeway.database.models.track.TrackStagesTable
import dev.gradienttim.gradeway.database.models.track.TracksTable
import dev.gradienttim.gradeway.entity.group.GroupEntity
import dev.gradienttim.gradeway.entity.group.GroupPermissionEntity
import dev.gradienttim.gradeway.entity.group.GroupPermissionTemplateEntity
import dev.gradienttim.gradeway.entity.group.toApi
import dev.gradienttim.gradeway.entity.log.AuditLogEntity
import dev.gradienttim.gradeway.entity.log.toApi
import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.entity.permission.PermissionTemplateEntity
import dev.gradienttim.gradeway.entity.permission.PermissionTemplatePermissionEntity
import dev.gradienttim.gradeway.entity.permission.toApi
import dev.gradienttim.gradeway.entity.player.*
import dev.gradienttim.gradeway.entity.role.*
import dev.gradienttim.gradeway.entity.track.TrackEntity
import dev.gradienttim.gradeway.entity.track.TrackStageEntity
import dev.gradienttim.gradeway.entity.track.toApi
import dev.gradienttim.gradeway.query.fields.*
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.SortOrder

internal fun CommonGradeway<*>.playerQuery(condition: Op<Boolean>? = null): Query<PlayerEntity> =
  ExposedQuery(
    gradeway = this,
    table = PlayersTable,
    columns = PLAYER_COLUMNS,
    condition = condition,
    toModel = { row -> PlayerRow.wrapRow(row).toApi(this) },
  )

internal fun CommonGradeway<*>.roleQuery(condition: Op<Boolean>? = null): Query<RoleEntity> =
  ExposedQuery(
    gradeway = this,
    table = RolesTable,
    columns = ROLE_COLUMNS,
    condition = condition,
    toModel = { row -> RoleRow.wrapRow(row).toApi(this) },
  )

internal fun CommonGradeway<*>.groupQuery(condition: Op<Boolean>? = null): Query<GroupEntity> =
  ExposedQuery(
    gradeway = this,
    table = GroupsTable,
    columns = GROUP_COLUMNS,
    condition = condition,
    toModel = { row -> GroupRow.wrapRow(row).toApi(this) },
  )

internal fun CommonGradeway<*>.trackQuery(condition: Op<Boolean>? = null): Query<TrackEntity> =
  ExposedQuery(
    gradeway = this,
    table = TracksTable,
    columns = TRACK_COLUMNS,
    condition = condition,
    defaultOrders = listOf(TracksTable.slug to SortOrder.ASC),
    toModel = { row -> TrackRow.wrapRow(row).toApi(this) },
  )

internal fun CommonGradeway<*>.trackStageQuery(
  condition: Op<Boolean>? = null,
): Query<TrackStageEntity> =
  ExposedQuery(
    gradeway = this,
    table = TrackStagesTable,
    columns = TRACK_STAGE_COLUMNS,
    condition = condition,
    defaultOrders = listOf(TrackStagesTable.position to SortOrder.ASC),
    toModel = { row -> TrackStageRow.wrapRow(row).toApi(this) },
  )

internal fun CommonGradeway<*>.auditLogQuery(
  condition: Op<Boolean>? = null,
): Query<AuditLogEntity> =
  ExposedQuery(
    gradeway = this,
    table = AuditLogsTable,
    columns = AUDIT_LOG_COLUMNS,
    condition = condition,
    defaultOrders = listOf(AuditLogsTable.timestamp to SortOrder.DESC),
    toModel = { row -> AuditLogRow.wrapRow(row).toApi(this) },
  )

internal fun CommonGradeway<*>.permissionQuery(
  condition: Op<Boolean>? = null,
): Query<PermissionEntity> =
  ExposedQuery(
    gradeway = this,
    table = PermissionsTable,
    columns = PERMISSION_COLUMNS,
    condition = condition,
    toModel = { row -> PermissionRow.wrapRow(row).toApi(this) },
  )

internal fun CommonGradeway<*>.permissionTemplateQuery(
  condition: Op<Boolean>? = null,
): Query<PermissionTemplateEntity> =
  ExposedQuery(
    gradeway = this,
    table = PermissionTemplatesTable,
    columns = PERMISSION_TEMPLATE_COLUMNS,
    condition = condition,
    toModel = { row -> PermissionTemplateRow.wrapRow(row).toApi(this) },
  )

internal fun CommonGradeway<*>.permissionTemplatePermissionQuery(
  condition: Op<Boolean>? = null,
): Query<PermissionTemplatePermissionEntity> =
  ExposedQuery(
    gradeway = this,
    table = PermissionTemplatePermissionsTable,
    columns = PERMISSION_TEMPLATE_PERMISSION_COLUMNS,
    condition = condition,
    toModel = { row -> PermissionTemplatePermissionRow.wrapRow(row).toApi(this) },
  )

internal fun CommonGradeway<*>.playerRoleQuery(
  condition: Op<Boolean>? = null,
): Query<PlayerRoleEntity> =
  ExposedQuery(
    gradeway = this,
    table = PlayerRolesTable,
    columns = PLAYER_ROLE_COLUMNS,
    condition = condition,
    toModel = { row -> PlayerRoleRow.wrapRow(row).toApi(this) },
  )

internal fun CommonGradeway<*>.playerAttributeQuery(
  condition: Op<Boolean>? = null,
): Query<PlayerAttributeEntity> =
  ExposedQuery(
    gradeway = this,
    table = PlayerAttributesTable,
    columns = PLAYER_ATTRIBUTE_COLUMNS,
    condition = condition,
    toModel = { row -> PlayerAttributeRow.wrapRow(row).toApi(this) },
  )

internal fun CommonGradeway<*>.playerPermissionQuery(
  condition: Op<Boolean>? = null,
): Query<PlayerPermissionEntity> =
  ExposedQuery(
    gradeway = this,
    table = PlayerPermissionsTable,
    columns = PLAYER_PERMISSION_COLUMNS,
    condition = condition,
    toModel = { row -> PlayerPermissionRow.wrapRow(row).toApi(this) },
  )

internal fun CommonGradeway<*>.playerPermissionTemplateQuery(
  condition: Op<Boolean>? = null,
): Query<PlayerPermissionTemplateEntity> =
  ExposedQuery(
    gradeway = this,
    table = PlayerPermissionTemplatesTable,
    columns = PLAYER_PERMISSION_TEMPLATE_COLUMNS,
    condition = condition,
    toModel = { row -> PlayerPermissionTemplateRow.wrapRow(row).toApi(this) },
  )

internal fun CommonGradeway<*>.roleAttributeQuery(
  condition: Op<Boolean>? = null,
): Query<RoleAttributeEntity> =
  ExposedQuery(
    gradeway = this,
    table = RoleAttributesTable,
    columns = ROLE_ATTRIBUTE_COLUMNS,
    condition = condition,
    toModel = { row -> RoleAttributeRow.wrapRow(row).toApi(this) },
  )

internal fun CommonGradeway<*>.roleGroupQuery(
  condition: Op<Boolean>? = null,
): Query<RoleGroupEntity> =
  ExposedQuery(
    gradeway = this,
    table = RoleGroupsTable,
    columns = ROLE_GROUP_COLUMNS,
    condition = condition,
    toModel = { row -> RoleGroupRow.wrapRow(row).toApi(this) },
  )

internal fun CommonGradeway<*>.roleParentQuery(
  condition: Op<Boolean>? = null,
): Query<RoleParentEntity> =
  ExposedQuery(
    gradeway = this,
    table = RoleParentsTable,
    columns = ROLE_PARENT_COLUMNS,
    condition = condition,
    toModel = { row -> RoleParentRow.wrapRow(row).toApi(this) },
  )

internal fun CommonGradeway<*>.rolePermissionQuery(
  condition: Op<Boolean>? = null,
): Query<RolePermissionEntity> =
  ExposedQuery(
    gradeway = this,
    table = RolePermissionsTable,
    columns = ROLE_PERMISSION_COLUMNS,
    condition = condition,
    toModel = { row -> RolePermissionRow.wrapRow(row).toApi(this) },
  )

internal fun CommonGradeway<*>.rolePermissionTemplateQuery(
  condition: Op<Boolean>? = null,
): Query<RolePermissionTemplateEntity> =
  ExposedQuery(
    gradeway = this,
    table = RolePermissionTemplatesTable,
    columns = ROLE_PERMISSION_TEMPLATE_COLUMNS,
    condition = condition,
    toModel = { row -> RolePermissionTemplateRow.wrapRow(row).toApi(this) },
  )

internal fun CommonGradeway<*>.groupPermissionQuery(
  condition: Op<Boolean>? = null,
): Query<GroupPermissionEntity> =
  ExposedQuery(
    gradeway = this,
    table = GroupPermissionsTable,
    columns = GROUP_PERMISSION_COLUMNS,
    condition = condition,
    toModel = { row -> GroupPermissionRow.wrapRow(row).toApi(this) },
  )

internal fun CommonGradeway<*>.groupPermissionTemplateQuery(
  condition: Op<Boolean>? = null,
): Query<GroupPermissionTemplateEntity> =
  ExposedQuery(
    gradeway = this,
    table = GroupPermissionTemplatesTable,
    columns = GROUP_PERMISSION_TEMPLATE_COLUMNS,
    condition = condition,
    toModel = { row -> GroupPermissionTemplateRow.wrapRow(row).toApi(this) },
  )

private val PLAYER_COLUMNS: Map<String, Column<*>> =
  mapOf(
    PlayerFields.id.name to PlayersTable.id,
    PlayerFields.name.name to PlayersTable.name,
    PlayerFields.weight.name to PlayersTable.weight,
    PlayerFields.primaryRoleId.name to PlayersTable.primaryRoleId,
    PlayerFields.createdAt.name to PlayersTable.createdAt,
    PlayerFields.updatedAt.name to PlayersTable.updatedAt,
  )

private val ROLE_COLUMNS: Map<String, Column<*>> =
  mapOf(
    RoleFields.id.name to RolesTable.id,
    RoleFields.name.name to RolesTable.name,
    RoleFields.weight.name to RolesTable.weight,
    RoleFields.isDefault.name to RolesTable.isDefault,
    RoleFields.createdAt.name to RolesTable.createdAt,
    RoleFields.updatedAt.name to RolesTable.updatedAt,
  )

private val GROUP_COLUMNS: Map<String, Column<*>> =
  mapOf(
    GroupFields.id.name to GroupsTable.id,
    GroupFields.name.name to GroupsTable.name,
    GroupFields.defaultWeight.name to GroupsTable.defaultWeight,
    GroupFields.createdAt.name to GroupsTable.createdAt,
    GroupFields.updatedAt.name to GroupsTable.updatedAt,
  )

private val TRACK_COLUMNS: Map<String, Column<*>> =
  mapOf(
    TrackFields.id.name to TracksTable.id,
    TrackFields.slug.name to TracksTable.slug,
    TrackFields.createdAt.name to TracksTable.createdAt,
    TrackFields.updatedAt.name to TracksTable.updatedAt,
  )

private val TRACK_STAGE_COLUMNS: Map<String, Column<*>> =
  mapOf(
    TrackStageFields.id.name to TrackStagesTable.id,
    TrackStageFields.trackId.name to TrackStagesTable.trackId,
    TrackStageFields.roleId.name to TrackStagesTable.roleId,
    TrackStageFields.position.name to TrackStagesTable.position,
  )

private val AUDIT_LOG_COLUMNS: Map<String, Column<*>> =
  mapOf(
    AuditLogFields.id.name to AuditLogsTable.id,
    AuditLogFields.actorType.name to AuditLogsTable.actorType,
    AuditLogFields.actorIdentifier.name to AuditLogsTable.actorIdentifier,
    AuditLogFields.targetType.name to AuditLogsTable.targetType,
    AuditLogFields.targetId.name to AuditLogsTable.targetId,
    AuditLogFields.targetSecondaryId.name to AuditLogsTable.targetSecondaryId,
    AuditLogFields.timestamp.name to AuditLogsTable.timestamp,
    AuditLogFields.action.name to AuditLogsTable.action,
  )

private val PERMISSION_COLUMNS: Map<String, Column<*>> =
  mapOf(
    PermissionFields.id.name to PermissionsTable.id,
    PermissionFields.value.name to PermissionsTable.value,
    PermissionFields.type.name to PermissionsTable.type,
  )

private val PERMISSION_TEMPLATE_COLUMNS: Map<String, Column<*>> =
  mapOf(
    PermissionTemplateFields.id.name to PermissionTemplatesTable.id,
    PermissionTemplateFields.name.name to PermissionTemplatesTable.name,
    PermissionTemplateFields.assignedTo.name to PermissionTemplatesTable.assignedTo,
    PermissionTemplateFields.createdAt.name to PermissionTemplatesTable.createdAt,
    PermissionTemplateFields.updatedAt.name to PermissionTemplatesTable.updatedAt,
  )

private val PERMISSION_TEMPLATE_PERMISSION_COLUMNS: Map<String, Column<*>> =
  mapOf(
    PermissionTemplatePermissionFields.templateId.name to
      PermissionTemplatePermissionsTable.templateId,
    PermissionTemplatePermissionFields.permissionId.name to
      PermissionTemplatePermissionsTable.permissionId,
  )

private val PLAYER_ROLE_COLUMNS: Map<String, Column<*>> =
  mapOf(
    PlayerRoleFields.playerId.name to PlayerRolesTable.playerId,
    PlayerRoleFields.roleId.name to PlayerRolesTable.roleId,
    PlayerRoleFields.untilAt.name to PlayerRolesTable.untilAt,
    PlayerRoleFields.pausedAt.name to PlayerRolesTable.pausedAt,
    PlayerRoleFields.createdAt.name to PlayerRolesTable.createdAt,
    PlayerRoleFields.updatedAt.name to PlayerRolesTable.updatedAt,
  )

private val PLAYER_ATTRIBUTE_COLUMNS: Map<String, Column<*>> =
  mapOf(
    PlayerAttributeFields.id.name to PlayerAttributesTable.id,
    PlayerAttributeFields.playerId.name to PlayerAttributesTable.playerId,
    PlayerAttributeFields.key.name to PlayerAttributesTable.key,
    PlayerAttributeFields.createdAt.name to PlayerAttributesTable.createdAt,
    PlayerAttributeFields.updatedAt.name to PlayerAttributesTable.updatedAt,
  )

private val PLAYER_PERMISSION_COLUMNS: Map<String, Column<*>> =
  mapOf(
    PlayerPermissionFields.playerId.name to PlayerPermissionsTable.playerId,
    PlayerPermissionFields.permissionId.name to PlayerPermissionsTable.permissionId,
    PlayerPermissionFields.isEnabled.name to PlayerPermissionsTable.isEnabled,
    PlayerPermissionFields.untilAt.name to PlayerPermissionsTable.untilAt,
  )

private val PLAYER_PERMISSION_TEMPLATE_COLUMNS: Map<String, Column<*>> =
  mapOf(
    PlayerPermissionTemplateFields.playerId.name to PlayerPermissionTemplatesTable.playerId,
    PlayerPermissionTemplateFields.permissionTemplateId.name to
      PlayerPermissionTemplatesTable.permissionTemplateId,
  )

private val ROLE_ATTRIBUTE_COLUMNS: Map<String, Column<*>> =
  mapOf(
    RoleAttributeFields.id.name to RoleAttributesTable.id,
    RoleAttributeFields.roleId.name to RoleAttributesTable.roleId,
    RoleAttributeFields.key.name to RoleAttributesTable.key,
    RoleAttributeFields.createdAt.name to RoleAttributesTable.createdAt,
    RoleAttributeFields.updatedAt.name to RoleAttributesTable.updatedAt,
  )

private val ROLE_GROUP_COLUMNS: Map<String, Column<*>> =
  mapOf(
    RoleGroupFields.roleId.name to RoleGroupsTable.roleId,
    RoleGroupFields.groupId.name to RoleGroupsTable.groupId,
  )

private val ROLE_PARENT_COLUMNS: Map<String, Column<*>> =
  mapOf(
    RoleParentFields.parentId.name to RoleParentsTable.parentId,
    RoleParentFields.childId.name to RoleParentsTable.childId,
  )

private val ROLE_PERMISSION_COLUMNS: Map<String, Column<*>> =
  mapOf(
    RolePermissionFields.roleId.name to RolePermissionsTable.roleId,
    RolePermissionFields.permissionId.name to RolePermissionsTable.permissionId,
    RolePermissionFields.isEnabled.name to RolePermissionsTable.isEnabled,
  )

private val ROLE_PERMISSION_TEMPLATE_COLUMNS: Map<String, Column<*>> =
  mapOf(
    RolePermissionTemplateFields.roleId.name to RolePermissionTemplatesTable.roleId,
    RolePermissionTemplateFields.permissionTemplateId.name to
      RolePermissionTemplatesTable.permissionTemplateId,
  )

private val GROUP_PERMISSION_COLUMNS: Map<String, Column<*>> =
  mapOf(
    GroupPermissionFields.groupId.name to GroupPermissionsTable.groupId,
    GroupPermissionFields.permissionId.name to GroupPermissionsTable.permissionId,
    GroupPermissionFields.isEnabled.name to GroupPermissionsTable.isEnabled,
  )

private val GROUP_PERMISSION_TEMPLATE_COLUMNS: Map<String, Column<*>> =
  mapOf(
    GroupPermissionTemplateFields.groupId.name to GroupPermissionTemplatesTable.groupId,
    GroupPermissionTemplateFields.permissionTemplateId.name to
      GroupPermissionTemplatesTable.permissionTemplateId,
  )
