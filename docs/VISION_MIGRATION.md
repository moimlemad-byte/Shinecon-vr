# Shinecon VR — Vision engine migration

This branch is a safe migration workspace. The existing `main` branch is preserved.

## Selected upstream engine

- Project: https://github.com/yessGlory17/android-vision
- Pinned upstream revision: `3fb90eccd9990c2190d98c558481da67fbe78315`
- Upstream release: `v1.24`
- License: GPL-3.0. Any distributed derivative must retain GPL-3.0 and provide corresponding source.
- Upstream package currently targets Android 13+ and arm64-v8a.

## Why this engine

The upstream source already contains a functioning architecture for:
- OpenGL ES 3 stereo rendering and lens geometry.
- Real Android app windows using virtual displays and Shizuku.
- Hand tracking with MediaPipe and pinch interaction.
- Camera passthrough and procedural environment rendering.
- Head tracking, Bluetooth/mouse/key input, and thermal safeguards.

This is a materially stronger base than the previous Shinecon 0.5.0 prototype.

## Required Shinecon adaptations

1. Keep the existing `main` branch untouched until a replacement APK is built and checked.
2. Use an orientation-only, head-locked placement mode as the default. Do not require room anchors, walls, floor detection, or 6DoF room persistence.
3. Make ARCore room scanning optional and disabled by default. The exact handset model RMX3701 is not confirmed by Google's published ARCore supported-device list under that exact model name.
4. Retain optional hand tracking, but allow Bluetooth controller, headset button, gaze, and volume-key fallback.
5. Replace the upstream wrist/home UI with the agreed Shinecon dock: Environments, My Apps, Screen, Controls, Settings.
6. Replace upstream environment choices with the agreed photographic 360-degree scenes and user-controlled ambience.
7. Keep up to two independent screens as the target product requirement; upstream currently advertises up to three app windows, so this needs a deliberate UI/product decision.
8. Preserve the requested pin behavior: pin the entire visible UI relative to the current viewing direction, not to real-world room coordinates.
9. Verify virtual-display/Shizuku behavior on the actual phone. Protected/secure app surfaces may remain black and must not be advertised as supported.

## Compatibility gate

Before adapting UI or publishing an APK:
- Confirm Android version and ABI on the target handset.
- Build the pinned upstream revision in CI.
- Verify the app launches with room scanning disabled.
- Verify Shizuku setup and one ordinary non-DRM Android app window.
- Verify gyro head tracking and stereo alignment inside the Shinecon headset.

## Current status

- [x] Preserve the old project history.
- [x] Create isolated branch `vision-rebuild`.
- [x] Audit upstream README, license, manifest, Gradle configuration, and main runtime files.
- [ ] Import upstream source and build configuration.
- [ ] Apply orientation-only Shinecon behavior and custom dock.
- [ ] Produce and test a new APK.

Do not merge this branch into `main` until the replacement APK passes the compatibility gate.
