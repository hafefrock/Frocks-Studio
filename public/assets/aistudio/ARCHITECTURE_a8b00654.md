# Architecture Specification

## High-level stack
- **UI:** Kotlin + Android UI toolkit (Compose atau Views diputuskan lewat spike performa dan kebutuhan custom timeline).
- **Domain:** Kotlin modules untuk project, timeline, commands, media metadata, effects, export orchestration.
- **Native/media:** Android MediaCodec, MediaMuxer, OpenGL ES; C/C++ NDK hanya untuk komponen yang terbukti perlu.
- **Storage:** app-private project directory, media URI references, SQLite/Room untuk katalog/cache metadata bila dibutuhkan.
- **Project format:** JSON versioned, asset references relatif/URI, migration per schema version.

## Layer boundaries
1. Presentation: workspace, timeline gestures, inspector, dialogs.
2. Application: use cases (import, edit, save, export, undo/redo).
3. Domain: timeline model, clip/layer, keyframes, effect graph, timebase.
4. Infrastructure: media codec, file I/O, database, GPU renderer.

## Core entities
- Project: id, schemaVersion, frameRate, canvasSize, duration, tracks, asset registry.
- Track: id, type, order, muted/hidden/locked, clips.
- Clip: id, assetId, sourceIn/sourceOut, timelineStart, transform, opacity, effects, keyframes.
- Keyframe: time, value, interpolation/easing.
- ExportSettings: container, codec, dimensions, frameRate, bitrate, audio settings.

## Time model
Gunakan integer tick/timebase atau microseconds sebagai representasi utama. Jangan memakai floating-point seconds sebagai satu-satunya sumber kebenaran. Konversi frame dilakukan berdasarkan project frame rate.

## Rendering model
Timeline evaluator menghasilkan render instructions per timestamp. Preview dan export mengonsumsi evaluator yang sama, tetapi memiliki quality profile berbeda. Renderer harus deterministik sejauh codec/GPU memungkinkan.

## Threading and resource ownership
- UI thread: interaksi dan state ringan saja.
- Worker: thumbnail, metadata, waveform, file operations.
- Decode/encode: dedicated executors atau codec callbacks.
- GPU: satu pemilik context/surface yang terkoordinasi.
- Semua queue memiliki batas; frame lama boleh dibuang untuk menjaga preview responsif.

## Dependency policy
- Pin versi dependency.
- Audit lisensi dan ABI sebelum adopsi.
- Hindari memasukkan library besar tanpa benchmark.
- Verifikasi seluruh `.so` memiliki `armeabi-v7a` jika ABI tersebut didukung.
