/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.containers.PostgresDatabase
import dev.gradienttim.gradeway.containers.RequiresDocker

@RequiresDocker
class PostgresAttributeServiceTest :
  CommonAttributeServiceContract(PostgresDatabase::createDatabaseDriver)

@RequiresDocker
class PostgresEffectiveAttributeTest :
  CommonEffectiveAttributeContract(PostgresDatabase::createDatabaseDriver)

@RequiresDocker
class PostgresGroupServiceTest : CommonGroupServiceContract(PostgresDatabase::createDatabaseDriver)

@RequiresDocker
class PostgresLogServiceTest : CommonLogServiceContract(PostgresDatabase::createDatabaseDriver)

@RequiresDocker
class PostgresPermissionInspectorTest :
  CommonPermissionInspectorContract(PostgresDatabase::createDatabaseDriver)

@RequiresDocker
class PostgresDeniedPermissionTest :
  CommonDeniedPermissionContract(PostgresDatabase::createDatabaseDriver)

@RequiresDocker
class PostgresPermissionServiceCacheTest :
  CommonPermissionServiceCacheContract(PostgresDatabase::createDatabaseDriver)

@RequiresDocker
class PostgresPermissionServiceTest :
  CommonPermissionServiceContract(PostgresDatabase::createDatabaseDriver)

@RequiresDocker
class PostgresPlayerServiceTest :
  CommonPlayerServiceContract(PostgresDatabase::createDatabaseDriver)

@RequiresDocker
class PostgresRoleServiceTest : CommonRoleServiceContract(PostgresDatabase::createDatabaseDriver)

@RequiresDocker
class PostgresTrackServiceTest : CommonTrackServiceContract(PostgresDatabase::createDatabaseDriver)

@RequiresDocker
class PostgresIdOrNameLookupTest : IdOrNameLookupContract(PostgresDatabase::createDatabaseDriver)

@RequiresDocker
class PostgresExposedQueryTest : ExposedQueryContract(PostgresDatabase::createDatabaseDriver)

@RequiresDocker
class PostgresEntityTest : CommonEntityContract(PostgresDatabase::createDatabaseDriver)

@RequiresDocker
class PostgresWeightLimitTest : WeightLimitContract(PostgresDatabase::createDatabaseDriver)

@RequiresDocker
class PostgresLogCommandTest : LogCommandContract(PostgresDatabase::createDatabaseDriver)

@RequiresDocker
class PostgresRoleCloneTest : RoleCloneContract(PostgresDatabase::createDatabaseDriver)

@RequiresDocker
class PostgresRoleDiffTest : RoleDiffContract(PostgresDatabase::createDatabaseDriver)

@RequiresDocker
class PostgresTemporaryPermissionTest :
  TemporaryPermissionContract(PostgresDatabase::createDatabaseDriver)
