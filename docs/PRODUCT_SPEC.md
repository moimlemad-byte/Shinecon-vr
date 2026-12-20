# Shinecon VR — Product Specification

## Goal
Create a personal Android VR experience for a phone inserted into a Shinecon-style headset. Prioritize comfort, low resource use, and features validated on real hardware.

## Environments
- Photographic 360° environments rather than demanding real-time 3D scenes.
- Initial concepts: night forest, day/night campsite, beach, mountains, and small/large cinema.
- Fast environment switching where practical.
- Optional subtle rain, snow, fog, water, or foliage effects; user-controlled and not time-driven.
- Natural ambient audio per environment, with a global environment-audio mute independent of media audio.

## Virtual screens
- Up to two independent screens, each independently shown or hidden.
- Adjustable size, distance, height, position, rotation, aspect ratio (16:9, 21:9, 4:3), and flat/curved shape.
- Save screen settings per environment.
- Opaque screens with uniform brightness; no transparency.
- Hiding a screen should pause its content/audio and preserve position when the source permits.

## Spatial behavior
- Pin anchors all visible UI relative to the viewing direction at activation.
- Pinned elements remain in that direction as the user turns their head.
- No room mapping or room-scale tracking requirement.
- Recenter redefines the forward direction.

## Controls and interface
- Bluetooth input is the first practical controller path.
- Hand tracking is optional and must be evaluated for device support and resource cost.
- Disable the unused input path where possible when switching modes.
- Main dock: Environments, My Apps, Screen, Controls, Settings.
- Dock can collapse to a floating restore button.
- Simple and advanced settings modes.

## Viewing modes
- Real World mode is the default and may show a live phone-camera view.
- Virtual Environment mode displays selected 360° scenes.
- Passthrough depends on camera permission, camera placement, field of view, and headset openings; it must be tested and may not work on every headset.

## External applications and media
- Access to external apps or web content is a goal, not a guaranteed capability.
- Android does not guarantee arbitrary app embedding or conversion to VR.
- Screen capture requires explicit user consent and may fail for secure surfaces or DRM-protected content.
- Validate any external-app workflow before claiming support.

## Performance and lifecycle
- High Performance and Smart Power modes.
- Simple battery and temperature indicators only.
- Landscape orientation; save last environment and settings.
- Pause appropriately when the phone screen turns off; resume only where Android and the source permit.
- No automatic launch at boot; exit returns to Android home.

## Acceptance
A feature is not complete merely because it is described or coded. It must be built and tested on the target phone and headset.
