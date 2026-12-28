<div align="center">

<img src="https://github.com/user-attachments/assets/68c41b0f-2298-420b-b847-31165faaa502" alt="QazSmartVision.AI" width="480">

# Palm SDK — Android samples

**Palm detection and palm recognition for Android.**<br>
Everything runs on the device, with no network connection.

![Android 7.0+](https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white)
![Arch](https://img.shields.io/badge/arch-arm64--v8a%20%7C%20armeabi--v7a%20%7C%20x86%20%7C%20x86__64-blue)
![On-device](https://img.shields.io/badge/runs-100%25%20on--device-success)

[Screenshots and video](#sample-app-screenshots-and-video) · [Sample app](#sample-app) · [Build and run](#build-and-run) · [Using the SDK](#using-the-sdk-in-your-app) · [Licenses](#licenses)

</div>

## Sample app screenshots and video

<p align="center">
  <a href="https://pub-61ba5c5d7d794c4bbe52260a9e3aec89.r2.dev/palm-sdk/phone-demo.mp4"><img src="https://github.com/user-attachments/assets/fe3457bd-76e6-4989-a06f-10ed3e4cf421" width="280" alt="Palm Demo enrolling a palm and identifying it with the live camera"></a><br>
  <em>Recorded on an iPhone with the iOS sample app. <a href="https://pub-61ba5c5d7d794c4bbe52260a9e3aec89.r2.dev/palm-sdk/phone-demo.mp4">Watch the full video</a>.</em>
</p>

<p align="center">
  <a href="https://github.com/user-attachments/assets/79f4c765-9e09-49e2-beef-a8818319edcb"><img src="https://github.com/user-attachments/assets/79f4c765-9e09-49e2-beef-a8818319edcb" width="24%" alt="Palm Demo home screen with enroll, identify, enrolled palms and Quickstart options"></a>
  <a href="https://github.com/user-attachments/assets/74a17a93-7dfc-4c7c-bde0-12e4554f7174"><img src="https://github.com/user-attachments/assets/74a17a93-7dfc-4c7c-bde0-12e4554f7174" width="24%" alt="Enrolling a palm from the live camera, with the palm outlined in the frame"></a>
  <a href="https://github.com/user-attachments/assets/37bf2b6a-9cd1-47a5-9a75-0536285664dc"><img src="https://github.com/user-attachments/assets/37bf2b6a-9cd1-47a5-9a75-0536285664dc" width="24%" alt="Live camera identifying an enrolled palm with a match score of 0.86"></a>
  <a href="https://github.com/user-attachments/assets/7c96e9cc-be2a-4f9b-b5bc-7a8fc932465b"><img src="https://github.com/user-attachments/assets/7c96e9cc-be2a-4f9b-b5bc-7a8fc932465b" width="24%" alt="Photo identified as an enrolled person with a match score of 0.92"></a><br>
  <em>Home, live enrollment, live identification, and identification from a photo.</em>
</p>

## Sample app

This repository contains the prebuilt SDK (`libs/`) and the sample app (`demo/`).

```text
PalmDemo-Android/
├── demo/                             Palm Demo sample, with the in-app Quickstart (Kotlin)
└── libs/
    └── qsvpalm-release.aar           Palm SDK
```

- **Palm Demo:** enroll palms from the photo library or the live camera, identify from a photo or
  the live camera, and browse or delete enrolled palms.

The live camera has two modes. **Stop on match** (the default) stops as soon as an enrolled person
is recognized. **Real-time** keeps identifying. When enrolling, the app asks for the whole palm in
the center of the frame and rejects cut-off or blurred scans.

## Requirements

- Android Studio with JDK 17
- A device with Android 7.0 (API 24) or later

The SDK's x86 and x86_64 libraries are included for emulators, but have not been tested yet.

## Build and run

1. Clone the repository and open it in Android Studio.
2. Connect a device and run the `demo` app, or build it from the command line:

   ```sh
   ./gradlew :demo:installDebug
   ```

The included license covers the application ID `ai.qazsmartvision.palmdemo`. For your own
application ID, [request a license](#licenses).

## Using the SDK in your app

1. Copy `libs/qsvpalm-release.aar` into your project and add it, with the Kotlin plugin enabled:

   ```groovy
   dependencies {
       implementation files('libs/qsvpalm-release.aar')
   }
   ```

   Its native libraries are compressed, so tell the build not to strip them:

   ```groovy
   android {
       packaging { jniLibs { keepDebugSymbols += '**/libqsvpalm.so' } }
   }
   ```

2. Create one `QsvPalm` and reuse it. Creating it checks the license and loads the models, so
   create it and call the analysis methods off the main thread.

   ```kotlin
   val sdk = QsvPalm.create(context, license)            // throws PalmException

   val palm = sdk.detect(bitmap)                         // an upright ARGB bitmap
   if (palm != null && palm.isUsable) {
       val sharpness = sdk.sharpness(bitmap, palm)       // the sample requires 0.4 to enroll
       val template = sdk.extractTemplate(bitmap, palm)
       val score = PalmTemplate.verify(template, enrolledTemplate)
       val samePalm = score > 0.71f
   }

   sdk.close()                                           // when you no longer need it
   ```

- **Storing templates.** Save `template.toByteArray()` and load it with `PalmTemplate.fromByteArray`.
- **Camera frames in YUV 4:2:0** (CameraX `OUTPUT_IMAGE_FORMAT_YUV_420_888`) can be passed
  without converting them yourself. The width and height must be even.

  ```kotlin
  val frame = YuvFrame(width, height, y, yRowStride, u, uRowStride, uPixelStride,
      v, vRowStride, vPixelStride)
  val palm = sdk.detectYuv420(frame, rotationDegrees)       // null = no palm
  if (palm != null && palm.isUsable) {
      val template = sdk.extractTemplateYuv420(frame, rotationDegrees, palm)
  }
  ```

  Pass the same frame and rotation to both calls. `frame.toBitmap(rotationDegrees)` gives the
  upright image. Leave `mirror` off for camera frames: a mirrored palm reads as the other hand.

## Licenses

The SDK needs a license to run. Pass it as a string that starts with `QSVL1.`. A license covers
the application IDs it names. The sample app includes a development
license (`Config.kt`), valid through December 31, 2027, which does not unlock your own app.

### Get a license

**Free 30-day trial (self-service).** Sign up at the [License Portal](https://lic.qazsmartvision.com/)
with your company name and work email. The sign-in code arrives by email. Then:

1. Choose **Palm SDK** and **Android**.
2. Enter your application ID, for example `com.yourcompany.yourapp`. You can enter several,
   one per line or separated by commas, or a prefix ending in `.*` to cover every identifier
   under it.
3. Click **Generate trial license**. The key appears in a dialog. Copy it, and it stays under
   **License history**. Download the `.txt` file if you prefer.

Use the `applicationId` that is set in your app's `build.gradle`.

**Perpetual license (paid).** For a license with no expiry date, or for longer terms, email
[info@qazsmartvision.com](mailto:info@qazsmartvision.com) with your company, the platforms you need,
and your application IDs. Our team issues the license after payment.

If the license check fails, creating the SDK throws a `PalmException`, and its `code` tells you why:

| `PalmException.code` | Cause |
| --- | --- |
| `LICENSE_INVALID` | The license is missing or malformed, is for another platform, or doesn't include Palm. |
| `LICENSE_APP_MISMATCH` | The license doesn't cover this app's application ID. |
| `LICENSE_EXPIRED` | The license has expired. |

The SDK includes ncnn (BSD-3-Clause).

## Support

Questions about the SDK, licenses or the sample: [info@qazsmartvision.com](mailto:info@qazsmartvision.com).
