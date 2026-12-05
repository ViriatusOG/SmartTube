# Releasing the beta (self-updating TV)

The TV's beta build (`org.smarttube.beta`) checks **this** repo for updates via
`common/src/stbeta/res/values/update_urls.xml` →
`https://github.com/ViriatusOG/SmartTube/releases/download/latest/smarttube_beta2.json`.

The app uses a **single permanent release tagged `latest`** (same convention as
upstream). To ship an update:

1. Bump `versionCode` (+1) and `versionName` in `smarttubetv/build.gradle`.
2. Add a new entry to `release/smarttube_beta2.json`:
   ```json
   "32.87": { "versionCode": 2477, "changelog": ["..."] }
   ```
   The entry key is the versionName; `versionCode` must be greater than the
   installed one or the TV will consider itself up to date.
3. Build: `./gradlew :smarttubetv:assembleStbetaDebug`
   → `smarttubetv/build/outputs/apk/stbeta/debug/SmartTube_beta_<ver>_universal.apk`
4. On the `latest` release, replace the assets (GitHub API or web UI):
   - `smarttube_beta.apk` = the universal APK from step 3
   - `smarttube_beta2.json` = the manifest from step 2
5. Commit the gradle + manifest changes and push.
6. On the TV: the check runs on app start (60 s min interval) and in
   Settings → About → "Check for updates". An "Update found" card/dialog appears
   → Install.

Notes:
- The APK is the debug build, signed with the project's local debug key — the
  in-app install only works over an APK with the *same* signature, which this
  flow guarantees (every release comes from this machine/checkout).
- `package.downloadUrlList_arm64-v8a` is preferred by the checker on a 64-bit TV;
  `downloadUrlList` is the fallback. Both point at the universal APK.

## Reproducing builds (submodule state)

The `MediaServiceCore` submodule is pinned to upstream `yuliskov/MediaServiceCore`;
the fork's changes (warm V8 solver, Kids search, 33.15 idle fix) live in local
commits on top of the pinned upstream commit. They are recorded here as
`mediaServiceCore-fork.patch` (diff from the pinned upstream commit to the fork
HEAD). To reproduce a build from a fresh clone:

    git submodule update --init
    cd MediaServiceCore && git apply ../release/mediaServiceCore-fork.patch
