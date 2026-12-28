/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.containers.MariaDbDatabase
import dev.gradienttim.gradeway.containers.RequiresDocker

@RequiresDocker
class MariaDbAttributeServiceTest :
  CommonAttributeServiceContract(MariaDbDatabase::createDatabaseDriver)

@RequiresDocker
class MariaDbEffectiveAttributeTest :
  CommonEffectiveAttributeContract(MariaDbDatabase::createDatabaseDriver)

@RequiresDocker
class MariaDbGroupServiceTest : CommonGroupServiceContract(MariaDbDatabase::createDatabaseDriver)

@RequiresDocker
class MariaDbLogServiceTest : CommonLogServiceContract(MariaDbDatabase::createDatabaseDriver)

@RequiresDocker
class MariaDbPermissionInspectorTest :
  CommonPermissionInspectorContract(MariaDbDatabase::createDatabaseDriver)

@RequiresDocker
class MariaDbDeniedPermissionTest :
  CommonDeniedPermissionContract(MariaDbDatabase::createDatabaseDriver)

@RequiresDocker
class MariaDbPermissionServiceCacheTest :
  CommonPermissionServiceCacheContract(MariaDbDatabase::createDatabaseDriver)

@RequiresDocker
class MariaDbPermissionServiceTest :
  CommonPermissionServiceContract(MariaDbDatabase::createDatabaseDriver)

@RequiresDocker
class MariaDbPlayerServiceTest : CommonPlayerServiceContract(MariaDbDatabase::createDatabaseDriver)

@RequiresDocker
class MariaDbRoleServiceTest : CommonRoleServiceContract(MariaDbDatabase::createDatabaseDriver)

@RequiresDocker
class MariaDbTrackServiceTest : CommonTrackServiceContract(MariaDbDatabase::createDatabaseDriver)

@RequiresDocker
class MariaDbIdOrNameLookupTest : IdOrNameLookupContract(MariaDbDatabase::createDatabaseDriver)

@RequiresDocker
class MariaDbExposedQueryTest : ExposedQueryContract(MariaDbDatabase::createDatabaseDriver)

@RequiresDocker
class MariaDbEntityTest : CommonEntityContract(MariaDbDatabase::createDatabaseDriver)

@RequiresDocker
class MariaDbWeightLimitTest : WeightLimitContract(MariaDbDatabase::createDatabaseDriver)

@RequiresDocker
class MariaDbLogCommandTest : LogCommandContract(MariaDbDatabase::createDatabaseDriver)

@RequiresDocker
class MariaDbRoleCloneTest : RoleCloneContract(MariaDbDatabase::createDatabaseDriver)

@RequiresDocker class MariaDbRoleDiffTest : RoleDiffContract(MariaDbDatabase::createDatabaseDriver)

@RequiresDocker
class MariaDbTemporaryPermissionTest :
  TemporaryPermissionContract(MariaDbDatabase::createDatabaseDriver)
