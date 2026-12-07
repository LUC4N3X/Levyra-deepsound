# Levyra PureDirect

PureDirect is an experimental Android output with one engine and three paths: **USB Direct** for supported USB Audio Class PCM DACs, **Native Direct** for the phone's own wired headphone and line outputs, and **Android Relay**, the standard output that Levyra restores whenever a direct path is unavailable. Enable it from Audio settings after attaching a DAC or wired headphones. The selection applies to the current playback service session and starts disabled. A disconnect or USB failure pauses Levyra and restores standard output. To reconnect, attach the DAC and select it again. The app preserves its queue and keeps the same MediaSession during the change.

## Implementation and provenance

The upstream Android build with bundled native audio adds a separate `levyra_puredirect` JNI library. The Kotlin controller gets a device descriptor through Android USB Host permission. C++ duplicates that descriptor and uses Linux usbfs to claim the audio interfaces, configure their active alternate setting and submit and reap isochronous requests. The driver claims the relevant audio interfaces and requests kernel reattachment when releasing an interface that it detached. It uses the active USB configuration and leaves bus power and externally powered DACs under Android and hardware control.

The Media3 sink receives decoded PCM from the existing local and remote playback pipeline. The USB path sends integer samples directly to the host controller and reports media frames completed by USB. Hardware volume, when accessible, uses the DAC's master Feature Unit. AudioTrack and Oboe use the existing standard sink. FFmpeg and platform decoders remain available. Direct mode bypasses the standard PCM processing chain and blocks the secondary transitions player. An output change prepares the current Media3 item at its retained position. Consecutive compatible Media3 configurations can share an active USB stream. Levyra queue transitions that resolve the next item only at the end and changes that require reprogramming the DAC can introduce a gap.

The implementation was written for Levyra under the repository license using the public [USB-IF Audio specifications](https://www.usb.org/documents?search=audio), [Android USB Host documentation](https://developer.android.com/develop/connectivity/usb/host), [Android UsbDeviceConnection API](https://developer.android.com/reference/android/hardware/usb/UsbDeviceConnection), and [Linux usbfs documentation](https://docs.kernel.org/driver-api/usb/usb.html). [BitPerfect](https://github.com/steve-keep/BitPerfect/) and [decent-player](https://github.com/Ma145/decent-player) were consulted at the feature-description level. The implementation uses Levyra code, the Android NDK and its Linux UAPI headers.

## Experimental compatibility

- Full-speed and high-speed UAC1/UAC2 Type I integer PCM profiles with 16, 24 or 32 significant bits. PureDirect sends the decoder's actual sample rate if the selected DAC profile and packet capacity support it. Rates such as 384 kHz and higher require a compatible profile.
- The initial UAC2 implementation supports a directly referenced clock source. It uses explicit asynchronous feedback where required and detects whether the DAC reports it in the 10.14 or 16.16 format. Devices that require implicit feedback, a clock selector or multiplier, a device-specific workaround, or SuperSpeed endpoint companions may be unsupported.
- Android must expose USB Host and support the usbfs operations used by the driver. OEM permission, kernel and audio policy differences may limit device access. The F-Droid build offers Native Direct only. Desktop clients use their existing audio paths.
- PCM verification keeps position-weighted checksums of the decoded bytes accepted by the sink and of the bytes copied into USB packets. Once per second and whenever the buffer drains, the difference must equal the checksum of the buffered samples, and padding added for a wider PCM container must be zero. A mismatch stops the stream. It covers the host-side stream. Hardware output verification requires independent external measurement. DSD Native and DoP are outside this experimental implementation.
- Direct output has separate DAC volume controls when the hardware exposes a writable master volume. Set the gain on the DAC or amplifier before testing. Android’s system-volume control leaves this USB path’s gain at the hardware setting. Audio focus ducking and the sleep-timer fade leave the USB samples unscaled. Playback continues at the hardware level, and the sleep timer pauses when it expires. While PureDirect owns the DAC, Levyra ignores the Android "becoming noisy" broadcast caused by detaching the standard USB audio driver. A real disconnect pauses playback through the USB path.

## Native Direct

Native Direct plays the decoded PCM through a dedicated `AudioTrack` at the source sample rate, routed to the selected wired headphone, headset or line output with public Android APIs only. It needs no root, hidden API, reflection or vendor parameter. Levyra detects outputs and their declared capabilities at runtime through `AudioManager` and `AudioDeviceInfo`, with no device list.

- **Formats.** 16-bit sources use 16-bit PCM. 24-bit and 32-bit sources use packed 24-bit or 32-bit PCM on Android 12 and later, and 32-bit float on Android 8 to 11. That float carries 24-bit sources exactly and reduces 32-bit sources to 24-bit precision. When the decoder outputs float, Levyra rebuilds the 24-bit integer samples exactly before writing them. A rate change between tracks drains the current stream and opens a track at the new rate.
- **Levyra processing.** The equalizer, normalization, AutoMix, playback speed and the secondary transitions player are bypassed while the path is active. A new audio session keeps app-attached effects away from the track. Audio focus ducking and the sleep-timer fade scale the track volume.
- **What Android decides.** In AOSP, `AudioPolicyManager` skips direct outputs for linear PCM without the direct flag when the rate is 192 kHz or below and the stream has 2 channels or fewer. The public API cannot set that flag, so stereo PCM in that range always reaches the mixer. Above those limits Android may pick a matching direct profile. The mixer can resample to its own rate and apply system effects. On Android 14 and later, Levyra requests a bit-perfect mixer only when `getSupportedMixerAttributes` offers one for the exact format, then reads the preference back. AOSP currently offers mixer attributes for USB devices only, so internal outputs normally report the mixer path. Vendor Hi-Fi DAC modes, such as a quad-DAC setting, remain under ROM control.
- **Honest reporting.** Audio settings and the JSON report keep the requested path, the path Android reports and hardware verification separate. "Bit-perfect mixer confirmed by Android" appears only after Android reads back the applied bit-perfect mixer. A declared direct profile for formats above the mixer limits shows as "Direct output expected, not verifiable". Resampling is reported as likely when the source rate differs from `PROPERTY_OUTPUT_SAMPLE_RATE`. Android answers direct-profile queries for the current media route, so Levyra reports them only when no USB, Bluetooth, HDMI or hearing-aid output is connected. The audio HAL is not exposed to apps. Levyra never claims hardware bit-perfect output.
- **Fallback.** A format that Android rejects, or a track that cannot be opened, restores Android Relay and resumes playback. Unplugging the output, or Android rerouting the track to the loudspeaker, pauses playback and restores Android Relay. Casting, native video and Gentle Wake keep the standard output.
- **Permission.** Requesting a preferred mixer requires the normal `MODIFY_AUDIO_SETTINGS` permission, which Android grants at install time.

## Diagnostics and reporting

Audio settings can detect the DAC, request USB permission, test alternate settings and representative rates, play a short −36 dBFS reference tone after confirmation, and export a JSON report. Configuration success indicates that the device accepted the USB setup. Listening results and external digital measurements provide separate evidence.

The report includes the smartphone model, Android API level, Levyra version, DAC name, eligible profiles and observed USB counters when available. It excludes serial numbers, USB device paths, media identifiers, URLs and account data. The GitHub action copies the report and opens the issue form so the user can review and submit it.

For Native Direct the report adds the output type, the requested and obtained paths, the fallback reason, the declared rates, encodings and direct profiles, the mixer attributes, the Android mixer rate, the stream format and the routed output. It also adds the phone manufacturer, device, board, SoC, ROM build and security patch level.

Use the [PureDirect USB DAC report form](https://github.com/LUC4N3X/Levyra-deepsound/issues/new?template=puredirect_usb_dac.yml) or the [PureDirect Native report form](https://github.com/LUC4N3X/Levyra-deepsound/issues/new?template=puredirect_native_dac.yml) and consult the [compatibility matrix](PUREDIRECT_COMPATIBILITY.md).

## Automated validation

The Virtual DAC runs only in host tests. It exercises the production descriptor parser, PCM packing, clock feedback, simulated transfer completion, timeouts, permission and configuration errors, disconnect and cleanup. The input corpus is synthetic. Sanitizer runs cover descriptor mutation and concurrent playback state observation.

```bash
cmake -S modules/native-audio/src/test/cpp -B build/puredirect-tests -DPUREDIRECT_SANITIZE=ON
cmake --build build/puredirect-tests
ctest --test-dir build/puredirect-tests --output-on-failure
./gradlew :app:testDebugUnitTest --tests '*PureDirect*' --tests '*NativeDirect*'
```

Native Direct host tests use a fake output platform and track. They cover format mapping per Android version, exact float-to-24-bit reconstruction, padding, partial writes, track reuse for the same format and a new track on rate changes, stale routing events, bit-perfect requests, open failures, loudspeaker rerouting, volume and the report wording. No physical internal DAC has been tested yet.
