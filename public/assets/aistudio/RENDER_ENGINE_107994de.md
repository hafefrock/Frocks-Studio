# Render Engine Design

## Pipeline
Asset source → demux/decode → timestamp normalization → timeline evaluation → transform/effects/compositing → audio mix → encode → mux/container validation.

## Preview vs export
Keduanya memakai timeline evaluator yang sama. Preview boleh memakai resolusi/FPS/effect quality lebih rendah dan membuang frame tertinggal. Export memproses frame berdasarkan timestamp secara terurut dan menjaga sinkronisasi audio.

## Android components
- MediaExtractor/MediaCodec untuk decode/encode jika format didukung.
- MediaMuxer untuk MP4 muxing.
- OpenGL ES untuk transform/compositing/effect shader.
- FFmpeg hanya bila kebutuhan format/filter tidak tercukupi API platform dan setelah audit ABI/lisensi.

## Memory safeguards
- Jangan decode seluruh video ke RAM.
- Bounded frame queues; buffer pooling/reuse.
- Batasi cache thumbnail, waveform, dan proxy.
- Release codec, surface, bitmap, texture saat tidak digunakan.
- Handle storage full, codec unavailable, thermal pressure, cancellation.

## Export correctness
Validasi output file, codec, dimensions, duration, audio presence, monotonic timestamps, dan playback. Catat metadata export untuk diagnosis.
