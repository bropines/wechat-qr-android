# wechat-qr-android

**English** | [Русский](README_ru.md)

WeChat's QR code decoder for Android, small: 2–3 MB per ABI instead of the whole of OpenCV.

It is Tencent's decoder from [opencv_contrib](https://github.com/opencv/opencv_contrib/tree/4.14.0/modules/wechat_qrcode), built from source and linked with only the parts of OpenCV it needs (`core` and `imgproc`). The decoder's two neural networks are left out, so there are no models to ship and no `dnn` module. No Google Play services, no Kotlin runtime, no prebuilt binaries in the repository. Made for [Seenly](https://github.com/bropines/seenly).

Not affiliated with Tencent, WeChat or OpenCV.

## Use

Not on Maven yet. Build the AAR and add it to your app:

```bash
./gradlew :wechat-qr:assembleRelease
```

```kotlin
dependencies {
    implementation(files("libs/wechat-qr-release.aar"))
}
```

```kotlin
// Off the main thread: a big picture takes a while.
val code = WeChatQr.decode(bitmap).firstOrNull()
code?.text      // the contents as text
code?.bytes     // the same as bytes
code?.corners   // x, y of the top-left, top-right, bottom-right and bottom-left corners, or null
```

- Any bitmap config works, and the bitmap is left as it was. Transparent pixels count as white.
- Corners are in bitmap pixels, accurate to about a module, and follow the code: on a code turned a quarter clockwise, its top-left corner is at the top right of the picture.
- `decode` returns an empty list when it finds nothing, and throws `IllegalStateException` when it fails.

Android 5.0 (API 21) and later. The 64-bit libraries support 16 KB memory pages.

| ABI | `libwechatqr.so` |
|---|---|
| armeabi-v7a | 1.9 MB |
| arm64-v8a | 2.9 MB |
| x86 | 3.2 MB |
| x86_64 | 3.2 MB |

These are uncompressed sizes, which is how apps usually store native libraries. The AAR with all four is 4.5 MB.

## Limits

- **QR codes only**: no barcodes, Data Matrix or Aztec.
- **One code per picture.** Without the detector network, the decoder looks at the picture as a whole. We tried six pictures with two or three codes: in three it read one of them, in the other three none. Crop to each code to read several.
- **Very small codes are missed or slow.** See below.
- **Legacy encodings are not converted.** The library is built without iconv, so Kanji, Hanzi and other non-UTF-8 text arrives in its own encoding. Use `bytes` and convert it yourself.

### How small is too small

A 29×29-module code (a 39-character link) in a synthetic 4000×3000 photo with an uneven background and noise. Three scenes per size, each sharp and slightly blurred (σ = 1.2 px): codes read out of 6. The same decoder sources, run on a desktop x86_64 CPU.

| Code's side in the photo | Share of its width | Full size | Shrunk to 2048×1536 | Shrunk to 1024×768 |
|---|---|---|---|---|
| 220–900 px (five sizes) | 5.5–22.5% | all | all | all |
| 160 px | 4% | 6/6 | 6/6 | 0/6 |
| 110 px | 2.75% | 6/6 | 6/6 | 0/6 |
| 80 px | 2% | 5/6, 6–9 s each | 1/6 | 0/6 |

In this test, 2048 px on the long side was a good first try: it read every code down to 110 px, in 0.03–0.6 s each. A phone will be slower. Real photos vary more than these.

## Why this decoder

It was picked after one hard picture: a phone photo of a QR code on a monitor, full of moiré, plus a screenshot of that photo. This is what each decoder did at several sizes, from 600 px to full. It is one code, not a benchmark, and the photo is private, so the result cannot be reproduced from this repository.

| Decoder | Result |
|---|---|
| WeChat QR, without networks | read it at every size |
| zxing-cpp 3.2.0 | not on its own; once, after an adaptive threshold was applied first |
| ZXing (Java) | no |
| BoofCV 1.6.0 | no |
| OpenCV `QRCodeDetector` and `QRCodeDetectorAruco` | no |

The desktop comparison used the WeChat decoder in OpenCV 5.1.0. This library's code, built from 4.14.0, then read both pictures on a phone.

One likely reason is that WeChat's decoder tries four ways of turning the picture black and white, one after another, each at more than one scale.

## Build

You need JDK 21 and the Android SDK; Gradle installs the NDK and CMake if the SDK licences are accepted. On the first build, CMake downloads the OpenCV and opencv_contrib 4.14.0 sources (about 150 MB), checks their SHA-256 and keeps the archives in Gradle's cache.

```bash
./gradlew :wechat-qr:assembleRelease                  # every ABI
./gradlew :wechat-qr:assembleRelease -Pabi=arm64-v8a  # just one, faster
./gradlew :wechat-qr:connectedDebugAndroidTest        # tests, on a device or emulator
scripts/check-aar.sh wechat-qr/build/outputs/aar/wechat-qr-release.aar  # checks an AAR with every ABI
```

CI builds the AAR and runs the tests on Android 5.0 and 14 emulators. The AAR is attached to each [run](https://github.com/bropines/wechat-qr-android/actions/workflows/build.yml).

## Licence

[Apache License 2.0](LICENSE). The native library also contains OpenCV, WeChat QRCode with ZXing, cpufeatures (armeabi-v7a only) and Berkeley SoftFloat. Their notices are in [THIRD_PARTY_NOTICES.txt](THIRD_PARTY_NOTICES.txt) and inside the AAR. If you ship an app with this library, include them.
