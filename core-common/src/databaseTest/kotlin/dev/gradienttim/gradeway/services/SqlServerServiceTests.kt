/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.containers.SqlServerDatabase
import dev.gradienttim.gradeway.containers.RequiresDocker

@RequiresDocker
class SqlServerAttributeServiceTest : CommonAttributeServiceContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerEffectiveAttributeTest : CommonEffectiveAttributeContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerGroupServiceTest : CommonGroupServiceContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerPermissionInspectorTest : CommonPermissionInspectorContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerPermissionServiceCacheTest :
    CommonPermissionServiceCacheContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerPermissionServiceTest : CommonPermissionServiceContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerPlayerServiceTest : CommonPlayerServiceContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerRoleServiceTest : CommonRoleServiceContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerTrackServiceTest : CommonTrackServiceContract(SqlServerDatabase::createDatabaseDriver)

@RequiresDocker
class SqlServerIdOrNameLookupTest : IdOrNameLookupContract(SqlServerDatabase::createDatabaseDriver)
