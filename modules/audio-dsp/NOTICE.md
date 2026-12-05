# Headphone virtual speakers

The bundled `SADIE_D1_FRONT_RESPONSE` coefficients derive from the SADIE II Database, subject D1
(Neumann KU100), measured by Cal Armstrong, Lewis Thresh and Gavin Kearney,
University of York AudioLab. Copyright 2018 University of York.

Source: https://sofacoustics.org/data/database/sadie/D1_48K_24bit_256tap_FIR_SOFA.sofa

Source SHA-256: `e6c72a84dd947b5ef75438ab96a9c2a32ed10f033472b9c4c11a49aff00a8a31`.

Dataset and license: https://www.york.ac.uk/sadie-project/database.html

Reference: https://doi.org/10.3390/app8112029

Licensed under Apache License 2.0; see `LICENSE-SADIE-II.txt`.

Levyra selects the 48 kHz, 256-tap diffuse-field-equalized HRIRs at azimuth
30° and 330°, elevation 0°. Corresponding near-ear and far-ear responses are
averaged to create a symmetric virtual loudspeaker pair. No headphone-specific
equalization is applied. These are modified data, not the complete dataset.

Reproduce the coefficient source using Python with numpy and h5py:

```text
python scripts/generate_headphone_hrir.py D1_48K_24bit_256tap_FIR_SOFA.sofa modules/audio-dsp/src/main/kotlin/com/luc4n3x/levyra/audio/SadieD1FrontResponse.kt
```
