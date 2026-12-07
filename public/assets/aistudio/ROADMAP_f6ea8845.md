# FROCKS STUDIO — ROADMAP

**Tagline:** Create Beyond Limits.  
**Produk:** Professional Video Editing • Motion Graphics • VFX  
**Target awal:** Android Native APK, dengan baseline kompatibilitas Redmi A3 32-bit (`armeabi-v7a`).

## Visi produk
Membangun editor video mobile yang menggabungkan alur editing cepat ala CapCut dengan kontrol motion graphics/compositing ala After Effects. Pengalaman inti berada dalam satu workspace terpadu yang dapat menampilkan preview, toolbar kontekstual, timeline, dan inspector properti.

## Prinsip produk
1. **Single workspace:** jangan memecah proses editing menjadi banyak tab utama.
2. **Non-destructive:** edit disimpan sebagai instruksi/properti, media asli tidak diubah.
3. **Offline-first:** editing inti tidak bergantung pada layanan cloud.
4. **Adaptive performance:** kualitas preview menyesuaikan perangkat dan kompleksitas proyek.
5. **Modular engine:** timeline, media, effects, audio, dan renderer memiliki batas modul jelas.
6. **Honest capability:** fitur berat tidak dijanjikan real-time pada perangkat kelas pemula sebelum benchmark.

## Tahapan pengembangan

### Phase 0 — Product definition & technical validation
- [x] Tetapkan nama, tagline, sasaran produk, dan perangkat acuan.
- [x] Tetapkan arah UI satu workspace terpadu.
- [x] Susun baseline arsitektur dan daftar risiko.
- [ ] Buat matriks lisensi seluruh dependency.
- [ ] Buat spike teknis decode/encode pada ABI 32-bit.
- [ ] Ukur batas memori, resolusi, frame rate, dan thermal perangkat nyata.

**Gate:** keputusan teknis berdasarkan build APK dan benchmark, bukan asumsi.

### Phase 1 — Foundation & project system
- [ ] Setup Android project Kotlin + Gradle.
- [ ] Konfigurasi ABI `armeabi-v7a` dan verifikasi dependency native.
- [ ] Project create/open/save/duplicate.
- [ ] Project JSON schema dengan `schemaVersion` dan migration.
- [ ] Media picker, permission handling, thumbnail metadata.
- [ ] Autosave dan recovery setelah aplikasi tertutup.

**Acceptance:** proyek dapat dibuat, disimpan, dibuka kembali, dan tidak kehilangan data setelah restart.

### Phase 2 — Media pipeline & preview
- [ ] Media catalog untuk video, image, audio.
- [ ] Probe metadata, duration, dimensions, rotation, audio streams.
- [ ] Thumbnail generation dan cache terbatas.
- [ ] Video decode menggunakan Android MediaCodec.
- [ ] Preview surface berbasis OpenGL ES / Android rendering surface.
- [ ] Scrubbing, play/pause, seek, frame stepping.
- [ ] Proxy/preview resolution adaptif.

**Acceptance:** media umum dapat dipreview dan di-seek tanpa memuat seluruh file/frame ke RAM.

### Phase 3 — Timeline editing MVP
- [ ] Multi-track video, image, audio.
- [ ] Add, select, move, trim, split, duplicate, delete clip.
- [ ] Track visibility/mute/lock.
- [ ] Snap, ruler, zoom, horizontal/vertical scroll.
- [ ] Undo/redo command history.
- [ ] Clip properties: position, scale, rotation, opacity, volume.

**Acceptance:** pengguna dapat menyusun edit dasar dan menyimpan/membuka kembali hasilnya.

### Phase 4 — Export MVP
- [ ] Render graph berbasis timestamp.
- [ ] Audio/video synchronization.
- [ ] Encode H.264/AAC melalui MediaCodec bila didukung.
- [ ] Mux MP4 dengan MediaMuxer.
- [ ] Progress, cancel, error reporting, output validation.
- [ ] Export presets dan estimasi ukuran.

**Acceptance:** hasil MP4 dapat diputar di pemutar Android dan durasi/audio sesuai timeline.

### Phase 5 — Motion graphics
- [ ] Keyframe engine untuk transform, opacity, volume, effect parameters.
- [ ] Easing presets dan interpolation.
- [ ] Graph editor dasar.
- [ ] Text layer, shape layer, anchor point.
- [ ] Parenting/grouping dasar.
- [ ] Preset animasi.

**Acceptance:** animasi deterministik berdasarkan waktu dan konsisten di preview/export.

### Phase 6 — Compositing & VFX
- [ ] Alpha compositing dan blend modes.
- [ ] Mask: rectangle, ellipse, feather dasar.
- [ ] Chroma key.
- [ ] Blur, glow, color adjustments.
- [ ] Distortion dan particle effects bertahap.
- [ ] Effect stack, enable/disable, reorder, reset.

**Acceptance:** efek memiliki fallback yang aman dan hasil preview/export konsisten.

### Phase 7 — Audio & color tools
- [ ] Waveform cache.
- [ ] Volume envelope, fades, basic EQ.
- [ ] Audio mixing dan ducking sederhana.
- [ ] Exposure, contrast, saturation, temperature, tint.
- [ ] HSL/curves/LUT bertahap sesuai performa.

### Phase 8 — Advanced workflow & AI (opsional)
- [ ] Caption/subtitle editor dan SRT import/export.
- [ ] Auto captions melalui engine lokal/remote opsional.
- [ ] Background removal sebagai fitur opsional dengan batas kompatibilitas jelas.
- [ ] Template, preset, reusable assets.
- [ ] Plugin/effect extension interface setelah core stabil.

**Catatan:** AI bukan ketergantungan untuk editing inti. Fitur cloud memerlukan koneksi dan dapat memiliki biaya; jangan mengirim media tanpa persetujuan pengguna.

### Phase 9 — Hardening & release
- [ ] Stress test proyek panjang dan media besar.
- [ ] Uji crash recovery, storage penuh, permission dicabut.
- [ ] Uji perangkat 32-bit dan perangkat pembanding 64-bit.
- [ ] Audit lisensi, attribution, codec patents/distribution constraints.
- [ ] Accessibility, localization, onboarding.
- [ ] Signed release APK, release notes, backup/restore guide.

## Prioritas rilis
- **MVP:** project system, media import, preview, timeline dasar, undo/redo, MP4 export.
- **V1:** keyframes, text/shape, transitions, basic color/audio, effect stack.
- **V2:** advanced compositing, masks, chroma key, particles, graph editor.
- **V3:** AI assistance, templates, extensibility, advanced workflow.

## Risiko utama dan mitigasi
| Risiko | Mitigasi |
|---|---|
| RAM terbatas | bounded queues, buffer reuse, thumbnail/proxy cache limit, release resource cepat |
| 32-bit native dependency tidak tersedia | audit ABI sejak Phase 0; build fail-fast |
| Preview lag | adaptive resolution/FPS, effect quality tiers, skip non-critical frames |
| Export crash/thermal | progressive rendering, checkpoint, cancellation, thermal-aware pacing |
| Audio drift | timestamp-based sync dan pengujian durasi panjang |
| Lisensi FFmpeg/codec | audit konfigurasi build, lisensi, distribusi sebelum rilis |
| Scope terlalu besar | MVP bertahap, acceptance gate tiap fase |

## Definition of Done umum
- Fitur berjalan pada perangkat target atau batas kompatibilitas dinyatakan.
- Tidak ada kehilangan project/media akibat operasi normal.
- Preview dan export menggunakan evaluasi timeline yang sama.
- Error dapat dipahami pengguna; operasi berat dapat dibatalkan.
- Pengujian unit/instrumentasi relevan lulus.
- Dokumentasi dan changelog diperbarui.
