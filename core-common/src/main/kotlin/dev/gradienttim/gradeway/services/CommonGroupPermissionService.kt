/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import com.github.benmanes.caffeine.cache.LoadingCache
import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.database.models.group.GroupPermissionRow
import dev.gradienttim.gradeway.database.models.group.GroupsTable
import dev.gradienttim.gradeway.database.models.permission.PermissionsTable
import dev.gradienttim.gradeway.entity.group.GroupEntity
import dev.gradienttim.gradeway.entity.group.GroupPermissionEntity
import dev.gradienttim.gradeway.entity.group.toApi
import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.messaging.payloads.GroupPermissionChangedPayload
import dev.gradienttim.gradeway.messaging.payloads.GroupPermissionsClearedPayload
import dev.gradienttim.gradeway.messaging.payloads.MessagingPayload
import dev.gradienttim.gradeway.permission.EffectivePermissions
import dev.gradienttim.gradeway.query.Query
import dev.gradienttim.gradeway.query.groupPermissionQuery
import dev.gradienttim.gradeway.services.permission.GroupPermissionService
import java.time.Instant
import java.util.*
import org.jetbrains.exposed.v1.core.dao.id.EntityID

class CommonGroupPermissionService(
  gradeway: CommonGradeway<*>,
) :
  CommonEntityPermissionService<GroupEntity, GroupPermissionEntity>(gradeway),
  GroupPermissionService {
  override val effectivePermissions: LoadingCache<UUID, EffectivePermissions>
    get() = gradeway.caches.groupEffectivePermissions

  override fun query(): Query<GroupPermissionEntity> = gradeway.groupPermissionQuery()

  override fun findEntity(id: UUID): GroupEntity? = gradeway.groups.findById(id)

  override fun findEntity(idOrName: String): GroupEntity? = gradeway.groups.findByIdOrName(idOrName)

  override fun idOf(entity: GroupEntity): UUID = entity.id

  override fun createRow(
    entity: GroupEntity,
    permission: PermissionEntity,
    enabled: Boolean,
    untilAt: Instant?,
  ): GroupPermissionEntity =
    GroupPermissionRow.new {
        this.groupId = EntityID(entity.id, GroupsTable)
        this.permissionId = EntityID(permission.id, PermissionsTable)
        this.isEnabled = enabled
      }
      .toApi(gradeway)

  override fun changedPayload(entity: GroupEntity, permission: String): MessagingPayload =
    GroupPermissionChangedPayload(entity.id.toString(), permission)

  override fun clearedPayload(entity: GroupEntity): MessagingPayload =
    GroupPermissionsClearedPayload(entity.id.toString())
}
