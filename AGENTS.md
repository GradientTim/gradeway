# AGENTS.md

This file provides guidance to AI coding agents when working with code in this repository.

## Project

Gradeway is a work-in-progress Minecraft permission gateway ("gateway" – a LuckPerms-style permission/role/group system)
written in Kotlin, designed to run across multiple Minecraft server platforms (Bukkit/Spigot, Paper/Folia, BungeeCord,
Velocity) sharing one database-backed permission model.

## Common commands

```bash
./gradlew build                      # build all modules
./gradlew :core-common:build         # build a single module
./gradlew detekt                     # static analysis (config: .data/configs/detekt.yml)
./gradlew spotlessCheck              # check formatting/license headers
./gradlew spotlessApply              # fix formatting/license headers
./gradlew checkKotlinAbi             # verify core-api public ABI against core-api/api/core-api.api
./gradlew updateKotlinAbi            # regenerate the ABI dump after intentional API changes
./gradlew :core-common:test          # run all core-common tests (the only module with tests)
./gradlew :core-common:databaseTest  # service contract tests on real databases in Docker (see below)
./gradlew :core-common:test --tests "dev.gradienttim.gradeway.extensions.JavaExtensionsTest"
./gradlew :core-common:test --tests "*.JavaExtensionsTest.isUuid accepts valid uuids*"
```

CI (`.github/workflows/core-common-ci.yml`) runs `detekt`, `spotlessCheck`, `checkKotlinAbi`, `:core-common:test`, then
`:core-common:build`, in that order, against JDK 25 - mirror that sequence locally, plus `:core-common:databaseTest`
(not in CI because it is slow), before considering work done.
`release.yml` builds `:core-api:jar shadowJar` on `v*.*.*` tags and attaches the jars to a GitHub release.

`core-api` has Kotlin ABI validation enabled; its public API is pinned in `core-api/api/core-api.api`. Any change to
`core-api`'s public surface needs `./gradlew updateKotlinAbi` and the updated dump committed alongside it.

Tests use `kotlin.test` on JUnit Platform with backtick-quoted test names (`` fun `isUuid accepts valid uuids`() ``).
New tests belong under `core-common/src/test`; other modules have no test sources yet. Tests run against in-memory
H2/SQLite (`testImplementation` deps of `core-common`) and use the `TestGradeway`/`TestDatabaseDriver`/
`TestPlatformConfig` fixtures in the test root package.

`core-common/src/test/java/.../JavaApiTest.java` uses the API like a Java plugin would and must keep compiling. When
changing `core-api`, keep it usable from Java: no method names that are Java keywords, `fun interface`/`Runnable` instead
of Kotlin function types for callbacks, an explicit overload instead of a default parameter on interface methods, and
`@JvmStatic` in companions. Extend the test when adding API that plugin developers call.

Service tests are abstract `*Contract` classes in `core-common/src/test/.../services/`, taking a `() -> Driver` factory.
`InMemoryServiceTests.kt` subclasses each one for H2 (keeping the `Common*Test` names) and SQLite where relevant. The
separate `databaseTest` suite (`core-common/src/databaseTest`, a Gradle JVM test suite that sees the `test` output)
subclasses them again per backend in `{Postgres,MySql,MariaDb,SqlServer,Oracle}ServiceTests.kt`, using `TestDatabase` objects that start
one Testcontainers server per JVM and create a fresh database (Oracle: a fresh user/schema) per test. Backend subclasses carry `@RequiresDocker`,
which skips them without Docker, or fails them when `GRADEWAY_REQUIRE_DOCKER=true`. CI doesn't run `databaseTest` (too
slow); it must be run locally before considering database-related work done. Add new service tests to
the contract, not a subclass. `databaseTest` isn't part of `check`/`build`, so `./gradlew test` and `build` stay fast.

Spotless enforces the license header from `.data/assets/LICENSE_HEADER` on every `.kt` file - new files need it,
`spotlessApply` will add it automatically.

## Module layout

- `core-api` - pure interfaces/data model, no implementation logic. Defines `Gradeway`/`GradewayLifecycle`, `Driver`
  and its adapters, `*Manager`/`*Service` interfaces, entities (player, role, group, track, permission, attribute, log),
  `*Reference` identity types, events, `CommandContext`, the KSP processor, and config data classes. Published as a
  library (`gradeway-publish`) and ABI-checked (see above). Almost everything here is meant to be implemented elsewhere.
- `core-common` - the actual engine: `Common`-prefixed implementations of every `core-api`
  interface (e.g. `CommonPermissionService` implements `PermissionService`,
  `CommonDriverManager` implements `DriverManager`), Exposed table definitions (`database/models/**`), Brigadier
  command builders (`commands/**`), built-in notification drivers (console, webhook, Discord, Slack), the LuckPerms
  migration strategy, and the Java `artifact/` runtime dependency resolver used by the platform bootstraps. This is the
  module platform plugins depend on and the only one with test coverage.
- `driver-database-*` / `driver-messaging-*` - standalone driver plugins for a single backend (database: Postgres,
  MySQL, MariaDB, SQLite, SQL Server, Oracle, H2; messaging: Redis, Postgres). Each driver module compiles against
  `core-api` only (`compileOnly`), not `core-common`, and is shaded into its own fat jar via the `gradeway-shadow`
  convention plugin, dropped into a `drivers/` folder the running plugin scans.
- `plugin-bukkit-shared` - code shared between `plugin-bukkit` and `plugin-paper` (`BukkitPlatformConfig`, plugin
  messaging driver/broker, connection/lifecycle listeners, `GradewayPermissibleBase`, scheduler, stores).
- `plugin-bukkit`, `plugin-bungeecord`, `plugin-velocity` - platform entry points. Each has a small Java
  `GradewayPlugin` bootstrap that resolves runtime dependencies (listed in `_GRADEWAY/dependencies.txt`, generated by
  the `gradeway-artifact-metadata` convention plugin) via `CommonArtifactResolver` and a platform `*ArtifactInjector`,
  then hands off to a Kotlin `Gradeway*Instance` (`GradewayBukkitInstance`, `GradewayBungeeCordInstance`,
  `GradewayVelocityInstance`) that wires a `CommonGradeway<TheirPlatformConfig>` to platform APIs (command
  registration, `CommandContext`, permission providers, listeners, messaging, notifications).
- `plugin-paper` - Paper/Folia entry point; its Java `GradewayPluginLoader` feeds the same `_GRADEWAY` metadata to
  Paper's `MavenLibraryResolver` instead of `CommonArtifactResolver`, and a Kotlin `GradewayPlugin` does the wiring
  directly.

## Architecture

### Driver loading (the KSP-generated plugin system)

Drivers are the mechanism by which database/messaging backends are added without `core-common`
depending on their client libraries. The full loop:

1. A driver class extends `Driver` (`core-api/.../driver/Driver.kt`) and implements an adapter interface
   (`DatabaseAdapter`, `MessagingAdapter` or `NotificationAdapter` in `driver/adapters/`), annotated
   `@CreateDriver(id, type)` (see `driver-database-postgres/.../PostgresDriver.kt`).
2. `GradewayProcessor` (KSP, in `core-api/.../ksp/`) scans for `@CreateDriver` at compile time and writes a
   `driver.json` (`{id, type, entry}`) into the driver module's jar.
3. At runtime, `CommonDriverManager` (`core-common/.../managers/CommonDriverManager.kt`) scans a
   `drivers/` directory next to the plugin data folder, opens each jar as a `ZipFile`, reads
   `driver.json`, loads the class via a dedicated `URLClassLoader`, and instantiates it.
4. Drivers that live in-process skip the jar-scanning path and are registered directly via
   `DriverManager.registerDriver(...)`: the built-in notification drivers (in `CommonGradeway.load()`) and
   platform plugin-messaging drivers that need a platform object (see e.g. `GradewayBukkitInstance`).

When adding a new database/messaging backend, follow the pattern of an existing
`driver-database-*` module: `ksp(project(":core-api"))` + `compileOnly(project(":core-api"))`, implement the adapter,
and apply the `gradeway-shadow` convention plugin (it shades the `shadow`/runtime configurations and disables the plain
`jar` task in favor of `shadowJar`).

### Dependency injection and lifecycle

`CommonGradeway<TPlatformConfig>` (`core-common/.../CommonGradeway.kt`) is the root object each platform plugin
constructs and owns. It creates every `Common*` implementation of a `core-api` interface itself with `by lazy`, generic
over the platform's own config type (`BukkitPlatformConfig`, `VelocityPlatformConfig`, etc. - see
`ConfigManager<TPlatformConfig>`). They are created once per `CommonGradeway` and survive `unload()`, so anything a
manager or service sets up for a load cycle belongs in `load()`/`unload()`, not in `init`. `load()` registers the
instance in `GradewayProvider` (`core-api`), which backs `Gradeway.getOrNull()`/`getOrThrow()` for plugin
developers; `unload()` or a failed `load()` unregisters it. `register`/`unregister` are marked
`@InternalGradewayApi`. Drivers get their `gradeway` from the driver manager right before `Driver.load()`, so they can't
use it in their constructor or property initializers.

Lifecycle is explicit and ordered: `load()` registers the instance and loads configs → drivers → languages → messaging,
then registers the built-in notification drivers and loads migrations (the migrate command reads
`MigrationStrategyRegistry` directly, so the built-in strategies must be registered by then); `enable()`/`disable()`
toggle databases, messaging, notifications and updates (plus the expired role/permission sweep and audit log cleanup tasks);
`reload()` re-reads configs and reloads messaging, languages, notifications and updates; `unload()` clears stores and caches, reverses `load()` and
unregisters the instance. `GradewayState` gates re-entrant calls (`allowLoad`/`allowUnload`).

### Error handling

Manager/service methods that can fail return `GradewayResult<T, E>` (`core-api/.../utilities/result/`) with a sealed
error type, composed with `resulted(onException) { ... }` / `fail(...)` / `bind()` rather than thrown exceptions.
Lifecycle methods return `LifecycleResult` and use `lifecycle { ... }`; audited service operations use
`gradeway.audited(actor, onException) { ... }`. Follow this convention for new manager/service code instead of
introducing exceptions or nullable-return error signaling. Never call `fail`/`bind` inside a `try` that catches
`Throwable`, it swallows the failure - map exceptions in `onException` instead.

### Persistence

Exposed (`org.jetbrains.exposed`) DAO/DSL over JDBC. Tables live in
`core-common/.../database/models/**`, one file per entity holding the table and its `*Row` DAO class, generally
paired with a "reference" type in `core-api/.../reference/` (e.g. `RoleReference`) used to pass around an identity without pulling in the full
row. Table names are prefixed with `TableConstants.TABLE_PREFIX` from `drivers.toml`. Importing another plugin's data
is handled by `MigrationManager`/`MigrationStrategy` (registered in `MigrationStrategyRegistry`) - the existing
`LuckPermsMigrationStrategy` is the reference implementation.

Rows never leave `core-common`. Each `*Row` is wrapped by a `Common*Entity` in `core-common/.../entity/**` that implements
the `core-api` interface (`row.toApi(gradeway)`). Wrappers extend `CommonEntity`, hold no copied state and compare by row id.
Services write through `entity.row` and return wrappers; `core-api` must not depend on Exposed.

Services and entity relations are read through `Query` (`core-api/.../query/`), filtered by the `*Fields` objects and
implemented by `ExposedQuery`; the per-entity queries and their columns are in `core-common/.../query/EntityQueries.kt`. A
`Query` runs on a virtual thread with its own connection, unless the caller is inside a transaction, which it then joins
(SQLite only has one connection, so waiting for another would hang). Code in `core-common` reads relations with `loaded()`,
which always runs on the calling thread.

### Commands

Built with Mojang Brigadier, platform-agnostic via `CommandContext<TCommandSource>` (`core-api/.../command/context/`),
which each platform implements (`BukkitCommandContext`, `PaperCommandContext`, `BungeeCommandContext`,
`VelocityCommandContext`) for permission checks, actor/UUID mapping and message sending. The single shared entry point
in `core-common/.../commands/GradewayCommand.kt` builds the root `LiteralArgumentBuilder` (plus `reload` and the about
output) and registers subcommands from `commands/gradeway/*Command.kt` (role, group, track, player, permission, cache,
backup, migration, confirmation, notification, log, and the `why`/`whoCan` inspect commands). Generic, reusable subcommand
builders (role relations, entity permissions and attributes, shared across role/group/player) live in
`commands/extensions/BrigadierCommandHelpers.kt` (`registerEntityPermissionCommands`,
`registerEntityAttributeCommands`, `registerRoleRelationCommands`, `requestConfirmation`); argument suggestions, served
from the suggestion index in `caches.suggestions`, live in `BrigadierCommandSuggestions.kt`.

User-facing text is never hardcoded - commands send `Component.translatable("gradeway...")` keys resolved against
`core-common/src/main/resources/languages/en.properties`. After touching any command builder or other user-facing
message, use the **sync-translation-keys** skill (`.claude/skills/sync-translation-keys/SKILL.md` - agents without
skill support can follow its steps manually) to reconcile added/removed translation keys against `en.properties`,
including the `$entityType`/`$relationKey`-templated keys used by the generic helpers in `BrigadierCommandHelpers.kt`.

`en.properties` is the reference language file; other shipped locales (currently `de.properties`) must have exactly
the same keys and the same MiniMessage tags/placeholders per key, which `ShippedLanguageFilesTest` enforces. Any key
added to, renamed in or removed from `en.properties` must be mirrored in every other shipped language file in the same
change (translated, not copied in English, where possible). At runtime `CommonLanguageManager` registers each locale on
top of its base language (for `xx_YY` files) and English, so missing keys fall back to English; language files are
read as UTF-8. See "Translations" in `CONTRIBUTING.md` for the contributor-facing steps.

### Multi-platform config

Configuration is split into three TOML files in the plugin data folder, managed by `CommonConfigManager`:
`config.toml` (`GradewayConfig` - prefix, colors and other shared settings), `drivers.toml` (`DriversConfig` -
database/messaging/notification driver selection and settings) and `platform.toml` (the platform's own config). Each
platform module defines its own `@Serializable` platform config class (`BukkitPlatformConfig`,
`BungeeCordPlatformConfig`, `VelocityPlatformConfig`) and passes a default instance plus its `KSerializer` into
`CommonGradeway`'s constructor. New platform-specific settings go in that platform's own config class, not into shared
config types in `core-api`/`core-common`.

## Code style

- Kotlin 2.5.0 (version in `gradle/libs.versions.toml`), JDK 25 toolchain via the `gradeway-base`
  convention plugin. Explicit backing fields (`field = ...`) are used for the encapsulated-mutable-field pattern, e.g.
  `KeyedRegistry.items`.
- Build logic lives in `buildSrc` as precompiled convention plugins (`gradeway-base`, `gradeway-shadow`,
  `gradeway-publish`, `gradeway-dokka`, `gradeway-release`, `gradeway-artifact-metadata`); library versions are in
  `gradle/libs.versions.toml`.
- Every `.kt` file requires the MIT license header (enforced by Spotless, see above).
- `org.gradle.kotlin.dsl.allWarningsAsErrors` is enabled for build scripts; keep new code (scripts and sources)
  warning-free rather than suppressing.
