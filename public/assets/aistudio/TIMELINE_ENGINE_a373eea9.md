# Timeline Engine Design

## Responsibilities
Mengelola track, clip placement, source ranges, timeline time, snapping, selection, keyframes, command history, dan menghasilkan render instructions.

## Editing operations
- Insert/move clip dengan validasi overlap sesuai kebijakan track.
- Trim start/end tanpa mengubah file sumber.
- Split pada playhead dengan pemetaan source time yang benar.
- Ripple delete/insert sebagai operasi lanjutan, bukan asumsi MVP.
- Track mute/hide/lock dan ordering.

## Data invariants
- `sourceOut >= sourceIn`.
- Durasi clip timeline tidak negatif.
- Semua ID unik dalam project.
- Keyframe terurut berdasarkan waktu; duplikat waktu memiliki kebijakan deterministik.
- Perubahan dilakukan melalui command agar undo/redo konsisten.

## Gesture and snapping
Drag body = move; drag edge = trim; split command menggunakan playhead. Snap ke playhead, clip edges, ruler markers, dan keyframes dengan threshold berbasis pixel yang dikonversi ke waktu.

## Performance
Virtualize clip views, render hanya area timeline terlihat, cache waveform/thumbnail terbatas, batch UI updates selama drag, commit command pada gesture end.
