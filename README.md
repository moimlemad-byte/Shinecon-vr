# Shinecon VR

Personal Android VR viewer for a phone-based Shinecon headset.

Status: planning and feasibility prototype. This repository is not yet a working Android app or APK.

## First milestones
1. Confirm target phone, Android version, and headset fit.
2. Prototype stereoscopic rendering and head orientation.
3. Add a lightweight 360-degree environment.
4. Add adjustable virtual screens and Bluetooth controls.
5. Evaluate camera passthrough and external-app capture separately.

See `docs/PRODUCT_SPEC.md` and `docs/TECHNICAL_PLAN.md`.


## Version 0.3.0 — usability and controls

- Added paginated installed-app browsing (six apps per page), with previous/next and refresh controls.
- Corrected app-page indexing so taps launch the app represented by the selected card.
- Added Bluetooth gamepad key navigation for tabs, app pages, and primary actions (D-pad and A/Enter).
- Expanded controller panel with pin, recenter, and control guidance.
- Expanded settings with power profile, three visual-effect levels, and recenter action.
- Persisted the selected visual-effect level and applied it to the renderer on startup.
- Kept mono/full-screen preview and stereo VR mode available from the top switch.

Note: installed apps launch through Android's normal app launcher. In-app capture and rendering of arbitrary third-party apps inside the VR screen is not included in this version.
