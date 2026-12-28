/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.internal

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.audit.AuditRecorder
import dev.gradienttim.gradeway.database.models.group.GroupsTable
import dev.gradienttim.gradeway.database.models.permission.PermissionTemplatesTable
import dev.gradienttim.gradeway.database.models.permission.PermissionsTable
import dev.gradienttim.gradeway.database.models.role.*
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.entity.role.toApi
import dev.gradienttim.gradeway.event.eventSubjectOf
import dev.gradienttim.gradeway.event.fireCancellable
import dev.gradienttim.gradeway.events.attribute.AttributeAddEvent
import dev.gradienttim.gradeway.events.attribute.AttributeAddedEvent
import dev.gradienttim.gradeway.events.group.GroupRoleAddEvent
import dev.gradienttim.gradeway.events.group.GroupRoleAddedEvent
import dev.gradienttim.gradeway.events.permission.PermissionsAssignEvent
import dev.gradienttim.gradeway.events.permission.PermissionsAssignedEvent
import dev.gradienttim.gradeway.events.role.RoleParentAddEvent
import dev.gradienttim.gradeway.events.role.RoleParentAddedEvent
import dev.gradienttim.gradeway.events.template.TemplateLinkEvent
import dev.gradienttim.gradeway.events.template.TemplateLinkedEvent
import dev.gradienttim.gradeway.query.loaded
import dev.gradienttim.gradeway.registries.AttributeTypeRegistry
import dev.gradienttim.gradeway.services.RoleService.CloneRoleError
import dev.gradienttim.gradeway.utilities.result.ResultScope
import org.jetbrains.exposed.v1.core.dao.id.EntityID

/**
 * Copies everything that belongs to [source] to the newly created [target]. Has to run in the
 * transaction creating the role, so nothing is left behind if a listener cancels one of the steps.
 */
internal class RoleCopier(
  private val gradeway: CommonGradeway<*>,
  private val actor: Actor,
  private val audit: AuditRecorder,
  private val source: RoleEntity,
  private val target: RoleEntity,
) {
  private val subject = eventSubjectOf(target)
  private val targetId = EntityID(target.id, RolesTable)

  fun copy(scope: ResultScope<CloneRoleError>) {
    with(scope) {
      copyGroups()
      copyParents()
      copyPermissions()
      copyTemplates()
      copyAttributes()
    }
  }

  private fun ResultScope<CloneRoleError>.copyGroups() {
    source.groups.loaded().forEach { link ->
      val group = link.group
      fireCancellable(
        gradeway,
        GroupRoleAddEvent(actor, group, target),
        CloneRoleError.Cancelled,
      )
      val row = RoleGroupRow.new {
        roleId = targetId
        groupId = EntityID(group.id, GroupsTable)
      }
      audit.created(row.toApi(gradeway))
      audit.emit(GroupRoleAddedEvent(actor, group.id, target.id))
    }
  }

  private fun ResultScope<CloneRoleError>.copyParents() {
    source.parents.loaded().forEach { link ->
      val parent = link.parent
      fireCancellable(
        gradeway,
        RoleParentAddEvent(actor, target, parent),
        CloneRoleError.Cancelled,
      )
      val row = RoleParentRow.new {
        parentId = EntityID(parent.id, RolesTable)
        childId = targetId
      }
      audit.created(row.toApi(gradeway))
      audit.emit(RoleParentAddedEvent(actor, target.id, parent.id))
    }
  }

  private fun ResultScope<CloneRoleError>.copyPermissions() {
    val entries = source.permissions.loaded()
    if (entries.isEmpty()) return

    val permissions = entries.associate { it.permission.value to it.isEnabled }
    fireCancellable(
      gradeway,
      PermissionsAssignEvent(actor, subject, permissions),
      CloneRoleError.Cancelled,
    )
    entries.forEach { entry ->
      val row = RolePermissionRow.new {
        roleId = targetId
        permissionId = EntityID(entry.permission.id, PermissionsTable)
        isEnabled = entry.isEnabled
      }
      audit.created(row.toApi(gradeway))
    }
    audit.emit(PermissionsAssignedEvent(actor, subject, permissions))
  }

  private fun ResultScope<CloneRoleError>.copyTemplates() {
    source.permissionTemplates.loaded().forEach { link ->
      val template = link.permissionTemplate
      fireCancellable(
        gradeway,
        TemplateLinkEvent(actor, template, subject),
        CloneRoleError.Cancelled,
      )
      val row = RolePermissionTemplateRow.new {
        roleId = targetId
        permissionTemplateId = EntityID(template.id, PermissionTemplatesTable)
      }
      audit.created(row.toApi(gradeway))
      audit.emit(TemplateLinkedEvent(actor, template.id, subject))
    }
  }

  private fun ResultScope<CloneRoleError>.copyAttributes() {
    source.attributes.loaded().forEach { attribute ->
      // The type may belong to a plugin that isn't installed anymore, then there is no attribute to
      // pass to the event, but the stored value can still be copied.
      if (AttributeTypeRegistry.find(attribute.type) != null) {
        fireCancellable(
          gradeway,
          AttributeAddEvent(actor, subject, attribute.attribute),
          CloneRoleError.Cancelled,
        )
      }
      val row = RoleAttributeRow.new {
        roleId = targetId
        type = attribute.type
        key = attribute.key
        value = attribute.value
      }
      audit.created(row.toApi(gradeway))
      audit.emit(
        AttributeAddedEvent(actor, subject, attribute.key, attribute.type, attribute.value),
      )
    }
  }
}
