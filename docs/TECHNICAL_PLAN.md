# Technical Plan

## Architecture direction
Use a small Android application shell for permissions, lifecycle, camera access, Bluetooth input, and platform integration. Evaluate a VR rendering layer for stereoscopic presentation and 360° environments. Unity is a candidate, but choose the editor/build workflow before committing.

## Prototype 0 — feasibility
1. Confirm exact phone model, Android version, and headset model.
2. Verify landscape rendering and left/right split-screen alignment.
3. Verify head orientation tracking using phone sensors.
4. Measure frame stability, heat, and battery drain in a short session.
5. Test whether camera placement and headset openings make passthrough practical.

## Prototype 1 — core VR shell
- Render a simple stereoscopic scene.
- Add a small gaze/selection menu and recenter.
- Add one 360° image environment and environment switching.
- Compress assets and load environments on demand.

## Prototype 2 — screens and controls
- Add one adjustable virtual screen, then a second.
- Store screen geometry and environment preferences locally.
- Add Bluetooth navigation and selection.
- Implement direction-relative Pin without room anchors.

## Prototype 3 — optional integrations
- Investigate camera passthrough with runtime permissions.
- Investigate Android screen capture only after explicit MediaProjection consent.
- Treat secure and DRM-protected content as unsupported unless proven otherwise.
- Evaluate hand tracking only if the target device supports it at acceptable performance.

## Build and testing workflow
- Keep source and documentation in GitHub.
- Choose a phone-friendly editing workflow and remote Android build service after selecting the prototype technology.
- Produce debug APKs for installation and real-device tests.
- Record device, Android version, build identifier, performance, and known issues for each test.

## Open decisions
- Exact target phone and Android version.
- Exact Shinecon headset model and lens/IPD range.
- Rendering stack and build pipeline.
- Bluetooth controller model and input mapping.
- Passthrough feasibility with the headset's camera opening.
