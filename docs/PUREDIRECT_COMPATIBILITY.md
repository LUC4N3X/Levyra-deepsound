# PureDirect compatibility

Compatibility depends on the combination of Android device, ROM, USB adapter or hub, DAC firmware, and operating rate. This matrix records physical reports.

| Phone and Android | DAC and firmware | Rates and formats | Status | Evidence |
| --- | --- | --- | --- | --- |
| Community testing pending | No physical combination recorded | — | Untested | — |

- **Untested** means no physical playback report is available for that combination.
- **Reported working** means a community tester reported audible playback and supplied host-side diagnostic results for the tested formats.
- **Verified** means the result has sufficient reproducible evidence for the stated rates and formats. Record the test setup, Levyra build, audio playback evidence, disconnect behavior and supporting report. Hardware bit-perfect verification requires a digital capture or equivalent independent comparison. Record that measurement explicitly when available.

Submit results using the [PureDirect USB DAC report form](https://github.com/LUC4N3X/Levyra-deepsound/issues/new?template=puredirect_usb_dac.yml). Virtual DAC and emulator results belong in development validation.

## Native Direct outputs

| Phone, ROM and Android | Output | Rates and formats | Path reported by Android | Status | Evidence |
| --- | --- | --- | --- | --- | --- |
| Community testing pending | No physical combination recorded | — | — | Untested | — |

Native Direct results depend on the ROM's audio policy and HAL. Record the path Levyra reports, not only whether playback was audible. Submit results using the [PureDirect Native report form](https://github.com/LUC4N3X/Levyra-deepsound/issues/new?template=puredirect_native_dac.yml).
