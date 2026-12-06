# LockLive

Put any live wallpaper on your lock screen, your home screen or both, including on phones whose
wallpaper picker does not allow it.

## Why

Some launchers and OEM skins never offer a third-party live wallpaper for the lock screen. Honor's
MagicOS is one of them. Its lock screen *can* render one, though, once the wallpaper service is
bound as the lock-screen component. Binding a component to a specific screen needs
`SET_WALLPAPER_COMPONENT`, a system permission that normal apps cannot hold but the ADB shell can.
LockLive uses [Shizuku](https://shizuku.rikka.app/) to make that one call with the shell identity.
It needs no root and no PC.

## Setup

1. Install [Shizuku](https://shizuku.rikka.app/download/) and start it, with wireless debugging
   (Android 11+) or root.
2. Open LockLive and allow it to use Shizuku.
3. Pick a live wallpaper, choose **Lock + Home**, **Lock** or **Home**, then tap **Apply**.

**Lock + Home** runs a single wallpaper engine on both screens, so the animation carries on from the
lock screen to the home screen.

## After a reboot

Some ROMs drop the lock-screen binding on reboot, or when the wallpaper's app is updated. LockLive
remembers its last binding and applies it again in those cases:

- **Shizuku with root** starts at boot, so the wallpaper comes back on its own.
- **Shizuku with wireless debugging** has to be started by hand after every reboot. LockLive shows
  a reminder notification. Start Shizuku, open LockLive, and the wallpaper is restored.

If you switch to another wallpaper yourself, LockLive notices and stops restoring its own. Android 13
and older cannot report which wallpaper is on the lock screen. On those versions, use **Reset lock**
to stop LockLive from restoring it.

## Something went wrong?

When applying fails, tap **Copy details** on the message, or use the bug icon in the top bar. Either
one copies a diagnostics report with your device, Android build, Shizuku state and the wallpaper API
signatures found on your ROM. Paste it into an issue.

## Building

```bash
./gradlew assembleDebug
```

Unit tests:

```bash
./gradlew testDebugUnitTest
```

Release builds are signed with the keystore described in `keystore.properties` (see
`keystore.properties.example`) or the `SIGNING_*` environment variables. Without either, they fall
back to the debug key.

Requirements: Android 8.0 (API 26) or newer.

## Tested devices

<!-- Add device, ROM and Android version as they are confirmed. -->

| Device | ROM | Android | Lock | Home | Lock + Home |
| ------ | --- | ------- | ---- | ---- | ----------- |
| Honor Magic 8 Pro | MagicOS 11 | 17 | ✅ | ✅ | ✅ |

## License

[MIT](LICENSE)
