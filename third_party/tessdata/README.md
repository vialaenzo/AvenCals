# Tesseract language data

`android/app/src/main/assets/tessdata/*.traineddata` are the "fast" LSTM
models from https://github.com/tesseract-ocr/tessdata_fast (branch `main`),
used on-device by the nutrition-label reader (`NutritionLabelOcr`) through
Tesseract4Android. No network is needed at run time.

| File | Size | SHA-256 |
|---|---|---|
| `fra.traineddata` | 1.1 MB | `ced037562e8c80c13122dece28dd477d399af80911a28791a66a63ac1e3445ca` |
| `eng.traineddata` | 3.9 MB | `7d4322bd2a7749724879683fc3912cb542f19906c83bcc1a52132556427170b2` |

License: Apache License 2.0 (same as Tesseract), see
https://github.com/tesseract-ocr/tessdata_fast/blob/main/LICENSE.

The app copies them once to `filesDir/tesseract/tessdata/` (Tesseract needs a
real file path) and re-copies when the asset size changes.
