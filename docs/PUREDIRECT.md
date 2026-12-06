# Levyra PureDirect

PureDirect is an experimental Android output for supported USB Audio Class PCM DACs. Enable it from Audio settings after attaching a DAC. The selection applies to the current playback service session and starts disabled. A disconnect or USB failure pauses Levyra and restores standard output. To reconnect, attach the DAC and select it again. The app preserves its queue and keeps the same MediaSession during the change.

## Implementation and provenance

The upstream Android build with bundled native audio adds a separate `levyra_puredirect` JNI library. The Kotlin controller gets a device descriptor through Android USB Host permission. C++ duplicates that descriptor and uses Linux usbfs to claim the audio interfaces, configure their active alternate setting and submit and reap isochronous requests. The driver claims the relevant audio interfaces and requests kernel reattachment when releasing an interface that it detached. It uses the active USB configuration and leaves bus power and externally powered DACs under Android and hardware control.

The Media3 sink receives decoded PCM from the existing local and remote playback pipeline. The USB path sends integer samples directly to the host controller and reports media frames completed by USB. Hardware volume, when accessible, uses the DAC's master Feature Unit. AudioTrack and Oboe use the existing standard sink. FFmpeg and platform decoders remain available. Direct mode bypasses the standard PCM processing chain and blocks the secondary transitions player. An output change prepares the current Media3 item at its retained position. Consecutive compatible Media3 configurations can share an active USB stream. Levyra queue transitions that resolve the next item only at the end and changes that require reprogramming the DAC can introduce a gap.

The implementation was written for Levyra under the repository license using the public [USB-IF Audio specifications](https://www.usb.org/documents?search=audio), [Android USB Host documentation](https://developer.android.com/develop/connectivity/usb/host), [Android UsbDeviceConnection API](https://developer.android.com/reference/android/hardware/usb/UsbDeviceConnection), and [Linux usbfs documentation](https://docs.kernel.org/driver-api/usb/usb.html). [BitPerfect](https://github.com/steve-keep/BitPerfect/) and [decent-player](https://github.com/Ma145/decent-player) were consulted at the feature-description level. The implementation uses Levyra code, the Android NDK and its Linux UAPI headers.

## Experimental compatibility

- Full-speed and high-speed UAC1/UAC2 Type I integer PCM profiles with 16, 24 or 32 significant bits. PureDirect sends the decoder's actual sample rate if the selected DAC profile and packet capacity support it. Rates such as 384 kHz and higher require a compatible profile.
- The initial UAC2 implementation supports a directly referenced clock source. It uses explicit asynchronous feedback where required and detects whether the DAC reports it in the 10.14 or 16.16 format. Devices that require implicit feedback, a clock selector or multiplier, a device-specific workaround, or SuperSpeed endpoint companions may be unsupported.
- Android must expose USB Host and support the usbfs operations used by the driver. OEM permission, kernel and audio policy differences may limit device access. The F-Droid build and desktop clients use their existing audio paths.
- PCM verification keeps position-weighted checksums of the decoded bytes accepted by the sink and of the bytes copied into USB packets. Once per second and whenever the buffer drains, the difference must equal the checksum of the buffered samples, and padding added for a wider PCM container must be zero. A mismatch stops the stream. It covers the host-side stream. Hardware output verification requires independent external measurement. DSD Native and DoP are outside this experimental implementation.
- Direct output has separate DAC volume controls when the hardware exposes a writable master volume. Set the gain on the DAC or amplifier before testing. Android’s system-volume control leaves this USB path’s gain at the hardware setting. Audio focus ducking and the sleep-timer fade leave the USB samples unscaled. Playback continues at the hardware level, and the sleep timer pauses when it expires. While PureDirect owns the DAC, Levyra ignores the Android "becoming noisy" broadcast caused by detaching the standard USB audio driver. A real disconnect pauses playback through the USB path.

## Diagnostics and reporting

Audio settings can detect the DAC, request USB permission, test alternate settings and representative rates, play a short −36 dBFS reference tone after confirmation, and export a JSON report. Configuration success indicates that the device accepted the USB setup. Listening results and external digital measurements provide separate evidence.

The report includes the smartphone model, Android API level, Levyra version, DAC name, eligible profiles and observed USB counters when available. It excludes serial numbers, USB device paths, media identifiers, URLs and account data. The GitHub action copies the report and opens the issue form so the user can review and submit it.

Use the [PureDirect USB DAC report form](https://github.com/LUC4N3X/Levyra-deepsound/issues/new?template=puredirect_usb_dac.yml) and consult the [compatibility matrix](PUREDIRECT_COMPATIBILITY.md).

## Automated validation

The Virtual DAC runs only in host tests. It exercises the production descriptor parser, PCM packing, clock feedback, simulated transfer completion, timeouts, permission and configuration errors, disconnect and cleanup. The input corpus is synthetic. Sanitizer runs cover descriptor mutation and concurrent playback state observation.

```bash
cmake -S modules/native-audio/src/test/cpp -B build/puredirect-tests -DPUREDIRECT_SANITIZE=ON
cmake --build build/puredirect-tests
ctest --test-dir build/puredirect-tests --output-on-failure
./gradlew :app:testDebugUnitTest --tests '*PureDirect*'
```
