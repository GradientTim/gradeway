# Contributing to Gradeway

Thanks for your interest in contributing! Gradeway is still a work-in-progress project, so expect some rough edges –
both in the code and in this guide.

By participating in this project, you agree to abide by the [Code of Conduct](./CODE_OF_CONDUCT.md).

## Getting help / discussing changes

Before starting significant work (a new driver, a new command, a change to the config model), it's worth discussing it
first:

- Open a [GitHub issue](https://github.com/GradientTim/gradeway/issues) describing the bug or feature.
- Or drop by the [Discord server](https://discord.gg/f35EemU4jS) – it's the fastest way to get feedback before you
  invest time in an implementation.

## Project layout

See the "Module layout" and "Architecture" sections of [AGENTS.md](./AGENTS.md) for a detailed breakdown of `core-api`,
`core-common`, the `driver-*` modules, and the platform plugins (`plugin-bukkit`, `plugin-paper`, `plugin-bungeecord`,
`plugin-velocity`). Read that before making structural changes - it documents where new code is expected to live (e.g.,
new database/messaging backends follow the `driver-database-*` pattern, platform-specific config goes in that platform's
own config class, not into `core-api`/`core-common`).

## Development setup

Requires JDK 25.

```bash
./gradlew build                      # build all modules
./gradlew :core-common:build         # build a single module
./gradlew detekt                     # static analysis (config: .config/detekt.yml)
./gradlew spotlessCheck              # check formatting/license headers
./gradlew spotlessApply              # fix formatting/license headers
./gradlew :core-common:test          # run all core-common tests (the only module with tests)
./gradlew :core-common:databaseTest  # run the service tests against Postgres, MySQL, MariaDB, SQL Server and Oracle (needs Docker)
```

Run a single test:

```bash
./gradlew :core-common:test --tests "dev.gradienttim.gradeway.extensions.JavaExtensionsTest"
./gradlew :core-common:test --tests "*.JavaExtensionsTest.isUuid accepts valid uuids*"
```

Tests use `kotlin.test` on JUnit Platform with backtick-quoted test names, e.g.
`` fun `isUuid accepts valid uuids`() ``. New tests belong under `core-common/src/test` - it is currently the only
module with test sources.

### Database tests

The service tests are written once as abstract `*Contract` classes in `core-common/src/test/.../services/` and run
against several databases:

- `./gradlew :core-common:test` runs them against in-memory H2 (and SQLite for the id/name lookups). It's fast and
  needs nothing installed.
- `./gradlew :core-common:databaseTest` runs them against real Postgres, MySQL, MariaDB, SQL Server and Oracle
  servers started with [Testcontainers](https://testcontainers.com/). Each server starts once per test run and every
  test gets its own empty database. You need a running Docker daemon; without one the tests are skipped with a
  message. The first run downloads several GB of images (SQL Server and Oracle are the big ones).

These tests catch SQL dialect differences that H2 hides. CI doesn't run them (they take several minutes), so run them
locally before every pull request, and set `GRADEWAY_REQUIRE_DOCKER=true` if you want a missing Docker daemon to fail
the run instead of skipping it. To add a test, put it in the matching `*Contract` class; it runs on every backend
automatically. To cover a new service, add a contract class plus one subclass per backend (see
`InMemoryServiceTests.kt` and `core-common/src/databaseTest/.../services/*ServiceTests.kt`).

## Before opening a pull request

CI (`.github/workflows/core-common-ci.yml`) runs `detekt`, then `spotlessCheck`, then
`:core-common:test`, then `:core-common:build`, in that order, against JDK 25. Run the same sequence locally before
opening a PR, plus `:core-common:databaseTest`, which CI doesn't run because it takes too long:

```bash
./gradlew detekt
./gradlew spotlessCheck
./gradlew :core-common:test
./gradlew :core-common:databaseTest
./gradlew :core-common:build
```

Additional checks depending on what you touched:

- **Any new `.kt` file** needs the MIT license header from `.data/assets`
  (`spotlessApply` adds it automatically; `spotlessCheck` verifies it).
- **Any command builder change** (`core-common/.../commands/**`) - run the
  `sync-translation-keys` check/skill to reconcile `Component.translatable(...)` keys against
  `core-common/src/main/resources/languages/en.properties`, including the `$entityType`-templated keys used by the
  generic entity-permission/attribute helpers. User-facing text must never be hardcoded.
- **Any change to `en.properties`** needs the same keys in every other shipped language file (see
  [Translations](#translations)); `ShippedLanguageFilesTest` checks this.
- **Manager/service methods that can fail** should return Arrow's `Either<Throwable, T>`
  (`either { ... }` / `raise(...)`), not throw exceptions or return null - follow the existing convention.

## Translations

User-facing messages live in `core-common/src/main/resources/languages/`, one
[MiniMessage](https://docs.advntr.dev/minimessage/format.html) `.properties` file per locale. `en.properties` is the
reference: it defines which keys exist, and every other locale falls back to it for keys it does not define.

### Adding a language

1. Copy `en.properties` to `<locale>.properties` in the same folder. Name it after the language (`fr.properties`) or a
   language and region (`pt_BR.properties`); the name must be a locale the JVM knows.
2. Translate the text of each value. Keep everything else as it is:
    - the keys,
    - every tag: colors and styles (`<red>`, `<primary>`), `<prefix>`, `<br>`, `<hover:...>`, `<copy_id>`,
    - every placeholder (`<player>`, `<role>`, `<error>`, ...), though you may move them within the sentence,
    - escapes such as `\u2192` and `\u0020`.
3. Save the file as UTF-8; accented characters can be written directly. Don't use `'` inside a `<hover:show_text:'...'>`
   text: it ends the hover early.
4. Run `./gradlew :core-common:test --tests "*.ShippedLanguageFilesTest"`. It fails and lists the problem if a shipped
   file has a missing or extra key, a changed tag or placeholder, a duplicate key or a file name that isn't a locale.

A regional file (`de_AT.properties`) only needs the keys that differ from its language (`de.properties`): missing keys
come from the language file first, then from English.

Server owners can do the same without a rebuild: drop a `<locale>.properties` file into the plugin's `languages/`
folder and run `/gradeway reload`. The shipped files there are updated on startup, and edits to their existing keys are
kept.

### Changing messages

When you add, rename or remove a key in `en.properties`, make the same change in every other shipped language file.
If you can't translate a new message, add it in English and say so in the pull request, so the test keeps passing and a
translator can pick it up.

## Code style

- Kotlin 2.4.10, JDK 25, `-Xexplicit-backing-fields` is enabled in `core-api`.
- `warningsAsErrors` is enabled for the Kotlin compiler at the root build - new code must be warning-free rather than
  suppressing warnings.
- Formatting/license headers are enforced by Spotless; run `./gradlew spotlessApply` rather than hand-formatting.
- Static analysis is enforced by detekt (`.data/configs/detekt.yml`).

## Commit / PR expectations

- Keep PRs focused – one logical change per PR is easier to review than a bundle of unrelated fixes.
- Write commit messages and PR descriptions that explain *why* a change was made, not just what changed.
- Link the related issue/discussion if one exists.
- Make sure `detekt`, `spotlessCheck`, and `:core-common:test` all pass locally - CI will run the same checks and PRs
  that fail them won't be merged.

## Reporting bugs / requesting features

Use [GitHub issues](https://github.com/GradientTim/gradeway/issues). Since the project is pre-release, please check
existing issues first – you may be hitting a known limitation. For quick questions or discussion,
the [Discord server](https://discord.gg/f35EemU4jS) is usually faster than an issue.
