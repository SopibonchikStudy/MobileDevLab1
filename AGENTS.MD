# AGENTS.md — Token Efficiency Rules

## File Access
- NEVER read, list, or traverse: `build/`, `app/build/`, `.gradle/`, `.git/`, `.idea/`, `captures/`.
- Do NOT use recursive `find` or `ls` without `--exclude-dir` for the above.
- When you need to find a symbol, use `grep -r --exclude-dir={build,.gradle,.git,.idea}` instead of reading whole files.

## Command Output
- When running Gradle commands, always append `--quiet` or pipe output through `grep` to filter errors/warnings only.
- Do NOT run `./gradlew clean` unless explicitly instructed. Reuse existing build cache.
- When running tests, run only the specific test relevant to the task, not the full suite.

## General
- Do not re-read files you have already read in this session unless they have changed.
- If a file is large, read only the relevant line ranges instead of the whole file.
