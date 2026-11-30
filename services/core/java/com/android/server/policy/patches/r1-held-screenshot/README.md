# R1 held screenshot input and transport

Source review input for the R1 SOS 7.2.0.3 screenshot flow. The patches apply from the Android 15 `frameworks/base` root. They are kept outside the active build inputs.

```sh
git apply --check services/core/java/com/android/server/policy/patches/r1-held-screenshot/framework.patch \
    services/core/java/com/android/server/policy/patches/r1-held-screenshot/services.patch \
    services/core/java/com/android/server/policy/patches/r1-held-screenshot/held-preview-lease.patch
```

- `services.patch` handles the existing Power + Volume Down recognition in both Android 15 input paths. A valid release requests a fullscreen capture and the hold timer requests an interactive region capture. The same gesture can send only one request. Owner changes, cancellation, sleep, keyguard and setup state can invalidate it. Both paths retain Android 15's chord matching window. The factory R1 recognizer used a wider matching window and supported other keys. The default configuration leaves the Android 15 behavior in effect.
- `framework.patch` binds each marked request to the accepted user's SystemUI and checks the user generation through an expiring per-request Binder proof. Interactive timeout extension requires one acknowledgement from the paired SystemUI. The result remains the saved image URI or null, followed by completion.
- `held-preview-lease.patch` lets the secure held menu take focus once with the existing caller-owned chrome token, while capture stays unavailable. The lease becomes valid after the menu is hidden and its original `WindowState` regains focus. Any other focus target revokes the lease. The original caller, time, window frame, display state, user, lockscreen and independently secure-window checks continue to run.

Use the patches with the paired SystemUI. That APK checks the owner proof, sends the region-ready acknowledgement and uses authorized pixels in the original menu. The menu displays the known scroll support while the lease is suspended and waits for the original source before starting capture. Real-device verification covers Back, screen lock, display rotation, cancellation and saved output.
