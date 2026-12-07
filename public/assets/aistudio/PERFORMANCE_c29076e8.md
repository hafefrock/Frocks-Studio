# Performance & Compatibility Plan

## Baseline device
Redmi A3, Android, ABI yang dilaporkan pengguna `armeabi-v7a` (32-bit). Spesifikasi aktual perlu diverifikasi pada perangkat dan build target.

## Strategy
- Adaptive preview resolution dan frame rate.
- Proxy media untuk file berat.
- Bounded queues dan buffer reuse.
- Lazy loading dan timeline virtualization.
- GPU effects memiliki quality tiers dan fallback.
- Batasi cache berdasarkan memory pressure.
- Progressive export dengan cancel dan resource cleanup.

## Compatibility gates
- Audit ABI seluruh native libraries.
- Uji format media umum dan variasi codec.
- Uji orientasi, variable frame rate, audio sample rate.
- Ukur cold start, scrubbing latency, preview FPS, peak memory, export speed, thermal behavior.

## Expectations
Preview 720p adalah target eksperimen, bukan jaminan. Export 1080p bergantung pada codec, durasi, efek, storage, suhu, dan kemampuan perangkat. Jangan menjanjikan real-time untuk semua efek.
