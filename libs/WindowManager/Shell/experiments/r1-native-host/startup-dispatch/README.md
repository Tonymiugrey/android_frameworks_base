# Native WM Shell startup seam, non-installable

The reviewed baseline is the current signed audio/Recents-patched APK ending in SHA `...b0b0`. `bash reproduce.sh <android root> <new ext4 output>` only emits DEX and evidence. It does not modify the production APK or mount the device.

Native-only profile replaces the legacy Divider startup slot with `NativeShellService` and removes PiP startup from this specific test constructor. Legacy profile remains exactly the current APK. No run-time fallback between owners; early failure reaches the existing launch error path. Boot callbacks, per-user list, normal service arrays and ordering otherwise unchanged. Bootstrap requires a fixed system_ext payload location and preinstalled same UID/signature, never ignores code-loading security.

Do not enable in the product yet: the host package fixture is unsigned and uninstalled, no legacy UI event bridge has been wired except actual configuration forwarding, and legacy Divider callers are still in ordinary Recents, navbar, and shortcut paths. The patch proves one startup seat, not successful operation nor safe handset boot.
