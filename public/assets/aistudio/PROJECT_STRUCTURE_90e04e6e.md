# Proposed Repository Structure

```text
frocks-studio/
├── app/                         # Android application and workspace UI
├── core/
│   ├── project/                 # Project model, JSON schema, migrations
│   ├── timeline/                # Tracks, clips, commands, keyframes
│   ├── media/                   # Asset catalog, metadata, thumbnails
│   ├── render/                  # Timeline evaluator and render graph
│   └── effects/                 # Effect models and parameter schemas
├── platform/
│   ├── codec-android/           # MediaCodec / MediaMuxer adapters
│   ├── gpu/                     # OpenGL ES renderer and shaders
│   └── storage/                 # URI/file access and persistence
├── native/                      # Optional NDK/C++ components
├── feature/
│   ├── editor/                  # Unified editor workspace
│   ├── export/                  # Export UI and orchestration
│   └── projects/                # Project browser
├── docs/                        # Product and engineering docs
├── prototype/                   # HTML interaction prototypes
└── README.md
```

Struktur ini usulan awal; sesuaikan dengan hasil spike build dan dependency graph. Hindari memecah modul terlalu dini.
