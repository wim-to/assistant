# Baseline: Assistant

- CI on `main`: green (checked by the lead, not re-checked here).
- `python3 -m unittest discover -s scripts/tests`: **36 tests, OK**, no warnings.
- Gradle (`testDebugUnitTest`, `lintDebug`): not run, by brief.
- Note: there is **no `app/src/test` directory**, so CI's `./gradlew testDebugUnitTest` has no Kotlin tests to run for this repo. `AssistantSearch.kt` and `AssistantGroups.kt` are written "so they can be unit tested" but have none. (Not counted as a finding.)
- String key sets: base `values/strings.xml` has 125 keys (118 translatable); every `values-xx` file (ar, de, es, fr, it, ko, nl, pt-rBR, ru, tr, uk) has all 118. No extras, no gaps.
- Secret scan of git history: no key-like strings, no keystores or `.env` tracked.

## 2026-12-22

| Gate | Baseline (`main`, fffbc06) | After the audit |
| --- | --- | --- |
| `testDebugUnitTest` | passes, no tests existed | passes, 26 tests |
| `lintDebug` | 0 errors | 0 errors |
| Script tests | 36 pass | 36 pass |
| gitleaks, full history | no leaks | no leaks |
| OSV-Scanner | not run: its download and database are not reachable from the build machine | not run |
