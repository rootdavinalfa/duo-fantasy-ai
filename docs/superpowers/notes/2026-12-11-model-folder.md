# Model folder configuration — 2026-12-11

The model folder is no longer fixed to the platform default.

## Resolution order

1. `models.dir` setting saved from the desktop Engine screen (persisted in SQLite).
2. `PERSONAFORGE_MODELS_DIR` environment variable.
3. Platform default, e.g. `~/Library/Application Support/PersonaForge/models` on macOS.

The Engine screen has a **Model folder** field and an **Apply folder** button. Applying a folder persists `models.dir`, creates the directory, and sends new downloads there immediately. Already-installed rows keep their absolute paths, so old models stay loadable. The folder is scanned on every app screen refresh: every regular `*.gguf` file is registered automatically, so dropping a model into the folder is enough.

## External drive

The 3B GGUF was removed from the repository worktree and the desktop smoke test now loads it directly from:

```
/Volumes/dvn/AIModel/qwen2.5-3b-instruct-q4_k_m.gguf
```

Measured again from that external path: `ggml_metal`, TTFT 703 ms, 54 tokens in 706 ms, 76.5 tok/s.

To make the app use the external drive:

- enter `/Volumes/dvn/AIModel` in Engine → Model folder → Apply folder, or
- export `PERSONAFORGE_MODELS_DIR=/Volumes/dvn/AIModel` before launching the desktop app.
