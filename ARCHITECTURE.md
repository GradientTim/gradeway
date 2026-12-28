# Architecture: Player, Role & Group model

Gradeway's permission model has three core entities: **Player**, **Role**, and **Group**. If you've used LuckPerms or a
similar plugin before, the naming here is a common source of confusion – in particular, **Gradeway's "group" is a
different concept as a LuckPerms "group"**. This document explains what each entity actually is, how they relate, and
how permissions and weight are resolved.

For the underlying table layout, see the [database documentation](https://docs.gradienttim.dev/gradeway/database).

## TL;DR for LuckPerms users

| LuckPerms concept                                                                                 | Gradeway equivalent                           |
|---------------------------------------------------------------------------------------------------|-----------------------------------------------|
| A "group" (e.g. `admin`, `default`) assigned to a user, with permissions, weight, and inheritance | **Role**                                      |
| Group inheritance (`parent` groups)                                                               | **Role** parents (`RoleParentEntity`)         |
| A user's "primary group"                                                                          | A player's **primary role** (`primaryRoleId`) |
| (no real equivalent)                                                                              | **Group** - see below                         |

In other words: what you assign to a player, give permissions to, weight, and chain via inheritance is called a **Role**
in Gradeway, not a Group. Gradeway's **Group** is a separate, coarser concept: a container that a set of roles can
belong to, used to share permissions/templates across those roles and to provide a fallback weight. Groups are never
assigned to players directly.

## The three entities

### Player

A `PlayerEntity` represents a single Minecraft player (keyed by UUID). A player can have:

- its own directly assigned permissions, permission templates, and attributes - unlike those of roles and groups, a
  permission of a player can be time-limited (`untilAt`)
- an explicit `weight` (`-1` means "not set", see [Weight resolution](#weight-resolution))
- any number of assigned **roles**, via `PlayerRoleEntity` - each assignment can be paused (`pausedAt`), time-limited
  (`untilAt`), and one of them can be flagged as the player's **primary role**
  (`primaryRoleId` on the player)

Source: `core-api/.../entity/player/PlayerEntity.kt`, `PlayerRoleEntity.kt`.

### Role

A `RoleEntity` is the thing you actually assign to players to grant them permissions – this is the concept LuckPerms
calls a "group". A role has:

- its own permissions, permission templates, and attributes
- a `weight`, used to decide priority when a player has multiple roles (e.g., for prefix/suffix selection or precedence)
- **parent roles** (`RoleParentEntity`) - a role inherits its parents' permissions and attributes recursively, the same
  way LuckPerms group inheritance works
- membership in any number of **groups** (`RoleGroupEntity`)

Source: `core-api/.../entity/role/RoleEntity.kt`, `RoleParentEntity.kt`, `RoleGroupEntity.kt`.

### Group

A `GroupEntity` is *not* assignable to a player. It's a container for roles: a role can belong to zero or more groups
via `RoleGroupEntity`. Groups exist to let a set of related roles share:

- permissions and permission templates that apply to every role in the group
- a `defaultWeight`, used as a fallback for a role's weight when the role itself has no explicit weight (see below)

Practically, groups are useful for organizing many roles that should share a baseline (e.g., all
"staff" roles sharing a moderation permission set) without duplicating permissions across each role or forcing them into
a single inheritance chain.

Source: `core-api/.../entity/group/GroupEntity.kt`, `RoleService.kt`.

## Relationships

Key points:

- A player can hold many roles at once; one may be flagged **primary**.
- A role can have multiple parent roles, and parents can themselves have parents – inheritance is resolved recursively.
- A role can belong to multiple groups, and a group can contain multiple roles. This is a plain many-to-many
  association, not a hierarchy – groups don't nest and don't inherit from each other.
- Groups sit "beside" roles, not above players. A player is never a member of a group directly.

## Weight resolution

Weight determines priority (e.g., which role should "win" for display purposes) and is resolved with a fallback chain at
each level:

- **Role effective weight** (`RoleService.getEffectiveWeight`): the role's own `weight` if set, otherwise the highest
  `defaultWeight` among the groups it belongs to, otherwise `0`.
- **Player effective weight** (`PlayerService.getEffectiveWeight`): the player's own `weight` if set, otherwise the
  highest effective weight among their active (non-expired, non-paused) roles, otherwise
  `0`.

### Weight limit

Weight also limits who can manage whom. When a player runs a command, their effective weight is compared with the
effective weight of what they want to change:

- They can only manage roles, groups and players with a **strictly lower** weight, and only set weights lower than their
  own.
- They can't manage themselves, or change anything that also affects them or something they can't manage, such as a
  parent role, group, template or permission.
- `*`, `gradeway.*` and `gradeway.bypass.weight` skip the check. Limited players can't grant these permissions, or manage
  roles, groups and players that have them, whatever their weight and even if they are currently denied by another entry.
- They can only clone roles they can manage and whose parents they can manage too, since the copy inherits from the same
  parents.
- Denying `gradeway.bypass.weight` puts a player back under the limit, even if they have `*`.
- Backup imports and migrations can change everything, so they need one of these permissions.

The limit is part of the commands, not the services: the console and API calls from other plugins aren't limited.

Source: `core-common/.../commands/extensions/WeightLimit.kt`.

## Effective permission resolution

A permission is **allowed** (`true`), **denied** (`false`) or **not set**. The closest entry that matches it wins:

1. The player
2. Their *active* roles (not paused and not expired), by effective weight, highest first
3. The parents of those roles, again by effective weight, then their parents, and so on

Permissions from templates and groups count for the player or role they belong to, so they are on the same level. Roles
with the same weight share a level too. If a level has both a matching allow and a matching deny, the deny wins, no matter
how specific the entries are. Templates can only allow permissions.

For a role, the role itself comes first, followed by its parents in the same order.

`getEffectivePermissionState` returns one of the three states and `hasEffectivePermission` is `true` for allowed
permissions only. `getEffectivePermissions` returns the allowed nodes, but a prefix like `essentials.` stays in there even
if `essentials.god` is denied, so it shouldn't be used for checks.

`PermissionInspectionService.diffRolePermissions` compares the allowed and denied nodes of two roles. It compares them as
they are stored, so it can't tell that a regex in one role covers a normal permission in the other.
`RoleService.diff` also compares effective weight and attributes, and the directly assigned parents, groups and templates.

Source: `core-common/.../internal/PermissionResolver.kt`, `RolePrecedence.kt`.

Results are cached per entity (`gradeway.caches.*EffectivePermissions`) and invalidated on any change to a player, role,
group, permission, or template - see `CommonCaches.invalidatePermissionsFor`. A player's entry is also dropped as soon as
their next temporary permission or role expires, so it stops working right away. The same goes for their cached weight and
attributes. The expired permission or role itself is deleted by a task that runs every minute.
