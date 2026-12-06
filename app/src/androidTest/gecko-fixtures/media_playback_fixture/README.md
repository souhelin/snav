# Synthetic native media fixture (test APKs only)

`synthetic.webm` is newly generated test content: solid 128×72 teal video, one frame/second,
with a generated 440 Hz mono tone, VP8/Vorbis, 120 seconds. No third-party footage,
user data, downloaded media, DRM or credentials. It is dedicated to the public domain (CC0).

Reproduce with FFmpeg (a developer tool, NOT an Android/app dependency):

```sh
ffmpeg -f lavfi -i color=c=0x206060:s=128x72:r=1 \
  -f lavfi -i sine=frequency=440:sample_rate=8000 -t 120 \
  -c:v libvpx -b:v 12k -c:a libvorbis -q:a 0 -shortest synthetic.webm
```

The audio-only fixture generates its own 120-second PCM WAV in memory. The PNG artwork is
also generated synthetic content. MediaSession handlers run in the page realm, not the
extension's isolated navigator. A content-script reporter relays fixed test-state values
via Gecko native messaging. Injection, reporter and resources are packaged **only** with
`-PsnavEmulatorTest=true`; they are not application features or production JS interfaces.
