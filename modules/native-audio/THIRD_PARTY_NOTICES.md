# Third-party components in levyra-native-audio

Gradle builds this native module only when `levyraNativeAudio=true` and the target is not an F-Droid build. `native-deps/prepare_native_deps.sh` downloads the upstream archives, checks their pinned SHA-256 digests and compiles everything from source without prebuilt binaries.

| Component | Version | License | Source |
| --- | --- | --- | --- |
| FFmpeg: `libavcodec`, `libavutil`, `libswresample` | 7.1.5 | LGPL-2.1-or-later | https://ffmpeg.org/releases/ffmpeg-7.1.5.tar.xz |
| Oboe | 1.11.0 | Apache-2.0 | https://github.com/google/oboe/archive/refs/tags/1.11.0.tar.gz |
| AndroidX Media3 FFmpeg decoder extension | 1.11.0 | Apache-2.0 | https://github.com/androidx/media/tree/1.11.0/libraries/decoder_ffmpeg |

The build configures FFmpeg with `--disable-everything`, excludes GPL and nonfree code and enables only the `aac`, `mp3`, `vorbis`, `opus`, `flac`, `alac`, `pcm_mulaw`, `pcm_alaw`, `ac3`, `eac3`, `dca` and `truehd` audio decoders. See `native-deps/prepare_native_deps.sh` for the full `configure` flags.

The Media3 FFmpeg decoder sources under `src/main/java/androidx/media3/decoder/ffmpeg` and `src/main/cpp/ffmpeg` come from Media3 1.11.0 and omit the experimental FFmpeg video renderer. `FfmpegLibrary.java` has one local change that replaces Checker Framework's `@MonotonicNonNull` with `androidx.annotation.Nullable`.
