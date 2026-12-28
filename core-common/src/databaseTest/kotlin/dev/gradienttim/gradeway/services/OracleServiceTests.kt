/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.containers.OracleDatabase
import dev.gradienttim.gradeway.containers.RequiresDocker

@RequiresDocker
class OracleAttributeServiceTest :
  CommonAttributeServiceContract(OracleDatabase::createDatabaseDriver)

@RequiresDocker
class OracleEffectiveAttributeTest :
  CommonEffectiveAttributeContract(OracleDatabase::createDatabaseDriver)

@RequiresDocker
class OracleGroupServiceTest : CommonGroupServiceContract(OracleDatabase::createDatabaseDriver)

@RequiresDocker
class OracleLogServiceTest : CommonLogServiceContract(OracleDatabase::createDatabaseDriver)

@RequiresDocker
class OraclePermissionInspectorTest :
  CommonPermissionInspectorContract(OracleDatabase::createDatabaseDriver)

@RequiresDocker
class OracleDeniedPermissionTest :
  CommonDeniedPermissionContract(OracleDatabase::createDatabaseDriver)

@RequiresDocker
class OraclePermissionServiceCacheTest :
  CommonPermissionServiceCacheContract(OracleDatabase::createDatabaseDriver)

@RequiresDocker
class OraclePermissionServiceTest :
  CommonPermissionServiceContract(OracleDatabase::createDatabaseDriver)

@RequiresDocker
class OraclePlayerServiceTest : CommonPlayerServiceContract(OracleDatabase::createDatabaseDriver)

@RequiresDocker
class OracleRoleServiceTest : CommonRoleServiceContract(OracleDatabase::createDatabaseDriver)

@RequiresDocker
class OracleTrackServiceTest : CommonTrackServiceContract(OracleDatabase::createDatabaseDriver)

@RequiresDocker
class OracleIdOrNameLookupTest : IdOrNameLookupContract(OracleDatabase::createDatabaseDriver)

@RequiresDocker
class OracleExposedQueryTest : ExposedQueryContract(OracleDatabase::createDatabaseDriver)

@RequiresDocker class OracleEntityTest : CommonEntityContract(OracleDatabase::createDatabaseDriver)

@RequiresDocker
class OracleWeightLimitTest : WeightLimitContract(OracleDatabase::createDatabaseDriver)

@RequiresDocker
class OracleLogCommandTest : LogCommandContract(OracleDatabase::createDatabaseDriver)

@RequiresDocker class OracleRoleCloneTest : RoleCloneContract(OracleDatabase::createDatabaseDriver)

@RequiresDocker class OracleRoleDiffTest : RoleDiffContract(OracleDatabase::createDatabaseDriver)

@RequiresDocker
class OracleTemporaryPermissionTest :
  TemporaryPermissionContract(OracleDatabase::createDatabaseDriver)
