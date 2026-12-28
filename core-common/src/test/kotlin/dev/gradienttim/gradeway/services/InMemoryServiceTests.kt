/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.TestDatabaseDriver
import dev.gradienttim.gradeway.TestSqliteDatabaseDriver

class CommonAttributeServiceTest : CommonAttributeServiceContract(::TestDatabaseDriver)

class CommonEffectiveAttributeTest : CommonEffectiveAttributeContract(::TestDatabaseDriver)

class CommonGroupServiceTest : CommonGroupServiceContract(::TestDatabaseDriver)

class CommonLogServiceTest : CommonLogServiceContract(::TestDatabaseDriver)

class CommonPermissionInspectorTest : CommonPermissionInspectorContract(::TestDatabaseDriver)

class CommonDeniedPermissionTest : CommonDeniedPermissionContract(::TestDatabaseDriver)

class CommonPermissionServiceCacheTest : CommonPermissionServiceCacheContract(::TestDatabaseDriver)

class CommonPermissionServiceTest : CommonPermissionServiceContract(::TestDatabaseDriver)

class CommonPlayerServiceTest : CommonPlayerServiceContract(::TestDatabaseDriver)

class CommonRoleServiceTest : CommonRoleServiceContract(::TestDatabaseDriver)

class CommonTrackServiceTest : CommonTrackServiceContract(::TestDatabaseDriver)

class H2IdOrNameLookupTest : IdOrNameLookupContract(::TestDatabaseDriver)

class SqliteIdOrNameLookupTest : IdOrNameLookupContract(::TestSqliteDatabaseDriver)

class H2ExposedQueryTest : ExposedQueryContract(::TestDatabaseDriver)

class SqliteExposedQueryTest : ExposedQueryContract(::TestSqliteDatabaseDriver)

class H2EntityTest : CommonEntityContract(::TestDatabaseDriver)

class SqliteEntityTest : CommonEntityContract(::TestSqliteDatabaseDriver)

class H2WeightLimitTest : WeightLimitContract(::TestDatabaseDriver)

class SqliteWeightLimitTest : WeightLimitContract(::TestSqliteDatabaseDriver)

class H2LogCommandTest : LogCommandContract(::TestDatabaseDriver)

class SqliteLogCommandTest : LogCommandContract(::TestSqliteDatabaseDriver)

class H2RoleCloneTest : RoleCloneContract(::TestDatabaseDriver)

class SqliteRoleCloneTest : RoleCloneContract(::TestSqliteDatabaseDriver)

class H2RoleDiffTest : RoleDiffContract(::TestDatabaseDriver)

class SqliteRoleDiffTest : RoleDiffContract(::TestSqliteDatabaseDriver)

class H2TemporaryPermissionTest : TemporaryPermissionContract(::TestDatabaseDriver)

class SqliteTemporaryPermissionTest : TemporaryPermissionContract(::TestSqliteDatabaseDriver)
