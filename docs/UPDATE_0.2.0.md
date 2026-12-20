# Shinecon VR 0.2.0

## Fixes
- Fixed the GLSL screen-edge expression that referenced an undefined identifier and could prevent the scene shader from compiling at runtime.
- Increased the dock and panel footprint and raised text sizing for headset readability.
- Expanded environment selection to six options.

## Added visual environments
- Night forest
- Camp
- Beach
- Mountains
- Night city skyline
- Space with a planet and ring

## Retained controls
- Stereo VR / single-screen inspection mode
- Screen visibility, scale, aspect, curvature, second-screen toggle and position offsets
- Environment effects, pin/recenter and power profile controls

## Limitations
The virtual screen is still a visual placeholder; it does not yet display arbitrary Android apps or video content. The apps section is not integrated with Android app launching or screen capture. Head tracking uses the phone rotation-vector sensor and is 3DoF only.
