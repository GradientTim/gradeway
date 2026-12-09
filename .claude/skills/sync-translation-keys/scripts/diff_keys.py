#!/usr/bin/env python3
"""Diff translation keys referenced in Gradeway's sources against en.properties.

Usage: diff_keys.py <repo_root>

Prints two sections:
  REMOVE - keys present in en.properties but not referenced anywhere in code
  ADD    - keys referenced in code but missing from en.properties

A translation key is any "gradeway.*" string literal in a module's src/main (Kotlin or
Java), wherever it appears: inside Component.translatable(...), in a `when` branch, an
`if` expression, a `val key = ...`, etc. Literals in a permission context
(hasPermission(...), `permission = "..."`, `PERMISSION = "..."`) are permission nodes and
are ignored.

Keys templated with a String parameter of the enclosing top-level function (e.g.
"gradeway.command.$entityType.setPermission.success" or
"gradeway.command.role.add$relationKey.success") are expanded with every value passed
for that parameter at the function's call sites: named literal arguments
(`entityType = "group"`), and arguments forwarding the caller's own parameter of the same
name (`renderSetPermissionError(source, context, entityType, ...)`), resolved
transitively. Nothing here needs updating by hand when commands, entity types or
templated helpers change.
"""
import re
import sys
from pathlib import Path

TOP_LEVEL_FUN_RE = re.compile(r"^(?:(?:internal|private|public|inline|suspend)\s+)*fun\b", re.MULTILINE)
KEY_LITERAL_RE = re.compile(r'"(gradeway\.[a-z$][A-Za-z0-9_.${}]*)"')
PLACEHOLDER_RE = re.compile(r"\$\{?(\w+)\}?")
STRING_PARAM_RE = re.compile(r"\b(\w+)\s*:\s*String\b")
PERMISSION_CONTEXT_RE = re.compile(r"hasPermission\s*\(|\bpermission\s*=|\bPERMISSION\b")


class Function:
    def __init__(self, name: str, source: str, start: int, file_text: str):
        self.name = name
        self.source = source
        self.start = start
        self.end = start + len(source)
        self.file_text = file_text
        signature = source.split("{", 1)[0]
        self.string_params = set(STRING_PARAM_RE.findall(signature))


def find_properties_file(repo_root: Path) -> Path:
    candidates = list(repo_root.glob("*/src/main/resources/languages/en.properties"))
    if not candidates:
        sys.exit(f"no languages/en.properties found under {repo_root}")
    return candidates[0]


def source_files(repo_root: Path) -> list[Path]:
    files = []
    for pattern in ("*/src/main/**/*.kt", "*/src/main/**/*.java"):
        files.extend(p for p in repo_root.glob(pattern) if "/build/" not in p.as_posix())
    return sorted(files)


def split_top_level_functions(text: str) -> list[Function]:
    """Relies on top-level functions starting at column 0 while their bodies are indented."""
    starts = list(TOP_LEVEL_FUN_RE.finditer(text))
    functions = []
    for i, m in enumerate(starts):
        end = starts[i + 1].start() if i + 1 < len(starts) else len(text)
        source = text[m.start():end]
        paren_idx = source.find("(")
        if paren_idx == -1:
            continue
        name_match = re.search(r"(\w+)\s*(?:<[^>]*>)?\s*$", source[:paren_idx])
        if name_match:
            functions.append(Function(name_match.group(1), source, m.start(), text))
    return functions


def call_arguments(text: str, open_paren: int) -> str:
    """Text between the parenthesis at open_paren and its matching close, skipping string contents."""
    depth = 0
    i = open_paren
    in_string = False
    while i < len(text):
        c = text[i]
        if in_string:
            if c == "\\":
                i += 1
            elif c == '"':
                in_string = False
        elif c == '"':
            in_string = True
        elif c == "(":
            depth += 1
        elif c == ")":
            depth -= 1
            if depth == 0:
                return text[open_paren + 1:i]
        i += 1
    return text[open_paren + 1:]


def key_literals(text: str) -> list[tuple[str, int]]:
    """(key, offset) for every gradeway.* literal that isn't a permission node."""
    keys = []
    for m in KEY_LITERAL_RE.finditer(text):
        line_start = text.rfind("\n", 0, m.start()) + 1
        if PERMISSION_CONTEXT_RE.search(text[line_start:m.start()]):
            continue
        keys.append((m.group(1), m.start()))
    return keys


def main() -> None:
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    repo_root = Path(sys.argv[1]).resolve()
    properties_file = find_properties_file(repo_root)

    functions: list[Function] = []
    needed: set[str] = set()
    templated: list[tuple[str, Function | None, Path]] = []

    for path in source_files(repo_root):
        text = path.read_text()
        file_functions = split_top_level_functions(text)
        functions.extend(file_functions)
        for key, offset in key_literals(text):
            if "$" not in key:
                needed.add(key)
                continue
            owner = next((f for f in file_functions if f.start <= offset < f.end), None)
            templated.append((key, owner, path))

    by_name: dict[str, list[Function]] = {}
    for f in functions:
        by_name.setdefault(f.name, []).append(f)

    # values[(function name, param)] -> every literal passed for it, resolved to a fixpoint
    values: dict[tuple[str, str], set[str]] = {}
    wanted = {(f.name, p) for f in functions for p in f.string_params}
    changed = True
    while changed:
        changed = False
        for name, param in wanted:
            for caller in functions:
                for call in re.finditer(r"(?<![\w@])" + re.escape(name) + r"\s*\(", caller.source):
                    line_start = caller.source.rfind("\n", 0, call.start()) + 1
                    if re.search(r"\bfun\b", caller.source[line_start:call.start()]):
                        continue
                    args = call_arguments(caller.source, call.end() - 1)
                    found = set(re.findall(r"\b" + re.escape(param) + r'\s*=\s*"(\w+)"', args))
                    if param in caller.string_params and re.search(r"(?<![\w.\"$])" + re.escape(param) + r"\b(?!\s*=)", args):
                        found |= values.get((caller.name, param), set())
                    current = values.setdefault((name, param), set())
                    if not found <= current:
                        current |= found
                        changed = True

    for key, owner, path in templated:
        placeholders = set(PLACEHOLDER_RE.findall(key))
        rel = path.relative_to(repo_root)
        if owner is None or not placeholders <= owner.string_params:
            print(f"warning: {rel}: can't resolve placeholders in {key} "
                  f"(not String parameters of the enclosing top-level function)", file=sys.stderr)
            continue
        expansions = [key]
        for placeholder in placeholders:
            options = values.get((owner.name, placeholder), set())
            if not options:
                print(f"warning: {rel}: {owner.name}({placeholder}) has no resolvable call-site value - "
                      f"{key} can't be expanded", file=sys.stderr)
                expansions = []
                break
            expansions = [
                re.sub(r"\$\{?" + placeholder + r"\}?(?!\w)", option, k)
                for k in expansions for option in options
            ]
        needed.update(expansions)

    existing = set(re.findall(r"^(gradeway\.[a-zA-Z0-9._]+)=", properties_file.read_text(), re.MULTILINE))

    to_remove = sorted(existing - needed)
    to_add = sorted(needed - existing)

    print(f"# en.properties: {properties_file.relative_to(repo_root)}")
    print()
    print(f"REMOVE ({len(to_remove)} keys unused in code):")
    for key in to_remove:
        print(f"  {key}")
    print()
    print(f"ADD ({len(to_add)} keys missing from properties):")
    for key in to_add:
        print(f"  {key}")


if __name__ == "__main__":
    main()
