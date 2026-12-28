/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import com.github.benmanes.caffeine.cache.LoadingCache
import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.database.models.permission.PermissionsTable
import dev.gradienttim.gradeway.database.models.role.RolePermissionRow
import dev.gradienttim.gradeway.database.models.role.RolesTable
import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.entity.role.RolePermissionEntity
import dev.gradienttim.gradeway.entity.role.toApi
import dev.gradienttim.gradeway.messaging.payloads.MessagingPayload
import dev.gradienttim.gradeway.messaging.payloads.RolePermissionChangedPayload
import dev.gradienttim.gradeway.messaging.payloads.RolePermissionsClearedPayload
import dev.gradienttim.gradeway.permission.EffectivePermissions
import dev.gradienttim.gradeway.query.Query
import dev.gradienttim.gradeway.query.rolePermissionQuery
import dev.gradienttim.gradeway.services.permission.RolePermissionService
import java.time.Instant
import java.util.*
import org.jetbrains.exposed.v1.core.dao.id.EntityID

class CommonRolePermissionService(
  gradeway: CommonGradeway<*>,
) :
  CommonEntityPermissionService<RoleEntity, RolePermissionEntity>(gradeway), RolePermissionService {
  override val effectivePermissions: LoadingCache<UUID, EffectivePermissions>
    get() = gradeway.caches.roleEffectivePermissions

  override fun query(): Query<RolePermissionEntity> = gradeway.rolePermissionQuery()

  override fun findEntity(id: UUID): RoleEntity? = gradeway.roles.findById(id)

  override fun findEntity(idOrName: String): RoleEntity? = gradeway.roles.findByIdOrName(idOrName)

  override fun idOf(entity: RoleEntity): UUID = entity.id

  override fun createRow(
    entity: RoleEntity,
    permission: PermissionEntity,
    enabled: Boolean,
    untilAt: Instant?,
  ): RolePermissionEntity =
    RolePermissionRow.new {
        this.roleId = EntityID(entity.id, RolesTable)
        this.permissionId = EntityID(permission.id, PermissionsTable)
        this.isEnabled = enabled
      }
      .toApi(gradeway)

  override fun changedPayload(entity: RoleEntity, permission: String): MessagingPayload =
    RolePermissionChangedPayload(entity.id.toString(), permission)

  override fun clearedPayload(entity: RoleEntity): MessagingPayload =
    RolePermissionsClearedPayload(entity.id.toString())
}
