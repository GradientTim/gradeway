---
name: sync-translation-keys
description: Reconcile core-common/src/main/resources/languages/en.properties against the translation keys actually referenced in code (Brigadier command builders under core-common/.../commands/, notifications, update messages, and platform modules such as the plugin-* syntax-error handlers), including keys templated with helper parameters like $entityType/$relationKey in registerEntityPermissionCommands/registerEntityAttributeCommands/registerRoleRelationCommands in BrigadierCommandHelpers.kt. Use when asked to check for missing/unused/orphaned translation keys, audit en.properties after touching a command builder, or add new command messages and need the matching properties entries.
---

# Sync translation keys

Run the bundled script to get the exact add/remove diff instead of grepping by hand:

```bash
python3 .claude/skills/sync-translation-keys/scripts/diff_keys.py <repo_root>
```

It collects every `"gradeway.*"` string literal from every module's `src/main` (Kotlin
and Java) - not just ones written inline in `Component.translatable(...)`, but also keys
picked in `when`/`if` branches or stored in a `val key` first (e.g. `InspectCommand`,
`PlayerCommand` pause/resume errors, `NotificationCommand`, `UpdateMessages`,
`IngameNotificationNotifier`, the `*BrigadierCommand` syntax error in `plugin-bukkit`/
`plugin-bungeecord`). Literals in a permission context (`hasPermission(...)`,
`permission = "..."`, `PERMISSION = "..."`) are permission nodes and are skipped, as are
literals whose first segment isn't lowercase (serial descriptor names like
`gradeway.UUID`). That set is diffed against the keys in `en.properties`. Output is two lists: `REMOVE` (stale keys, safe to delete outright)
and `ADD` (keys referenced in code but missing from the properties file).

Templated keys are expanded automatically. Any `$placeholder` that is a `String`
parameter of the enclosing top-level function works - currently `$entityType` in
`registerEntityPermissionCommands`/`registerEntityAttributeCommands`/
`renderSetPermissionError` and `$relationKey` in `registerRoleRelationCommands` (all in
`BrigadierCommandHelpers.kt`). The script finds every call site and collects the values
passed for that parameter: named literals (`entityType = "group"`) and, transitively,
arguments that forward the caller's own same-named parameter (positional
`renderSetPermissionError(source, context, entityType, ...)`). Nothing needs to be told
to the script by hand when commands change - new sub-commands, entity types and
templated helpers are picked up on the next run. If it can't resolve a placeholder
(it isn't a `String` parameter of the enclosing column-0 function, or no call site
passes a value), it prints a warning to stderr rather than silently misreporting.

## Applying the diff

**REMOVE**: just delete those lines, no replacement needed.

**ADD**: for each missing key, don't invent wording from scratch - read the call site
in the `.kt` file to see exactly which named `Argument.string/numeric/bool("name", ...)` args are
passed (each name is a `<name>` placeholder), then find the closest analogous *existing*
key in `en.properties` (same suffix - e.g. `clearPermissions.success` for a new
`clearAttributes.success`, `permission.add.invalidType` for a new
`*.attributeTypeNotRegistered`) and copy its exact tag structure
(`<prefix>`, `<red>`/`<gray>`/`<green>`, `<primary>`/`<secondary>`), only swapping the
noun/placeholder names. Insert the new line at the position matching the code's declaration
order within its command group, not at the end of the file.

Watch for two recurring patterns in this codebase:

- A key's args don't always map 1:1 to its name - e.g. some `invalidUuid`/`invalidName`
  keys only reference the second placeholder and leave the first one (the `idOrName`) unused in the
  message text. Match what the call site actually passes, not what seems intuitive.
- The generic-helper keys (`setPermission`, `clearAttributes`, etc.) are shared across
  `group`/`player`/`role` - when one is missing for one entity type, check whether
  the identical suffix already exists for a sibling entity type and mirror its wording
  exactly, only swapping the entity noun (player/role/group). The same goes for the
  role relation keys (`addParent`/`addChild`, `removeParent`/`removeChild`).

## Other shipped languages

`en.properties` is the reference. Every other file in the same folder (e.g. `de.properties`) must end up with the
same key set: delete each REMOVE key there too, and add each ADD key at the matching position with a translation
that keeps the exact same tags and placeholders as the new English line. Write non-ASCII characters directly (the
files are UTF-8). `./gradlew :core-common:test --tests "*.ShippedLanguageFilesTest"` verifies key and tag parity.

## After editing

Re-run the script - both `REMOVE` and `ADD` should be empty, with no warnings on
stderr. Also spot-check for duplicate keys:
`grep -oP '^gradeway\.[a-zA-Z0-9._]+(?==)' en.properties | sort | uniq -d` should print
nothing.
