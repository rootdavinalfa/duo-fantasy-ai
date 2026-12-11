# Android backlog — 2026-12-11

The user re-prioritized Desktop as the active target on 2026-12-11. Android code is built and committed, but these checks are deferred and must pass before any Playstore/Direct Android release:

- [ ] Build `:androidApp:assemblePlaystoreDebug :androidApp:assembleDirectDebug` against the composite Vulkan source (`-Ppersonaforge.llamatikSource=build/llamatik-src`).
- [ ] Install on a Vulkan-capable device (API 28+) and confirm `logcat` shows the Vulkan backend after a prompt.
- [ ] Load a real 3B/7B GGUF with `gpuLayers = -1`, stream a reply.
- [ ] Record TTFT and tok/s against `< 1.5 s` / `>= 12 tok/s`.
- [ ] Kill the app mid-download and confirm HTTP Range resume from the same byte.
- [ ] Manual background download notification check (WorkManager `setForeground`).
- [ ] POST_NOTIFICATIONS runtime prompt on API 33+.

Desktop remains the gate for Phase 2. Android is not deleted from scope, only deferred.
