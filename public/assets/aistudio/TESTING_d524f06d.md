# Testing Strategy

## Unit tests
- Project serialization, schema migration, ID uniqueness.
- Timeline move/trim/split and timebase conversion.
- Keyframe interpolation/easing.
- Undo/redo command reversal.
- Export settings validation.

## Integration tests
- Import media URI dan permission lifecycle.
- Decode/seek/preview pada format uji.
- Audio/video synchronization.
- Save/reopen/recovery.
- Export MP4 dan metadata validation.

## Device tests
- Redmi A3 32-bit baseline.
- Perangkat Android 64-bit pembanding.
- Low storage, low memory, thermal throttling, background/foreground.

## Acceptance checklist
- Tidak crash pada alur MVP normal.
- Project dapat dibuka kembali tanpa kehilangan edit.
- Split/trim/move menghasilkan durasi yang benar.
- Export dapat diputar dan audio sinkron.
- Cancel export membersihkan resource dan file sementara.
