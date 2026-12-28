/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.containers.MySqlDatabase
import dev.gradienttim.gradeway.containers.RequiresDocker

@RequiresDocker
class MySqlAttributeServiceTest :
  CommonAttributeServiceContract(MySqlDatabase::createDatabaseDriver)

@RequiresDocker
class MySqlEffectiveAttributeTest :
  CommonEffectiveAttributeContract(MySqlDatabase::createDatabaseDriver)

@RequiresDocker
class MySqlGroupServiceTest : CommonGroupServiceContract(MySqlDatabase::createDatabaseDriver)

@RequiresDocker
class MySqlLogServiceTest : CommonLogServiceContract(MySqlDatabase::createDatabaseDriver)

@RequiresDocker
class MySqlPermissionInspectorTest :
  CommonPermissionInspectorContract(MySqlDatabase::createDatabaseDriver)

@RequiresDocker
class MySqlDeniedPermissionTest :
  CommonDeniedPermissionContract(MySqlDatabase::createDatabaseDriver)

@RequiresDocker
class MySqlPermissionServiceCacheTest :
  CommonPermissionServiceCacheContract(MySqlDatabase::createDatabaseDriver)

@RequiresDocker
class MySqlPermissionServiceTest :
  CommonPermissionServiceContract(MySqlDatabase::createDatabaseDriver)

@RequiresDocker
class MySqlPlayerServiceTest : CommonPlayerServiceContract(MySqlDatabase::createDatabaseDriver)

@RequiresDocker
class MySqlRoleServiceTest : CommonRoleServiceContract(MySqlDatabase::createDatabaseDriver)

@RequiresDocker
class MySqlTrackServiceTest : CommonTrackServiceContract(MySqlDatabase::createDatabaseDriver)

@RequiresDocker
class MySqlIdOrNameLookupTest : IdOrNameLookupContract(MySqlDatabase::createDatabaseDriver)

@RequiresDocker
class MySqlExposedQueryTest : ExposedQueryContract(MySqlDatabase::createDatabaseDriver)

@RequiresDocker class MySqlEntityTest : CommonEntityContract(MySqlDatabase::createDatabaseDriver)

@RequiresDocker
class MySqlWeightLimitTest : WeightLimitContract(MySqlDatabase::createDatabaseDriver)

@RequiresDocker class MySqlLogCommandTest : LogCommandContract(MySqlDatabase::createDatabaseDriver)

@RequiresDocker class MySqlRoleCloneTest : RoleCloneContract(MySqlDatabase::createDatabaseDriver)

@RequiresDocker class MySqlRoleDiffTest : RoleDiffContract(MySqlDatabase::createDatabaseDriver)

@RequiresDocker
class MySqlTemporaryPermissionTest :
  TemporaryPermissionContract(MySqlDatabase::createDatabaseDriver)
