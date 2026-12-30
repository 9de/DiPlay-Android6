# DiPlay for the FineDigital iQ 5 (Android 6.0 / API 23)

This is a fork of **[shihabal3amri/DiPlay](https://github.com/shihabal3amri/DiPlay)** v0.2.23
adapted to install and run on the FineDigital iQ 5 head unit:

- Android 6.0.1 (API 23), 1024×600 @ 240 dpi, MediaTek MT8163, arm64-v8a
- tested on the `iQ5_API23` (Android 6.0) emulator and smoke-tested on `iQ5_API30`

Upstream requires Android 7.0 (API 24). This fork lowers the floor to API 23 and replaces the
API 24+ calls used on the CarPlay path with API 23-safe equivalents.

![DiPlay on the iQ 5 API 23 emulator](screenshots/01-api23-home.png)

## Install

The ready-to-sideload APK is **`DiPlay-iQ5-0.2.23.apk`** (release build, debug-signed,
versionName `0.2.23-iq5`, package `com.shihab.diplay`, ~20 MB).

```powershell
adb install -r DiPlay-iQ5-0.2.23.apk
```

Or copy it to a USB stick and install it with the head unit's APK installer. It includes the
experimental local CarPlay authentication identity extracted from the upstream v0.2.23 release
APK, so wired/wireless auth works without a CH341 adapter.

## Using it on the iQ 5

1. Launch **DiPlay**. The first-run guide mentions DiLink (BYD); choose **Skip setup** (or
   *Not sure* → *Next*) on the iQ 5.
2. Pick a connection method under **Settings → Connection → Connection setup**:

| Method | How | Notes for the iQ 5 |
| --- | --- | --- |
| **USB** (recommended first try) | On Home tap **Connect with USB**, then plug the iPhone into a **data-capable** USB port with a data cable. Unlock the iPhone, tap **Trust**, and allow CarPlay. | Allow microphone and the local VPN prompt when asked. The app then waits for the iPhone. |
| **Existing Wi-Fi / Same LAN** | Connect the iQ 5's Wi-Fi to the iPhone Personal Hotspot or a shared router. Pair the iPhone with the iQ 5's Bluetooth. In Connection setup choose **Existing Wi-Fi / Same LAN**, enter the Wi-Fi SSID + password, then tap **Connect phone** on Home. | Best wireless option on API 23. Disable client isolation on a router. iPhone Personal Hotspot requires its password and "Maximize Compatibility" helps on 2.4 GHz. |
| **Built-in car hotspot** | Choose it if the iQ 5 can create its own Wi-Fi hotspot, then save the hotspot SSID/password. | On BYD this can auto-start via ADB; on the iQ 5 turn the hotspot on manually in Android settings. |
| **Wi-Fi Direct** | May work if the MT8163 firmware implements Wi-Fi Direct; the upstream Android 7–9 legacy path was not verified on API 23. | Use Existing Wi-Fi or USB if it reports unsupported. |

3. In CarPlay, **swipe down with 3 fingers** to open DiPlay's quick menu (settings, keyboard,
   disconnect). The status and navigation bars are hidden by default in DiPlay/CarPlay
   (**Settings → Display → Hide the status bar / Hide the navigation bar**).
4. For a stalled connection, open **Settings → Diagnostics → Save diagnostic report** and check
   **Home** for the last connection attempt reason.

BYD-specific extras (DiLink dashboard map, HUD, BYD ambient lights, BYD car-button keys, ADB
hotspot automation, vehicle data) do not apply to the iQ 5 and simply stay off/unavailable.

## USB troubleshooting on the iQ 5

Wired CarPlay on the iQ 5 can fail even though wireless CarPlay works. In a real iQ 5 diagnostic
report the USB path reached the iPhone (USB configuration 6 selected, iAP2 control channel open,
MFi authentication accepted) and then the iPhone dropped off the USB bus with
`USB iPhone detached` / `Android could not queue USBMUX read request` — about 30–85 ms after
DiPlay sent the iAP2 power offer (`availableCurrentMa=1500`). That pattern points to the USB port
not sustaining the offered charging current, or MTK USB-network interference.

Try these in order:

1. **Lower the USB charging offer:** **Settings → Connection → USB connection → iPhone charging**
   → **Medium (1 A)**, then **Low (0.5 A)** if needed. Unplug and replug the iPhone; the setting
   applies at the next USB connection. Charging is slower, but CarPlay draws less current.
2. **Turn off the iQ 5's Wi-Fi while using wired CarPlay** (Android Settings → Wi-Fi off). CarPlay
   over USB gets its data from the iPhone's own cellular connection; on some MTK head units an
   active Wi-Fi connection interferes with the USB NCM IPv6 link. If it then works, keep Wi-Fi off
   for wired sessions. (An upstream report with the same `could not queue USBMUX read request`
   error was fixed this way: shihabal3amri/DiPlay#1326.)
3. **Cable/port:** use a short data-capable Lightning/USB-C cable plugged directly into the iQ 5's
   data USB port (no hub or extension cable). Try another USB port if the unit has one; a
   charge-only port cannot work.
4. **Replug cleanly:** after a failed attempt, unplug the iPhone for a few seconds, close and reopen
   DiPlay, then plug it in again and wait up to 20 s.

Useful log lines to look for in a diagnostic report:

- `wired iap2 mfi ... authentication-succeeded` + `carplay-availability` + `wired iap2 tx=0x4301 carplay-start-session`: the head unit side worked up to starting CarPlay.
- `USB iPhone detached deviceId=...` right after `iap2 power/subscriptions sent availableCurrentMa=1500`: the iPhone physically left the USB bus; try steps 1–3.
- `wired iPhone not listed by Android; USB devices=[]`: Android sees no USB device at the port (unplugged, charge-only port/cable, or the port cut power).

## What changed for Android 6.0

Build:

- `minSdk = 23` in `common`, `mobile` and `shared`; `compileSdk`/`targetSdk` set to 36 because
  Android SDK Platform 37 is not published in this environment's SDK channel (project still uses
  AGP 9.3.0 / Gradle 9.5.0 / Kotlin 2.2.10 / JDK 21).
- `androidx.core` 1.18.0 (1.19 requires compileSdk 37) and WorkManager 2.11.2 (minSdk 23;
  upstream 2.12 requires API 24).
- Core library desugaring (`desugar_jdk_libs` 2.1.5) enabled in `shared`, `common`, `mobile`
  for `java.util.function`, streams, `Optional`, `java.time`, `Map.getOrDefault`, etc.
- Native libraries (`libspeex_echo.so`, `liblocal_hotspot_radio.so`, `libxcertplay_i2c.so`)
  copied from the upstream v0.2.23 release APK into `shared/src/main/jniLibs/<abi>/` as
  prebuilt binaries, so the build needs no NDK. Their source remains in `shared/src/main/jni/`.
- Release build in this fork is signed with the local debug key when no
  `ANDROID_KEYSTORE_PATH` is given, and its `versionName` is `0.2.23-iq5`.

Runtime fixes for API 23 (all branch on `SDK_INT >= 24` where applicable, so Android 7+ code
paths are unchanged):

- **`CompatFuture`** (`shared/.../compat/CompatFuture.kt`) — `java.util.concurrent.CompletableFuture`
  is an API 24 class and is **not** backported by `desugar_jdk_libs` 2.1.5. Replaced all app
  usages (`CarPlayVideo`, `DiPlayActivity`, `AmbientLampSession`, `AmbientMusicController`,
  `BydAmbientLightClient`, `BydCarMusicRhythm`) with this drop-in minimal future so video URL
  resolution and ambient features no longer throw `NoClassDefFoundError` on Android 6.0.
- **Locales**: `AppLocale`, `InterfaceSize`, `DiPlayActivity`, `ClusterPlayerView`,
  `IconTextAlignment`, `CarPlayHostActivity` use `primaryLocale()` / `copyLocaleFrom()` fallback
  to the deprecated single `Configuration.locale` on API 23 (`Api24Compat.kt`).
- **Audio** (`AndroidMediaSink`, `MicrophoneUplink`): guarded `AudioRouting` listener,
  `routedDevice`, `AudioTrack.underrunCount`, `AudioManager.activeRecordingConfigurations` and
  `AudioRecord.getTimestamp()` behind `SDK_INT >= 24` with safe fallbacks.
- **Screen/reporting**: skipped `PixelCopy` last-picture capture and `isInMultiWindowMode`
  reporting on API 23; replaced `GradientDrawable.getCornerRadius()` with the computed radius;
  guarded `TransportControls.prepare()`; `UpdateClient` falls back to `contentLength`;
  `ConcurrentHashMap.newKeySet()` replaced with `Collections.newSetFromMap`.
- **TLS/USB lockdown**: `SSLParameters.setEndpointIdentificationAlgorithm` only called on API 24+.
- **Permissions/API 37 stubs** (`Api37Compat.kt`): local `37` / `ACCESS_LOCAL_NETWORK` constants
  because the project compiles against SDK 36.
- **`BydCallPopupTool`**: replaced `OsConstants.O_CLOEXEC` (API 27) with the constant value.
- Keyboard/runtime tests that referenced API 37-only `SoftApConfiguration.Builder.setPassphrase`
  directly now call it reflectively so they compile against SDK 36.

## Verification

- `:mobile:assembleRelease` and `:mobile:assembleStandaloneDebug` succeed.
- Release APK installed and launched on the `iQ5_API23` (Android 6.0.1, 1024×600) emulator:
  setup guide, Home, Settings → Connection / Connection setup / Display, and the USB CarPlay
  waiting screen all work without crashes.
- `Connect with USB` on API 23 reaches `mfi local offline ready ... certificateBytes=607` and
  waits for the iPhone; the app requests microphone permission and local VPN consent on API 23.
- Wireless `Connect phone` without a Bluetooth adapter fails gracefully with an explanation.
- `:shared:testDebugUnitTest` (`CompatFutureTest`, `AmbientLampSessionTest`) and
  `:common:testDebugUnitTest` (`AmbientMusicSettingsUiTest`, `WiredPermissionsTest`,
  `WirelessPermissionsTest`) pass.

**Not yet tested:** a physical iQ 5 head unit, a real iPhone CarPlay session (video, touch,
audio, calls, Siri), Wi-Fi Direct on the MT8163 firmware, and Bluetooth handshake for wireless
CarPlay.

## Build from source

Requirements: JDK 21 (JDK 17+ should work), Android SDK Platform 36 + Build-Tools 36.0.0
(`platforms;android-36`, `build-tools;36.0.0`). No NDK is needed.

```powershell
# from this repository root
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:DIPLAY_AUTH_ASSETS_DIR = (Resolve-Path .\runtime-assets).Path
.\gradlew.bat --no-daemon :mobile:assembleRelease
# -> mobile\build\outputs\apk\release\mobile-release.apk
```

`runtime-assets/offline-mfi/identity.pk8` and `certificate.p7b` are **not** in git (the
`.gitignore` excludes `runtime-assets/`). To rebuild with standalone auth, extract them from the
upstream release APK:

```powershell
# upstream release APK from https://github.com/shihabal3amri/DiPlay/releases/tag/v0.2.23
python -c "import zipfile,os; os.makedirs('runtime-assets/offline-mfi', exist_ok=True); z=zipfile.ZipFile('DiPlay-0.2.23.apk'); [open(os.path.join('runtime-assets', n[7:]),'wb').write(z.read(n)) for n in ('assets/offline-mfi/identity.pk8','assets/offline-mfi/certificate.p7b')]"
```

Then either run `:mobile:assembleRelease` (as above) or `:mobile:assembleStandaloneDebug` for a
debug-sign-suffixed test build (`com.shihab.diplay.hudtest`). Without
`DIPLAY_AUTH_ASSETS_DIR` the build still succeeds but has no bundled identity (use a CH341
adapter or supply assets).

## Screenshots (API 23 emulator, 1024×600)

| | |
| --- | --- |
| ![Home](screenshots/01-api23-home.png) | ![Connection](screenshots/02-api23-connection.png) |
| ![Connection setup](screenshots/03-api23-connection-setup.png) | ![USB waiting](screenshots/04-api23-usb-waiting.png) |

## Credits

- Upstream: **[shihabal3amri/DiPlay](https://github.com/shihabal3amri/DiPlay)** (GPL-3.0),
  based on [xcertplay](https://github.com/shilapi/xcertplay); UI adapted from
  [shihabal3amri/DiAuto](https://github.com/shihabal3amri/DiAuto) (AGPL-3.0). License and notices
  are unchanged (`LICENSE`, `docs/THIRD_PARTY_NOTICES.md`, `docs/licenses/`).
- CarPlay and its icon belong to Apple Inc.; no Apple or BYD affiliation or endorsement is implied.
