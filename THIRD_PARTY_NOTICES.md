# Third-party notices

## PRoot Android engine

This project integrates the Android execution engine from https://github.com/oonid/pr as a Git submodule, pinned at commit 863c117c91be5e87a7d4253d9f1a14e30cb73c9a.

The upstream project is multi-licensed. Its license map identifies Android application/library code as MIT, patched PRoot source as GPL-2.0-or-later, pr-cli source as GPL-3.0-or-later, and terminal library code under Apache-2.0. Native binaries follow the corresponding component licenses.

The submodule, source, vendor submodules, license files and notices are retained. Clone with recursive submodules.

## Gemini CLI source

The source mirror provided for this project is preserved as third_party/gemini-cli, pinned at commit 053ce2762f7660e4a00de481240032db2a8efdd1. Upstream: https://github.com/google-gemini/gemini-cli.

The Android app installs and runs the published @google/gemini-cli npm distribution inside Debian. The source submodule is retained for inspection and future source-level integrations; this repository does not claim ownership of Gemini CLI.

## Gemini API CLI source

The source mirror provided for this project is preserved as third_party/gemini-api-cli, pinned at commit 25b313634d75f39bb014eab39c68049bb888a43d. Upstream: https://github.com/google-gemini/gemini-api-cli.

Gemini API CLI is distributed by Google under Apache-2.0 and the Android app installs the upstream Linux ARM64 release after checksum verification. This repository does not claim ownership of Gemini API CLI.

## Runtime downloads

The Debian container, Node.js packages, npm package and gemini-api release are downloaded at runtime from their respective upstream distribution services. Their own licenses and terms apply.
