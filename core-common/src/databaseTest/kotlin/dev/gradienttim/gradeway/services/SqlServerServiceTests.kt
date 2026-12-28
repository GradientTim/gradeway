/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.containers.RequiresDocker
import dev.gradienttim.gradeway.containers.SqlServerDatabase

@RequiresDocker
class SqlServerAttributeServiceTest :
  CommonAttributeServiceContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerEffectiveAttributeTest :
  CommonEffectiveAttributeContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerGroupServiceTest :
  CommonGroupServiceContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerLogServiceTest : CommonLogServiceContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerPermissionInspectorTest :
  CommonPermissionInspectorContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerDeniedPermissionTest :
  CommonDeniedPermissionContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerPermissionServiceCacheTest :
  CommonPermissionServiceCacheContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerPermissionServiceTest :
  CommonPermissionServiceContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerPlayerServiceTest :
  CommonPlayerServiceContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerRoleServiceTest : CommonRoleServiceContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerTrackServiceTest :
  CommonTrackServiceContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerIdOrNameLookupTest : IdOrNameLookupContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerExposedQueryTest : ExposedQueryContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerEntityTest : CommonEntityContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerWeightLimitTest : WeightLimitContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerLogCommandTest : LogCommandContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerRoleCloneTest : RoleCloneContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerRoleDiffTest : RoleDiffContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerTemporaryPermissionTest :
  TemporaryPermissionContract(SqlServerDatabase::createDatabaseDriver)
