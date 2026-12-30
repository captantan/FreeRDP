<!-- SPDX-License-Identifier: Apache-2.0 -->

# The captantan fork of FreeRDP's Android client

This is a fork of `FreeRDP/FreeRDP` for one user. It turns the Android client in `client/Android` into a
personal RDP app, "RDP", published under its own application ID, `dev.captantan.freerdp`, so that it installs
beside upstream's aFreeRDP. The repository is public because most of the Android client is MPL-2.0 and the
source has to be available to anyone who receives the APK. Nothing here goes back upstream unless the
maintainer decides otherwise, case by case.

- **Branches:** `captantan` is the fork's default branch and the only one that is built. `master` mirrors
  upstream and is never built. Remotes: `origin` is the fork, `upstream` is `FreeRDP/FreeRDP`.
- **Based on** upstream release `3.35.1`: cut from tag `3.33.1`, with `3.34.1` merged on 2026-12-01,
  `3.34.2` on 2026-12-08, `3.35.0` on 2026-12-19 and `3.35.1` on 2026-12-29 (see "Upstream 3.34.1
  merged", "Upstream 3.34.2 merged", "Upstream 3.35.0 merged" and "Upstream 3.35.1 merged" below). The one upstream commit the fork had cherry-picked, `b1ced020d`
  (`ACCESS_LOCAL_NETWORK`), arrived with `3.34.0`; the fork carries no upstream commit of its own now.
- **Upstream changes come in only at upstream release tags**, never from upstream `master`.
- **Who builds it:** releases are built and signed outside this repository, from a release tag of this fork.
  The signing key is not in the repo. The only compiler that runs on pull requests is the GitHub Actions
  check described below, so a change is not finished until that check is green.

## The rules for changes

1. **Keep edits to upstream files as small as possible.** Upstream releases about every two weeks and every
   edit has to survive a merge. New behaviour goes in new files, in the package
   `com.freerdp.freerdpcore.captantan` (`client/Android/Studio/freeRDPCore/src/main/java/...`), and is hooked
   into upstream files with the smallest possible edit.
2. **Mark every edit to an upstream file with a `captantan fork` comment** (Java, Gradle, CMake and XML
   comments, on the line or just above it). `git grep -n "captantan fork"` then lists every place we differ.
   This also satisfies Apache-2.0 section 4(b) (modified files must say so).
3. **Keep every licence header.** Most Android client files are MPL-2.0: changes to them stay MPL-2.0 and the
   source stays public. New files of ours get an Apache-2.0 header (`SPDX-License-Identifier: Apache-2.0`).
4. **No code from GPL projects** (Moonlight for Android, aRDP, ...). Ideas are fine; code is not.
5. **Per-connection settings of ours do not go into upstream's bookmark database** (a versioned Room schema:
   a column of ours would collide with upstream's next migration). Use a separate store keyed by bookmark ID.
6. **Never change the application ID or the signing key.** Either one makes a new app on every device.
7. Leave upstream's 16 workflow files in `.github/workflows/` untouched (so merges never conflict on them) and
   keep them disabled in the fork's Actions settings, except CodeQL, which the owner keeps active (decided
   2026-12-01). GitHub lists a workflow only after its first run, and only a listed one can be disabled:
   `clang-tidy` and `clang-tidy-post` have never run as of 3.35.1, and `fuzzing` (monthly, on the 21st)
   first showed up on 2026-12-21, active (its job is skipped outside `FreeRDP/FreeRDP`); disable each
   once it shows up (`timezone-update` did, and was disabled on the owner's word on
   2026-12-16). After each upstream merge, `gh workflow list -a -R
   captantan/FreeRDP` shows whether a new one arrived; disable it with `gh workflow disable <file> -R
   captantan/FreeRDP`.

## UI conventions

Every screen the fork adds or changes follows these (package 7.2a set them up; 7.2b restyles upstream's
own screens to match).

- **Theme.** Every activity uses upstream's theme names, `Theme.Main` (with the action bar) or
  `Theme.Main.Session` (the session window, none), and both are the fork's `Theme.Captantan`: Material 3
  Expressive from Material Components for Android (`com.google.android.material:material`). A new
  activity gets `android:theme="@style/Theme.Main"`, or a style whose parent is `Theme.Main`. Never a
  `Theme.AppCompat.*`, `Theme.MaterialComponents.*` or framework theme, and never a theme overlay that
  changes colours.
- **Components.** Material components (`com.google.android.material.*`), in their `Material3Expressive`
  style where Material has one, else `Material3`; the theme already makes them the default (a `<Button>`
  in a layout inflates as a `MaterialButton`). For example `MaterialButton`, `MaterialSwitch`,
  `MaterialCardView`, `Slider`, chips, `MaterialToolbar`, `BottomSheetDialog`, `Snackbar`, Material's list
  items. Not their framework or AppCompat counterparts. Text uses the Material 3 type scale
  (`?attr/textAppearanceTitleMedium`, `?attr/textAppearanceBodyLarge`, ...), never sizes in `sp` or
  `?android:attr/textAppearanceLarge`; corners use the shape scale (`?attr/shapeAppearanceCornerMedium`,
  ...).
- **Colours only through theme attributes:** `?attr/colorPrimary`, `?attr/colorOnSurface`,
  `?attr/colorSurfaceContainer`, ... in layouts and drawables, `MaterialColors.getColor(view,
  androidx.appcompat.R.attr.colorPrimary)` in code (R classes are not transitive: an attribute is in
  the R of the library that defines it, `colorPrimary` in AppCompat's, `colorSurfaceContainer` in
  Material's). Never a hex value or an `@color/` resource
  in fork UI. Pair each container colour with its "on" colour. Errors use the `colorError` family. The
  only fixed colours are `aFreeRDP/src/main/res/values*/captantan_colors.xml`, which feed the theme.
- **Dialogs:** `MaterialAlertDialogBuilder` (`com.google.android.material.dialog`), which returns an
  `androidx.appcompat.app.AlertDialog`. A dialog that a session thread waits on goes through
  `captantan/BlockingPrompts`, as `CertificatePrompt` and `SessionPrompts` do. Never
  `android.app.AlertDialog` or `ProgressDialog`. Bottom sheets: `BottomSheetDialog`.
- **Preference screens:** an AndroidX `PreferenceFragmentCompat` with its XML in `res/xml/`, inside an
  activity on `Theme.Main`, as `ConnectionOptionsFragment` is. Use the library's own preferences
  (`SwitchPreferenceCompat`, `ListPreference`, `SeekBarPreference`, ...) and no custom preference
  layouts; they take their colours and type from the theme. Since 7.2b the theme's `preferenceTheme`
  (`captantan_preference_styles.xml`) makes switches and type Material 3, and `captantan/SettingsStyle`
  draws each category as a rounded group, for every preference screen without further code.
- **Edge to edge.** With target SDK 37 every window is edge to edge on Android 15 and later: the system
  bars are transparent and the window draws behind them, and the bar colours in the theme only apply on
  Android 10 to 14. On a screen with the action bar, AppCompat keeps the action bar below the status bar
  and hands the remaining insets to the content; upstream's root layouts take them with
  `android:fitsSystemWindows="true"`. A new screen does the same, or, for a list that should scroll
  behind the navigation bar, applies `WindowInsetsCompat.Type.systemBars() | displayCutout()` as padding
  with `ViewCompat.setOnApplyWindowInsetsListener` and `android:clipToPadding="false"`. A window without
  the action bar (the session, a full-screen overlay) handles all insets itself, as `SessionActivity`
  does. Nothing may sit under a system bar unreadably, on a phone with gesture navigation or three
  buttons, or a tablet's taskbar. Never set the bar colours or icon colours in code: the theme sets dark
  icons for the light theme and light icons for the dark one.
- **Light, dark and dynamic colour.** Every screen works in light and dark (the system setting, or the
  app's own "Theme" setting under Settings) and with any wallpaper: on Android 12 and later the colours
  come from the wallpaper, on Android 10 and 11 from the fallback scheme. Check a new screen on a device in
  both modes. Nothing in the app may assume a particular hue.
- **Lists, settings and menus** (7.2b): items in rounded groups on the page tone
  (`ConnectionRows.pageColor` / `elementColor`), large corners at a group's ends and small ones
  between, 2 dp apart, at most 720 dp wide and centred; a menu is `captantan/MaterialMenu`, not
  AppCompat's `PopupMenu.show()` (build the items in a `PopupMenu` or any `Menu`, then
  `MaterialMenu.show(anchor, menu)`).
- **Over a session window**, fork UI is a dialog or a bottom sheet (as the session switcher): it takes
  input focus, so held physical keys are released on the session and nothing is typed into it behind
  the sheet. Dismiss it before something that may show a session's prompt (a switch, an attach).
- **Live sessions in a list** are marked with the primary colour and their state in words; a session
  waiting for an answer with the error colours (the switcher's row: `colorErrorContainer` /
  `colorOnErrorContainer`). Words for states and places come from `captantan_state_*` and
  `captantan_where_*`, so the switcher, the list and the notification (2.3) say the same.
- **Text is in resources, in every shipped language** (8.2). No user-facing text in Java or a layout,
  menu or preference XML: a `captantan_*` string in `freeRDPCore/src/main/res/values/captantan_strings.xml`,
  and in the same pull request its translation in each shipped language's
  `values-<lang>/captantan_strings.xml` (today Italian), in the glossary's words. The compile check
  fails otherwise. Logs stay English. Leave room: Italian runs about a third longer than English.
- **Where things go.** Theme-only resources (the theme, its colours) are in the app module
  (`aFreeRDP/src/main/res/values*/captantan_*.xml`). Styles, layouts and drawables that fork code in
  `freeRDPCore` uses go in `freeRDPCore/src/main/res/` under `captantan_*` names, since the library cannot
  see the app's resources; Material's attributes are available there.

## What differs from upstream

New files of ours, and every edit to an upstream file (each marked `captantan fork` in the file unless the
file has no comment syntax):

**Build and compile check**

- `.github/workflows/captantan-android.yml` (new): the compile check.
- `client/Android/Studio/release.properties` (new): the fork's build settings (arm64-v8a only, no split APKs,
  FFmpeg off), the NDK (`NDK_VERSION`: the stable r29, `29.0.14206865`; upstream's default in `build.gradle`,
  `29.0.13113456`, is r29 beta 1) and the version (`VERSION_NAME`, `VERSION_CODE`). When upstream moves to a
  newer NDK, follow it here, with a stable release.
- `client/Android/Studio/aFreeRDP/captantan.gradle` (new): the `preview` build type, and `ndkVersion` and ABI
  filter for the app module. Applied from `aFreeRDP/build.gradle` by one added line.
- `client/Android/Studio/aFreeRDP/preview-key/` (new): a public throwaway key for the test build only.
- `client/Android/Studio/aFreeRDP/src/preview/` (new): the "RDP debug" label of the test build.
- `client/Android/cmake/CaptantanMakeJobs.cmake` (new), used by `ExternalOpenSSL.cmake`,
  `ExternalOpenH264.cmake` and `ExternalFFmpeg.cmake` (edited): `make -j` is capped at the core count. Upstream's
  bare `-j` starts an unlimited number of compilers.
- `aFreeRDP/build.gradle` (edited): no signing config on `release` (the builder signs), and the application ID.

**App identity** (package 1.2)

- Application ID `dev.captantan.freerdp`; the Java namespace stays `com.freerdp.*`, so no source file moves.
- Label "RDP": `aFreeRDP/src/main/AndroidManifest.xml` and `app_title`. The two core strings that name aFreeRDP
  (`accessibility_keyboard_label`, `preference_default_client_name`) are overridden in the app module's
  `res/values/strings.xml` and `res/values-sv/strings.xml` (the core library has a Swedish version of both),
  not edited in `freeRDPCore`.
- The clipboard provider authority follows the application ID: `${applicationId}.clipboard` in
  `freeRDPCore/src/main/AndroidManifest.xml`, and `ClipboardImageProvider.getContentUri(Context)` (was the
  constant `CONTENT_URI`) used by `ClipboardManagerProxy.java`. The file provider already used
  `${applicationId}.fileprovider`.
- The About page (`aFreeRDP/src/main/assets/{about_page,de_about_page}/about*.html`) says this is a personal
  fork and links to this repository, and links to `assets/captantan_notices.html` (new), the third-party
  notices for what the APK contains. Edit that list when a library is added to or dropped from the build.
- **Launcher icon** (package 1.7): a white ring with two offset chevrons running clockwise on flat cobalt
  `#0047AB`; original artwork, chosen by the maintainer. Four new files in the app module, which override
  the library's resources of the same name, so `freeRDPCore`'s upstream icon files are not edited:
  `aFreeRDP/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` (the adaptive icon; its background is our
  `@drawable/ic_launcher_background`, not the library's white `@color/ic_launcher_background`) and
  `res/drawable/ic_launcher_{background,foreground,monochrome}.xml` (the monochrome one is the themed
  icon). The source artwork is `aFreeRDP/captantan-launcher-icon.svg` (not built): edit it first, then
  mirror the change in the drawables. No PNG icons: adaptive icons exist on every Android version this
  app runs on. There is no `android:roundIcon`: the launcher masks the adaptive icon itself. The pinned
  shortcuts of `ShortcutsActivity` use the same `@mipmap/ic_launcher`. The test build has the same icon
  and differs by its label. Not yet looked at on a device when this was written (launcher, Recents,
  themed icon).

**H.264 through MediaCodec, decoder logging** (package 1.3)

- `release.properties`: `-DWITH_MEDIACODEC=ON` in `CMAKE_ARGUMENTS`. The superbuild
  (`client/Android/cmake/ExternalDeps.cmake`, `ExternalFreeRDP.cmake`) forwards it to libfreerdp, which then
  compiles `h264_mediacodec.c` and `dsp_mediacodec.c` and links the platform's `libmediandk.so`. OpenH264
  stays built, linked and packaged. `h264_register_subsystems` (`libfreerdp/codec/h264.c`) lists MediaCodec
  before OpenH264, and `h264_context_init` takes the first whose `Init` succeeds, so OpenH264 is used only
  when the MediaCodec decoder cannot be created, configured or started. There is no fallback once it has
  started: a decode that fails later is logged and the update dropped (`libfreerdp/gdi/gfx.c`). AVC420 and
  both halves of AVC444 go through the same decoder.
- The flag also turns on two other MediaCodec paths in libfreerdp: AAC audio decoding (`dsp.c`,
  `dsp_mediacodec.c`: the client now accepts AAC formats the server offers, judged by the format alone, so
  a server that prefers AAC sends AAC, decoded by MediaCodec) and the H.264 encoder for camera redirection
  (`video.c`, used only when the server opens a redirected camera; its subsystem line says `encoder`).
- `libfreerdp/codec/h264.c` (edited, two lines in `h264_context_init`): logs
  `H.264 decoder subsystem: <MediaCodec|OpenH264>` at INFO when a subsystem is chosen.
- `libfreerdp/codec/h264_mediacodec.c` (edited, one line in `mediacodec_init`): the line
  `MediaCodec using video/avc codec [<name>]` is INFO instead of DEBUG. Package 7.1 adds one more line next
  to this one and a field in `h264.h` ("Connection statistics"); upstream changes `h264_mediacodec.c`
  often, so re-check them after each merge.
- `captantan/AvcDecoderLog.java` (new), started by one line in `GlobalApp.onCreate`: once per process, on a
  background thread, logs every `video/avc` decoder from `MediaCodecList` with `isHardwareAccelerated()`,
  `isSoftwareOnly()`, `isVendor()`, the codec it is an alias of, the largest size and low-latency support,
  under the logcat tag `captantan.codec`. Since package 1.4 the table is also logged again at every
  connect that uses H.264 (`AvcDecoderLog.logNow()`, called from `GraphicsMode.gfxArgument` right after
  the graphics mode line), because logcat's main buffer can rotate the start-up table away before a session
  connects.
- No new library is packaged (`libmediandk.so` is part of Android), so `captantan_notices.html` is unchanged.

**How to confirm hardware decoding.** Native log lines reach logcat under the WLog logger name
(`com.freerdp.codec` here) at the level the bookmark's "Debug level" sets, INFO by default; WLog's root
level is INFO before any session too. Start the app, connect with H.264 on (the default), and run:

```bash
adb logcat -s com.freerdp.codec captantan.codec
```

Take the logcat after connecting: at connect `captantan.codec` logs the graphics mode line
(`graphics mode <mode> (bookmark <id>): /gfx:...`, package 1.4) and the decoder table again, so the mode,
the table and the decoder name in use are in the same capture.

- Good: `H.264 decoder subsystem: MediaCodec` and `MediaCodec using video/avc codec [c2.<vendor>.avc.decoder]`
  (or `OMX.<vendor>...`), and the `captantan.codec` table lists that name with `hardware=true`. The pair
  appears twice per graphics surface (the context is created and then reset to the surface size) and once
  at app start (the library's H.264 probe).
- Software through MediaCodec: the name in use is `c2.android.avc.decoder` (or another with
  `hardware=false softwareOnly=true` in the table). The device has no usable hardware decoder for this.
- Fallback: `H.264 decoder subsystem: OpenH264`, after an ERROR line from `com.freerdp.codec` naming the
  MediaCodec call that failed.
- If neither subsystem line appears during a session, the server did not send H.264 (for example it chose
  RemoteFX Progressive).

**Session audio** (measured on a device on 2026-11-24, no source change)

Sound takes this path, all of it upstream code that the package 1.3 flag turned on, unedited: the rdpsnd
dynamic channel, then the wave format the server picks from those the client accepted, then for AAC
`libfreerdp/codec/dsp_mediacodec.c` (Android's software decoder `c2.android.aac.decoder`, 16-bit PCM out),
then `channels/rdpsnd/client/aaudio/rdpsnd_aaudio.c` (an AAudio stream at the format's rate and channels).

- A Windows 11 host offers eight AAC formats (44.1 kHz stereo, 192 down to 16 kbit/s), then PCM, ADPCM and
  A-law. The client accepts the AAC formats (decoded) and PCM (played directly); Windows picked AAC at
  96 kbit/s, where PCM would be 1411 kbit/s. Its AAC formats carry no extra data, so the decoder is
  configured with an AudioSpecificConfig the client builds (AAC-LC).
- Each wave is one AAC frame (about 279 bytes) and decodes to 1024 frames of PCM. The first two waves
  return nothing while the decoder starts.
- Windows 11 sent no volume PDU, not even when the session's volume slider moved: it scales the sound on
  the host. The client's software volume (`rdpsnd_aaudio_apply_volume`) stayed at full, and the PCM reached
  AAudio exactly as decoded, with no frames dropped.
- Level: music peaked at 22276 of 32768 (-3.4 dBFS).

**If a session is silent or very quiet, check the host first.** The case that was measured: music players
in the session could not be heard while Windows' own sounds could. The client was decoding digital silence
(peak 0 to 2 of 32768) for as long as the music played, and Windows' own sounds in the same stream at
-9 dBFS, so the host was sending silence for those programs. It was seen after a game-streaming server had
been used on the host, and restarting the host cured it with the same client build. The quick test: if the
sample sound of the session's volume slider is heard but a media player is not, the fault is on the host.
The diagnostics that measured this (formats, volume values, and peak and RMS of the PCM before and after
volume scaling every two seconds, in logcat) are the first commit of pull request 8 in this repository,
reverted by the second: cherry-pick it onto a branch to measure again.

**Hard-coded identifiers checked at 3.33.1, 3.34.1 and 3.35.0** (repeat this check after each merge, step 5 below): the only
two that collided were the clipboard authority (above) and the application ID. Left alone on purpose:
`android:taskAffinity="com.freerdp.session"` (tasks are not shared between apps with different UIDs),
the notification channel ID `rdp_print` (per app), and the activity and service class names (namespace, not
identity). There are no `sharedUserId`, account types or custom permissions.

Both apps still offer to open `.rdp` files and `rdp://` and `freerdp://` links; Android shows a chooser.

**Certificate checking** (package 1.6)

Certificates are trusted on first use. The first connection to a host shows the certificate (subject,
issuer, SHA-256 fingerprint) and asks; later connections are silent; a changed certificate shows a warning
with the trusted and the presented certificate and asks again. A certificate whose name does not match the
host (normal for a self-signed certificate reached by IP address or another name) gets the same prompt, with
a note.

- `freeRDPCore/.../captantan/CertificatePrompt.java` (new): the dialogs behind FreeRDP's
  `VerifyCertificateEx` and `VerifyChangedCertificateEx`. Trust returns 1 (store), "Only this time" 2 (this
  session only), Cancel or Back 0 (reject). Answers are remembered for the session by host, port and
  fingerprint.
- `freeRDPCore/.../captantan/BlockingPrompts.java` (new): shows a dialog that the session's native thread
  waits on (inside a FreeRDP callback), and `close()`, which answers every waiting dialog with its fallback
  (reject, cancel). All three such dialogs use it. Since package 2.1 it belongs to the session, not to a
  window (see "Sessions outlive their window" below).
- `freeRDPCore/.../captantan/SessionPrompts.java` (new): the credentials prompt and the "experimental
  feature" notice, moved off `SessionDialogs.promptCredentials` / `showExperimentalBlocked` (left in place,
  unused), whose bare `wait()` nothing woke once the window was gone. Back now cancels the credentials prompt.
- `freeRDPCore/.../captantan/NativeSessionThreads.java` (new): an instance whose native session thread still
  runs (for example waiting in the prompt) is not freed under it; the connection is aborted and the instance
  freed once the thread's last callback (`OnConnectionFailure` or `OnDisconnected`) has arrived.
- `freeRDPCore/.../captantan/CertificateStore.java` (new): where FreeRDP keeps accepted certificates, and
  clearing them.
- `freeRDPCore/src/main/res/values/captantan_strings.xml` (new): the prompts' strings (English only).
- `LibFreeRDP.java` (edited): `/cert:ignore` is no longer passed; `NativeSessionThreads` hooks in `connect`,
  `freeInstance`, `OnConnectionFailure` and `OnDisconnected`.
- `SessionActivity.java`: no longer edited for this. Since package 2.1 the certificate, credentials and
  experimental-feature callbacks arrive in `captantan/SessionHost.java`, which calls `CertificatePrompt`
  and `SessionPrompts`; the activity's own versions of those callbacks are upstream's text again and are
  never called.
- `ApplicationSettingsActivity.java` (edited): "Clear certificate cache" calls `CertificateStore.clear`.
  Upstream deleted `files/.freerdp`, FreeRDP 2's directory, which FreeRDP 3 no longer uses.
- `freeRDPCore/src/main/res/xml/settings_app_security.xml` (edited): "Accept all certificates" removed. It
  returned 0, which FreeRDP reads as reject, so with it on every connection failed; making it work would
  mean `/cert:ignore` again. Its strings and `getAcceptAllCertificates()` are left in place, unused.
- **Where accepted certificates are stored:** `files/.config/freerdp/server/<host>_<port>.pem` in the app's
  private storage. The native library sets `HOME` to the files directory, and FreeRDP's config directory is
  `$HOME/.config/freerdp`. The store is keyed by the host name or address of the bookmark and the port, so
  reaching one machine by two names gives two entries.

**Sessions outlive their window** (package 2.1)

A session belongs to the process. A session window (`SessionActivity`) is a viewer: it attaches to one live
session and lets go of it without ending it. Only an explicit disconnect, the server or a failure ends a
session. Two rules: a session is shown in at most one window, and a window shows one session.

- `freeRDPCore/.../captantan/SessionHost.java` (new): one per session. It is the session's
  `LibFreeRDP.UIEventListener` for the session's whole life (in place of the activity), owns the bitmap
  (made again on every size change), the last pointer shape and the session's prompts, and passes drawing,
  pointer, clipboard, remote-app and state events to the window that shows it, if one does. Its class
  comment says which call runs on which thread.
- `freeRDPCore/.../captantan/SessionRegistry.java` (new): every live session, the window with input focus,
  the reconnect gate, and the worker thread that frees native instances (so the UI thread never waits for
  a session thread). This is the API the session switcher (2.2) and the notification (2.3) are built on.
- `freeRDPCore/.../captantan/SessionWindow.java` (new): one per `SessionActivity`. Attach, detach, the
  launch rules, what Back does. Its class comment has the state machine.
- `BlockingPrompts.java`, `CertificatePrompt.java`, `SessionPrompts.java` (ours, changed): the prompts are
  the session's. They are shown in whichever window shows the session and move with it. While no window
  shows the session an open question waits without a dialog; after five minutes without a window
  (`BlockingPrompts.UNATTENDED_TIMEOUT_MS`) it is answered with reject or cancel, which ends that
  connection attempt. `SessionHost.needsAttention()` says that a session is waiting like this. Since package 2.3 an
  alert asks for the answer (see "Sessions in the background").
- **Launching.** `SessionActivity` is `launchMode="singleTop"` and no longer `documentLaunchMode="always"`
  (`freeRDPCore/src/main/AndroidManifest.xml`), and every launch inside the app uses
  `SessionWindow.LAUNCH_FLAGS` (`FLAG_ACTIVITY_NEW_TASK`): `ExternalDisplayManager.java` (was `NEW_TASK |
  MULTIPLE_TASK`) and `SessionRequestHandlerActivity.java` (was a launch for a result, which put the
  session into the caller's task). So there is one session window: a launch while it exists reaches it
  through `onNewIntent`, and it lets go of the session it shows and shows what was asked for. A launch
  whose bookmark, host name or `freerdp://` link already has a live session is shown that session instead
  of a second connection. A second window is only made on purpose (package 2.2 adds
  `FLAG_ACTIVITY_NEW_DOCUMENT | FLAG_ACTIVITY_MULTIPLE_TASK`; `SessionWindow.EXTRA_SESSION` names the
  session to show). A `freerdp://` link opened by another app without `FLAG_ACTIVITY_NEW_TASK` still gets
  a window in that app's task, as before.
- **Back** in a session window (after upstream's own uses of it: hide the keyboards, Alt+F4 if that setting
  is on) asks: "Leave running" (the window closes, the connection list comes to the front, the session
  goes on), "Disconnect", or Cancel. Upstream's "press back again to disconnect" is no longer reached.
  A long press on a hardware Back key still disconnects (upstream, `SessionInputManager`).
- **Closing a window** (Back and "Leave running", swiping it out of Recents, the system destroying it)
  detaches. To come back, open the same bookmark again, or the session from the switcher (package 2.2). A
  window whose session ends closes, as upstream.
- **A session that no window shows** keeps running in full. What that means, so that the switcher (2.2)
  and the notification (2.3) can be built knowing it:
  - Its redirections stay on in the client: the sound channel keeps playing and a redirected
    microphone or camera stays open to the remote side. Nothing in the Java layer can pause a channel,
    so 2.1 does not stop them; it says so. The Back question carries a warning for a session that
    redirects the microphone or camera, the `detach` log line says it, and the 2.3 notification names
    such a session. Not covered by a warning: a window that is closed some other way (Recents, a launch
    that reuses it).
  - **Correction (package 2.3, measured):** that holds only while the app is visible or the keep-alive
    service of 2.3 runs. With no activity visible and no foreground service, Android 17 cuts the app
    off about five seconds after it leaves the screen: the microphone is silenced and the app's TCP
    connections are closed, so every session drops and its reconnect waits until the app is visible
    again (this was the "drops after about ten seconds hidden" of the 2.2 run). Sound would be silenced
    too (Android 17's background audio rule). Since 2.3 the service runs whenever a session is live, so
    a session shown nowhere keeps its connection, sound and microphone. See "Sessions in the
    background".
  - If it fails or the server ends it, it is dropped from the registry. Since 2.3 an alert says so when
    no visible window showed it (a toast, as before, while the app is visible and notifications are
    off).
  - A change of the remote clipboard is dropped and not replayed on attach (replaying could overwrite
    something copied on the device since). On attach the device's clipboard is sent to the session, as
    on every focus gain (since 3.34.1 only if the connection's "Redirect Clipboard" is on, and through
    a new clipboard proxy when the window showed another session: see "Upstream 3.34.1 merged"). Since
    3.34.2 a formatted (HTML) clip takes the same path both ways (see "Upstream 3.34.2 merged").
  - It is ended by the screen-off timer like every other session. That timer now also ends sessions
    that are still connecting; upstream's only disconnected connected ones.
- **A late launch is dropped.** A bookmark is loaded off the UI thread. If its window was closed or given
  another launch before it arrives, `SessionWindow.start` frees the native instance instead of
  connecting (`launch dropped before it connected` in the log).
- **Disconnecting during a connect.** In the first moments of a connect the native abort can be lost
  (`freerdp_connect_begin` resets the abort event; upstream's behaviour). The session then ends when the
  connect attempt does (for a host that does not answer, the TCP timeout) or right after it connects.
  It stays in the registry as `CONNECTING` until then.
- **Focus.** Keys caught outside the view system (`KeyboardAccessibilityService.java`, two lines) go to
  `SessionRegistry.getFocusedActivity()`: the session window whose window has input focus
  (`onWindowFocusChanged`), not the one that was resumed last. `SessionActivity.activeSession` is gone.
  While a dialog of ours has focus (credentials, certificate, the Back question) no session window has
  it, so a physical keyboard types into the dialog.
- **Held keys** (with package 5.1). When a window lets go of a session that goes on (a switch, "Leave
  running", the window closing), the keys a physical keyboard holds down on it are released there first:
  `SessionInputManager.releasePhysicalKeys` (edited, one small method) calls
  `PhysicalKeyboard.releaseAll`, then `cancelPendingEvents` makes `PhysicalKeyboard` forget them. So a
  `PhysicalKeyboard` never holds keys for a session its window does not show, and nothing is sent to an
  instance after its window let go of it. Usually the release has already happened, because the window
  lost focus first.
- **Painting.** The bitmap is kept current whether or not a window shows the session, because the native
  frame can only be read safely on the session thread (`SessionHost`'s class comment). A session with no
  window, or whose window is not visible, posts nothing to the UI thread and invalidates nothing.
- **Reconnect gate.** Upstream held a dropped session's automatic reconnect while its activity was
  stopped (`LibFreeRDP.setForeground`). The rule is now the app's: every session may reconnect while any
  activity of the app is visible (`SessionRegistry`, through `ActivityLifecycleCallbacks`), or, since
  package 2.3, while the keep-alive service runs.
- **Freeing.** A native instance is freed after its session thread's last callback, after the window has
  stopped sending input to it, on the registry's worker thread. `NativeSessionThreads` (1.6) still guards
  `LibFreeRDP.freeInstance`.
- `GlobalApp.java` (edited, two places): `SessionRegistry.init(this)` in `onCreate`; the screen-off timer
  (`DisconnectTask`) calls `SessionRegistry.disconnectAll`. Closing a window no longer cancels that timer.
- `SessionActivity.java` (edited): the hooks, each one line or a few and marked: the `window` field and
  its construction in `onCreate`; `window.onFocusChanged` in `onWindowFocusChanged`; `window.onStart` /
  `onStop` in place of the two `setForeground` calls; no `activeSession` (field, `onResume`, `onPause`);
  `window.onDestroy()` in place of the disconnect, the free and the timer cancel in `onDestroy`; a new
  `onNewIntent`; `window.attachExisting` at the top of `processIntent`; `window.start(session, title)` as
  the body of `connectWithTitle`; no `setUIEventListener(this)` in `bindSession`; `window.onBack()` in
  `handleBackPressed`; a null check in `onConfigurationChanged` (replaced in package 3.2 by `window.onConfigurationChanged`); and at the end of the class
  `windowPorts`, through which `SessionWindow` sets the activity's `session` field and calls upstream's
  own `onSessionConnected`, `onSessionFailed` and `onSessionDisconnected`.
- **What stayed in `SessionActivity`:** the views, input, toolbar, insets, system bars, permissions, the
  bookmark loading and `connect()` up to the creation of the native instance, `bindSession()`, the three
  `onSession...` reactions, and the `LibFreeRDP.UIEventListener` methods. Of those, the pointer, clipboard,
  `OnReconnecting` and `OnRail*` methods are still used (the host passes them on, on the UI thread). The
  other eight (`OnSettingsChanged`, `OnGraphicsUpdate`, `OnGraphicsResize`, the two `OnAuthenticate`, the
  two certificate calls, `OnExperimentalFeature`) are never called; they are upstream's text, kept so that
  merges stay clean. `ConnectThread`, `PARAM_INSTANCE`, the `SessionViewModel` connection state and
  upstream's double-Back block are likewise still there and unused.
- `res/values/captantan_strings.xml`: the Back question's strings (English only).
- **Remote-app (RAIL) mode** works for a session that stays in one window. The overlay windows live in
  the window (`RailWindowManager`), so a remote-app session that is detached and attached again shows
  each remote window only after the server next updates it.
- **Log.** `adb logcat -s captantan.session` shows, at INFO: `window open`, `session start`, `attach`,
  `session size`, `session connected`, `focus`, `detach`, `disconnect asked`, `session end`,
  `session gone`, `window closed`, `prompt:` lines and the reconnect gate, each naming the session
  (`s<n> "<title>"`) and the window (`w<n>`).

**Session switcher, in-window switch, open in new window** (package 2.2)

Built on the session model of 2.1: a session belongs to the process, a window shows one session, a session
is shown in at most one window.

- `freeRDPCore/.../captantan/SessionSwitcher.java` (new): the switcher, a Material bottom sheet
  (`BottomSheetDialog`) over the window it was opened from. It lists every live session: title, host, state
  (connecting, connected, ending), where it is shown ("in this window", "in another window", "in no
  window"), and a thumbnail. A session that waits for an answer while no window shows it gets the error
  container colours and "Waiting for your answer: open it". A tap on a session: switch this window to it;
  if another window shows it, that window comes to the front instead; from the connection list, show it
  (its window to the front, or where the setting says). Per session: "Open in new window" (only for a
  session that no window shows; one that a window shows is reached by bringing that window to the front)
  and "Disconnect" (asks first). At the bottom: "Connection list" and "New connection" (the list with its
  search field open, where a host name is typed for a quick connect; since 8.1 both show the window's
  own page, the list in that window). `SessionSwitcher.open(SessionWindow)`
  is the one public way to open it for a window (a key combination would use it with
  `SessionRegistry.getFocusedWindow()`; package 5.3, key combinations, was dropped by the owner on 2026-11-26);
  `openFromList(Activity)` opened it over upstream's list (removed in 8.3: the list is a window's
  page since 8.1).
  - **Why a bottom sheet** on both devices: on a folded phone it is at the thumb and leaves the session
    visible above it; on a wide window Material caps a bottom sheet at 640 dp and centres it. A side sheet
    is Material's form for wide windows, but it fills a phone's width, and a desktop window can be phone
    sized. It opens fully expanded and scrolls when the window is short.
  - **Thumbnails** are made when the sheet opens and when a session connects, with
    `SessionHost.makeThumbnail` on a worker thread, longer edge 112 dp, and dropped when it closes. No full
    frame is kept.
- `freeRDPCore/.../captantan/SessionLauncher.java` (new): every launch of a session window from inside the
  app. A launch for a connection whose session a window shows brings that window to the front
  (`ActivityManager.AppTask.moveToFront`); otherwise the setting decides between the session window
  (`SessionWindow.LAUNCH_FLAGS`, re-points the session window used last) and a new window
  (`NEW_WINDOW_FLAGS`: `NEW_TASK | NEW_DOCUMENT | MULTIPLE_TASK | LAUNCH_ADJACENT`, a new document task with
  its own Recents entry, put beside the current one where the system honours "adjacent"). Launched from a
  session window it also carries `FLAG_ACTIVITY_PREVIOUS_IS_TOP`: the session activity is singleTop, and
  Android otherwise delivers the launch to the session window on top, even with `MULTIPLE_TASK`
  (`ActivityStarter.deliverToCurrentTopIfNeeded`; seen on a device, where "open in new window" only
  re-pointed the window). The launch
  carries the session's token (`SessionWindow.EXTRA_SESSION`) and its connection reference or link
  (`intentFor`).
- **The setting** "Open new connections" (Settings, User interface; key `captantan_new_connection_window`):
  "In a new window in desktop windowing, else in the session window" (`desktop`, the default until
  6.1b), "In the session window" (`this_window`, the default since 6.1b, see "Session tabs"), "In a new
  window" (`new_window`). So a phone gets one window that switches. **Desktop windowing** is detected per launch from the launching activity: Android's desktop
  windowing and DeX run apps in freeform windows (also when maximised), which the activity's
  configuration prints as `mWindowingMode=freeform` (Android has no public call for it); older DeX also
  has `Configuration.semDesktopModeEnabled`, read by reflection where it exists. Split screen is not
  desktop windowing.
- **How windows are keyed.** A window is not keyed by its connection: it shows what it was last pointed at.
  Its activity's intent always names the session it shows (set in `SessionWindow.show`) and is kept in the
  activity's saved state (`SessionWindow.onSaveInstanceState`, restored in its constructor). So a window
  that the system recreates (a configuration change outside `configChanges`, a restore from Recents after
  the process died) shows the session it showed last: it attaches if the session lives, and connects the
  same connection again if the process had died. A new window is a document task, removed from Recents
  when it closes (`autoRemoveFromRecents`); a plain launch reaches the most recently used session window.
  On a phone without desktop windowing, "Open in new window" opens a second task. On the Android 17
  foldable it was measured on (folded), the system honoured `LAUNCH_ADJACENT` and put the new window in
  split screen beside the one it was opened from; dragging the divider to an edge makes either full
  screen, and each is its own entry in Recents. Back in either asks the 2.1 question as usual (since
  8.1 Back shows the window's page, without a question).
- `freeRDPCore/.../captantan/HomeSessions.java` (new): the connection list (since 8.1 the session
  window's page, `ConnectionPage`; HomeActivity only forwards, `HomeSessions.forward`). A row whose connection has a
  live session is marked: its icon in the primary colour (error colour while it waits for an answer) and its
  second line "Connected · host" (or Connecting, Ending, waiting). While any session is live an extended
  floating action button at the bottom ("2 sessions", "A session needs your answer" in the error container
  colours) opens the switcher, which also lists sessions that have no row (quick connect, links). A tap on a
  marked row returns to its session (through `SessionLauncher.launch`). It also opened the search field for
  "New connection" (`SessionLauncher.EXTRA_NEW_CONNECTION`). Package 8.3 removed that part, its frame and
  the hook below with it (unreached since 8.1): `HomeSessions` is `forward` and `mark` only.
- `SessionWindow.java` (ours, changed): `switchTo(host, askedFrom)` (the in-window switch, no reconnect;
  brings the other window to the front if one shows the target); `leaveFor` no longer takes a session from
  the window that shows it: a launch that only names such a session (the list, a shortcut, a notification)
  brings that window to the front and leaves this one as it was; the constructor takes the saved state and
  wires the toolbar button; `onSaveInstanceState`; a switcher open over a window closes with it.
- `SessionHost.java` (ours, changed): `isEnding()` (disconnect asked, the session not yet gone: shown as
  "Ending" and offered nothing), and `disconnect` tells the registry's listeners. `SessionRegistry` is
  unchanged.
- **Held keys and focus through a switch.** The sheet is a dialog: opening it takes input focus from the
  session window, which releases what a physical keyboard holds down on the session (5.1). The switch then
  runs `SessionWindow.show`, whose `unbind` releases again and cuts the window's input off from the old
  instance before the new one is bound (2.1); when the sheet closes, focus returns to the window and the
  log's `focus:` line names the new session. The switch also hides the on-screen keyboard (`unbind` calls
  `hideKeyboards`). The sheet is dismissed before the switch, so a prompt the new session has open is shown
  on top in the window.
- **Log** (tag `captantan.session`, INFO): `switcher open in <window|the connection list>`,
  `switch: w<n> s<a> -> s<b> (..., no reconnect)`, `open in new window: s<n> (asked from ...)`,
  `bring to front: w<n> (s<n>, task <id>), asked from ...`, `launch from <activity>: ... opens in a new
  window|the session window (setting ..., desktop windowing yes|no)`, `launch: s<n> is live, shown in
  w<n> (was in w<m>)`, `window open: w<n> (recreated)`.
- Upstream files edited (each marked):
  - `res/layout/floating_toolbar.xml`: one `ImageButton` (`captantan_floating_toolbar_sessions`), styled like
    its siblings (their hard-coded white tint). `FloatingToolbar.java` is not edited: it makes every button in
    the layout draggable, and `SessionWindow` sets the click. Milestone 4 replaces the bar.
  - `SessionActivity.java`: the `SessionWindow` constructor gets `savedInstanceState`; a new
    `onSaveInstanceState` calls `window.onSaveInstanceState`.
  - `HomeActivity.java`: one line in `onCreate`, `HomeSessions.attach(this, binding.getRoot())` (removed in
    8.3, unreached since 8.1; only 8.1's `HomeSessions.forward` stays).
  - `BookmarkListAdapter.java`: one line at the end of `onBindViewHolder`, `HomeSessions.mark(holder.itemView,
    refStr)`.
  - `ExternalDisplayManager.java`, `SessionRequestHandlerActivity.java`: the session launch is
    `SessionLauncher.launch(...)` (was the 2.1 `LAUNCH_FLAGS` and `startActivity`).
  - `res/xml/settings_app_ui.xml`: the setting's `ListPreference`, after the theme.
- New resources: `res/layout/captantan_session_switcher{,_item}.xml`, `res/drawable/captantan_ic_{sessions,
  open_in_new_window,disconnect}.xml` (the last two are Material icons, Apache-2.0),
  `res/values/captantan_{dimens,ids}.xml`, strings in `captantan_strings.xml` (English only).
- **Measured on a device** (Android 17 foldable, folded, test build of pull request 12, 2026-11-24, three
  bookmarks): two sessions live, switched ten times in one window (`switch:` lines, each a
  detach and an attach of a connected session, no `session start`, no reconnect); one session task (and
  the list's) with two sessions, two after "Open in new window" from the session window and from the
  list; "bring to front" from the list (tap on a row whose session a window shows) and from the switcher
  of the other window, with focus following; in split screen focus followed the half that was tapped;
  disconnect from the switcher (in the other window and in the list) ended only that session and closed
  only its window; "New connection" brought the list to the front and a third connection was made with
  the other session live; launches from the list with the default setting went to the session window,
  and the session it showed went on. No crash. Not exercised: a physical keyboard (held keys through a
  switch), a prompt following a switch, a session waiting for an answer while shown nowhere, quick
  connect and link sessions in the switcher, a window recreated or restored after process death, the
  settings "In a new window" and "In the session window", desktop windowing and DeX (the tablet).
  Seen and left for 2.3: with the app hidden for about ten seconds or more, every session's connection
  dropped and reconnected when the app came back; two or three seconds hidden did not. (2.3 measured
  the cause, Android closing a background app's TCP connections, and keeps the app out of the
  background while a session is live.)
- Not in this package: the notification (2.3), the fork's session bar (4.1), resizing a session to the
  window it attaches to (milestone 3), key combinations (5.3, since dropped by the owner on 2026-11-26), window titles and bounds (6.1), restyling the
  list rows beyond the marking (7.2b).
- **A launch that names nothing** (fixed 2026-11-27, after a crash on the tablet in desktop windowing): an
  intent with no link, no connection reference and no session token reached the session window's
  `onNewIntent` when the window was brought back; `leaveFor` let go of the shown session and upstream's
  `processIntent` dereferenced the missing extras (`NullPointerException` at `bundle.containsKey`). Now
  `leaveFor` returns false for such an intent: the window keeps what it shows, its intent is set back to
  the shown session's, and the log says `launch names no session, ignored in w<n> (keeps s<n>): action
  ..., categories ..., flags ..., component ..., extras [...], from <package>` (keys and the sender only,
  no values). A launch that names a link, a connection reference, a session token or upstream's
  `instance` goes on as before. `SessionActivity.processIntent` also takes a missing extras bundle as an
  empty one (one marked line): the activity is exported, and an empty intent at its start now closes it
  instead of crashing.
  - **Measured on the tablet** (desktop windowing, API 37, test build of pull request 37, 2026-11-27):
    bringing the session window back from the taskbar, from Recents and with the launcher icon sent the
    session window no intent at all (the taskbar and Recents move the task to the front; the launcher icon
    starts the connection list, `MAIN`/`LAUNCHER`), so the intent of the crash did not come back that way.
    The crash's intent (the session window's component, `FLAG_ACTIVITY_NEW_TASK`, no extras: probably a
    launcher starting the task again from its base intent, which the system hands to launchers without
    extras) was sent with `adb shell am start -n
    dev.captantan.freerdp.debug/com.freerdp.freerdpcore.presentation.SessionActivity`: with a session shown
    it reached `onNewIntent`, the window kept the session (the `ignored` line, same process, no reconnect);
    with no session window open, a window opened and closed within a second, no crash. A launch from the
    list afterwards opened the session window and connected as before.
**Sessions in the background** (package 2.3)

A foreground service runs exactly while at least one session is live (connecting, connected or waiting
for an answer), and its notification lists the sessions (decision D8: shown while a session is
connected, gone when the last one ends, as Microsoft's Windows App does). Without it Android may freeze
or kill the process once no activity is visible, and on Android 17 an app that targets API 37 cannot
play sound or use the microphone or camera with no visible activity unless a foreground service that was
started while the app was visible is running.

- `freeRDPCore/.../captantan/SessionKeeper.java` (new): the one `SessionRegistry` listener, set up by one
  line in `GlobalApp.onCreate`. It asks for the service when the first session is started (always from a
  visible session window, which Android requires of a foreground service start), the service stops when
  the list is empty, and it raises the alerts below. It also asks for the notification permission once
  per installation, at the first connect, with a one-line reason (a toast) in front of Android's dialog.
- `freeRDPCore/.../captantan/SessionKeepAliveService.java` (new): the service. Type `specialUse` (no other
  type describes a remote desktop session; see the platform rules below), plus `microphone` and `camera`
  while a live session redirects them and the app holds `RECORD_AUDIO` or `CAMERA`; `startForeground` is
  called again when that set changes. Not sticky: the sessions die with the process, so a restarted
  service would have nothing to keep. The notification's Disconnect buttons come back to it.
- `freeRDPCore/.../captantan/SessionNotifications.java` (new): two channels of their own.
  "Running sessions" (`captantan_sessions`, low importance: silent, no heads-up, no badge) carries the
  ongoing notification: one session shows its title and state (Connecting, Connected, Waiting for your
  answer) and a Disconnect button; two show "2 sessions running", a line per session, and
  "Disconnect <title>" for each plus "Disconnect all"; three or more only "Disconnect all" (a
  notification has room for three buttons). A session that redirects the microphone or camera is named
  in it. On the lock screen only the count shows. "Session alerts" (`captantan_session_events`, high
  importance: sound and heads-up) carries the alerts.
- `freeRDPCore/.../captantan/SessionOpenActivity.java` (new): where a tap goes. No UI
  (`Theme.NoDisplay`, finishes in `onCreate`, its own empty task affinity, not in Recents). It looks the
  session up at the moment of the tap: live, `SessionLauncher.show` (package 2.2) brings the window that
  shows it to the front or opens it where the new-connection setting says; gone or ending, the connection
  list opens (`SessionLauncher.showConnectionList`). So a notification never starts a connection by
  itself, and the PendingIntents carry only a session token. A tap on the ongoing notification opens the
  session that was last on screen, else the newest. A session that is ending reads "Ending" (2.2's
  `captantan_state_ending`) and has no Disconnect button.
- **Alerts.** A session that waits for an answer (certificate, login) that is not on screen, because no
  window shows it or its window is not visible, raises "<title> needs an answer"; a tap shows the session
  and with it the question. When no window shows it, 2.1 rejects the question after five minutes
  (`BlockingPrompts.UNATTENDED_TIMEOUT_MS`, unchanged) and the alert says so and times out with it. A
  question waiting in a window that is not visible has no timeout (it was not 2.1's case either); the
  server usually gives up first. A session that failed or was ended by the server (the two look the same
  from Java) while no visible window showed it leaves "<title>: the session has ended". A session that a
  visible window shows says it itself, as upstream did; an ending that was asked for or explained
  (disconnect, rejected certificate, cancelled login, the screen-off timer) raises nothing.
- **Without the notification permission** the sessions stay alive all the same: the service runs in the
  foreground (measured, below). The documentation says Android then lists the app in its Task Manager
  (the active apps at the foot of the quick settings, where "Stop" ends the whole app with every
  session); the test phone showed no such entry. Nothing is in the notification shade, so the alerts are not seen; while the app is
  visible a toast stands in for them (2.1's "<title>: the session has ended", and "<title> needs an
  answer"). Upstream already asks for the permission when the connection list opens (`HomeActivity`,
  unedited); the fork's own ask comes once, at the first connect, if it is still missing. Android does
  not bring a foreground service's notification back by itself once it is gone from the shade
  (notifications refused or switched off and allowed again, or the notification swiped away): whenever
  an activity of the app starts, the service posts it again if it is missing, and it is posted again
  at every change it shows anyway.
- **Look.** The notifications are the system's Material ones, with the system's colours: the app sets no
  accent (the theme's `colorPrimary`, resolved in the service, came out black on the test phone).
- **Reconnects.** Upstream held a dropped session's automatic reconnect while the app was not visible
  (`LibFreeRDP.setForeground`). With the service running they are allowed in the background too
  (`SessionRegistry.setKeptAlive`, new); upstream's retry limit (`AutoReconnectMaxRetries`) still ends
  the attempts.
- **The screen-off timer** ("Close idle connections" under Settings, Power saving) is unchanged and still
  ends every session when it fires. Its default is off: nothing stores a default and
  `getDisconnectTimeout` reads 0 when it is unset, but the setting showed 5. `settings_app_power.xml`
  (edited, one attribute) now shows 0. A value a user typed in stays. With sessions meant to outlive the
  screen, off is the right default; set it to end sessions on purpose.
- **What a session that is not shown still costs:** its connection, its sound, and the decoding of every
  frame (H.264 or RemoteFX) and the copy into its bitmap on the session thread; only painting stops
  (2.1). Suspending decoding needs native help (3.1 or later).
- **Nothing else drops a session in the background:** the client has no Wi-Fi, battery or connectivity
  handling of its own (`ACCESS_WIFI_STATE` is declared and unused); the reconnect gate was the only
  foreground/background rule.
- **Manifest** (`aFreeRDP/src/main/AndroidManifest.xml`, edited, kept out of the core manifest):
  `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `FOREGROUND_SERVICE_MICROPHONE`,
  `FOREGROUND_SERVICE_CAMERA`; the service (not exported, `foregroundServiceType=
  "specialUse|microphone|camera"`, with the `android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE` property that
  explains the special use); `SessionOpenActivity`. `RECORD_AUDIO`, `CAMERA` and `POST_NOTIFICATIONS`
  were already declared by the core manifest.
- Changed for it in 2.1's files (ours): `SessionHost` (`isWaitingForAnswer`, `isOnScreen` with a
  registry change when it flips, `getEndCause`, `wasOnScreenAtEnd`; the "session has ended" toast moved
  to `SessionKeeper`), `BlockingPrompts` (`isWaiting`), `SessionRegistry` (`setKeptAlive`). No existing
  signature changed.
- **Log.** `adb logcat -s captantan.background`, at INFO: `service: start asked`, `service start`,
  `notification: <n> sessions: <each session and its state> [types ...]` on every change of what the
  notification shows, `notification: Disconnect ...`, `notification tapped: ...`, `alert: ...` and
  `event: ...` for every alert, `service stop`, `notifications allowed / not allowed`, and at app start
  the reason the previous process ended (`previous process exit: reason <n>, ..., <description>`,
  `ApplicationExitInfo`; 10 is `REASON_USER_REQUESTED`, for example the Task Manager's Stop).
- **For measuring without the service:** `adb shell setprop log.tag.captantan.nokeepalive DEBUG` keeps
  the service from being started for sessions started from then on (`INFO` or a restart of the device
  undoes it). The alerts still work.

**Measured on a device on 2026-11-24** (the Android 17 phone, test build of this package, two bookmarks on
two Windows hosts, one with microphone redirection; logcat throughout, `dumpsys activity services`,
`dumpsys activity processes`, `dumpsys audio` and `dumpsys appops` at the steps):

- **The service runs exactly while a session is live.** It was in the foreground within 50 ms of each
  first session start (`isForeground=true foregroundId=2300001 types=0x40000080`, that is
  `specialUse|microphone` for the bookmark with the microphone, `specialUse` alone for the other) and
  gone, with its notification, within 20 ms of each last session's end (`dumpsys activity services`
  lists nothing). Fourteen starts and stops, no crash, no service left without a session.
- **Two sessions in the background.** Both left running, then about 16 minutes in other apps with the
  screen on, then 10.5 minutes with the screen off, then back: both still connected, no reconnect, no
  `session end`. The process stayed at foreground-service level (procState 4) and was never frozen.
  The 2.2 run's "every session drops after about ten seconds hidden" did not happen.
- **Disconnect from the notification** ended only that session; the notification went from two sessions
  to one (buttons from "Disconnect <each>" and "Disconnect all" to "Disconnect"). **Tapping** it brought
  back the window of the remaining session.
- **Needs an answer:** Home while the certificate question was up posted "<title> needs an answer" ("in
  a window that is not visible"); a tap brought the window back with the question, and the alert was
  removed as soon as the question was on screen. Done twice.
- **Ended:** a session the server ended (`tsdiscon` after a delay, the app in the background) left
  "<title>: the session has ended"; the service stopped with it, the alert stayed.
- **Notifications refused** (`pm revoke` of `POST_NOTIFICATIONS`, which also ended the app): at the next
  connect the fork asked once, with the toast. With the permission refused, a session hidden for 3 minutes
  46 seconds (another app in front) stayed connected; the service was in the foreground (procState 4) and
  nothing of the app was in the notification shade. No "active apps" entry was seen in the quick
  settings.
- **Microphone, with the service** (Voice Recorder recording on the remote side): the app hidden for
  33 seconds while recording. Throughout, procState 4 and `RECORD_AUDIO: mode=foreground`;
  `dumpsys audio`'s recording history shows the capture never silenced, the privacy indicator stayed on,
  and the remote recording has the sound from while the app was hidden.
- **Microphone, without the service** (the `captantan.nokeepalive` switch): 1 second after leaving the
  screen the process was at procState 15 (cached). 5 seconds after, within 30 ms of each other:
  audioserver `App op 27 missing, silencing record` (the capture went silent, the indicator off) and
  `Destroyed live tcp sockets for uids={<the app>}` (Android closed the app's connections; the session
  thread logged `Broken pipe`, `ERRCONNECT_CONNECT_TRANSPORT_FAILED`). The reconnect waited until the app
  was visible again (upstream's hold) and then connected. So without the service a detached session
  loses its connection, not only its microphone; with it, the capture of a detached session is live,
  visible (the notification names the session, Android's indicator is on) and can be ended from the
  notification. It is not stopped on detach.
- **Not exercised:** camera redirection (experimental, off), sound played while hidden (the Android 17
  silencing of background playback rests on the documentation and on the measured microphone and
  network behaviour), "Disconnect all" pressed, three or more sessions, the five-minute timeout of a
  question in no window (the alert's timeout), a question raised while the session was shown in no window
  at all (only "a window that is not visible" was exercised), reconnect after a network drop while hidden,
  the screen-off timer set to a value, the Task Manager's Stop, Android 14 to 16, and swiping the
  notification away.
- **After the merge with package 2.2** (second test build, same day): "Disconnect <title>" showed that
  session as "Ending" for about 0.1 s, then the notification listed the other session alone (and the
  service dropped the microphone type with the session that had it); a tap brought the remaining
  session's window to the front through `SessionLauncher` (`bring to front: w2 ... asked from
  SessionOpenActivity`). The "Running sessions" channel switched off and on in the system settings while
  a session ran: the notification went, and came back the moment the app was opened again (`notification:
  not in the shade although allowed; posting it again`). No accent colour any more (`color=0x00000000`).

**The platform rules this rests on** (checked against the Android documentation on 2026-11-24, for target
API 37 on Android 14 to 17):

- A foreground service needs a type from Android 14 on, each type its `FOREGROUND_SERVICE_<TYPE>`
  permission, and some a runtime permission granted before `startForeground` (`microphone`:
  `RECORD_AUDIO`; `camera`: `CAMERA`), else `SecurityException`
  ([service types](https://developer.android.com/develop/background-work/services/fgs/service-types),
  [changes](https://developer.android.com/develop/background-work/services/fgs/changes)). No type names a
  remote desktop session: `connectedDevice` is for external devices and needs device permissions,
  `dataSync` (data transfer) and `mediaProcessing` are limited to 6 hours a day from Android 15
  ([timeout](https://developer.android.com/develop/background-work/services/fgs/timeout)), `mediaPlayback`
  is for media and a session need not have sound. `specialUse` covers valid uses no other type covers, has
  no time limit and no runtime prerequisite, and wants the subtype property.
- Starting a foreground service from the background is refused from Android 12 on, except in listed
  cases; starting it while an activity is visible is allowed
  ([background start](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start)).
  A `microphone` or `camera` service cannot be created from the background from Android 14 on; it must
  be started while the app has a visible activity (same page). Types can be added later by calling
  `startForeground` again with all of them
  ([launch](https://developer.android.com/develop/background-work/services/fgs/launch)); whether that works
  from the background is not documented, so the service adds them when a session starts (the app is
  visible then) and falls back to `specialUse` alone, logged, if Android refuses.
- A service started while the app is visible has "while-in-use" capabilities: the microphone and camera
  while no activity is visible, and on Android 17, for an app that targets 37, also sound: background
  playback (AudioTrack, AAudio, OpenSL ES) is silenced without an error unless such a service runs
  ([Android 17 background audio](https://developer.android.com/about/versions/17/changes/bg-audio)).
  Without a foreground service a background app's microphone gets silence, not an error (Android 9 and
  later; [sharing audio input](https://developer.android.com/guide/topics/media/sharing-audio-input)).
- `POST_NOTIFICATIONS` is not needed to start a foreground service. Refused, the service runs and is
  listed in the Task Manager, not in the notification shade
  ([notification permission](https://developer.android.com/develop/ui/views/notifications/notification-permission)).
  The Task Manager's Stop (Android 13 and later) ends the whole app
  ([user stopping](https://developer.android.com/develop/background-work/services/fgs/handle-user-stopping)).
- From Android 14 an ongoing notification can be swiped away except on the lock screen
  ([Android 14 changes](https://developer.android.com/about/versions/14/behavior-changes-all)); the service
  goes on, and the notification is posted again at the next change or when the app is next opened.

**Per-connection settings and graphics mode** (package 1.4)

The fork's own per-connection settings, and the first of them: the graphics mode (decision D4). The
bookmark editor has a new entry, "RDP options", at the end of its "Settings" category.

- `freeRDPCore/.../captantan/ConnectionPrefs.java` (new): the store. One SharedPreferences file of its own
  (`captantan_connection_prefs`), keys `<bookmark id>/<setting>`. The bookmark ID is upstream's Room
  primary key (`BookmarkBase.getId()`, `MBMID/<id>` in a connection reference): set on insert, kept on
  every edit, never reused after a delete (`AUTOINCREMENT`). A session without a saved bookmark (quick
  connect, hostname search; ID -1) gets the defaults. Values equal to the default are not stored, so a
  changed default reaches every bookmark that never changed that setting; a missing, mistyped or unknown
  stored value reads as the default. Nothing goes into upstream's bookmark database.
- `freeRDPCore/.../captantan/GraphicsMode.java` (new): the modes and their `/gfx` arguments, and the
  `captantan.codec` INFO line `graphics mode <mode> (bookmark <id>): <argument>` at connect, followed by
  the H.264 decoder table again (`AvcDecoderLog.logNow()`, new; `logOnce()` at app start is unchanged).

  | Mode | Argument | What the GFX channel advertises |
  |---|---|---|
  | Best (default) | `/gfx:AVC444,AVC420,RFX,progressive` | caps 8, 8.1 with AVC420, 10 to 10.7 with AVC: the server may pick AVC444, AVC420 or another codec |
  | AVC420 | `/gfx:AVC420,RFX,progressive,mask:0x7fc` | caps 8 and 8.1 with AVC420 only: the 10.x caps cannot allow AVC420 without AVC444; `mask:0x7fc` filters them out (since 3.35.1 FreeRDP sends them with AVC disabled, 3.34.0 to 3.35.0 sent them with AVC on, 3.33.1 left them out itself) |
  | No H.264 | `/gfx:RFX,progressive` | caps 8, 8.1 without AVC420, 10 to 10.7 with AVC disabled |

  Once a codec is named in `/gfx:`, every codec not named is off (`parse_gfx_options` in
  `client/common/cmdline.c`); the caps are built in `rdpgfx_send_supported_caps`
  (`channels/rdpgfx/client/rdpgfx_main.c`).
- **How it combines with upstream's checkboxes:** the mode is used only where upstream sent
  `/gfx:AVC444,AVC420,RFX,progressive`, that is with "GFX" and "H264" both on under Performance and
  `LibFreeRDP.hasH264Support()` true. With GFX off nothing is sent; with H264 off (or no decoder) upstream's
  bare `/gfx` is sent. The checkboxes are unchanged and win. `freerdp://` links do not use bookmarks or the
  setting: their arguments come from the link, and without a `gfx`/`rfx` parameter FreeRDP's own default
  applies (GFX with AVC444, AVC420 and RemoteFX, as Best).
- `freeRDPCore/.../captantan/ConnectionOptions.java` (new): the editor entry and the draft the options are
  edited in, a ViewModel of the editor activity. It is filled from the store when the editor has loaded its
  bookmark and written under the bookmark's ID when upstream's `BookmarkViewModel` reports the bookmark
  saved (for a new bookmark, the ID Room just gave it). A change makes the editor ask "save?" on Back;
  leaving without saving drops it, as it drops upstream's settings. So it works for a bookmark not yet saved.
- `freeRDPCore/.../captantan/ConnectionOptionsFragment.java` and `res/xml/captantan_connection_options.xml`
  (new): the screen, opened inside the editor like upstream's sub-screens. A preference's key is the
  `ConnectionPrefs` field it edits; it reads and writes the draft through a `PreferenceDataStore`.
- `res/values/captantan_strings.xml`: the screen's strings (English only).
- `LibFreeRDP.java` (edited, one line in `setConnectionInfo(Context, long, BookmarkBase)`): the hard-coded
  `/gfx:AVC444,AVC420,RFX,progressive` is `GraphicsMode.gfxArgument(context, bookmark)`.
- `BookmarkActivity.java` (edited, one line in `MainFragment.onCreatePreferences`):
  `ConnectionOptions.addTo(this)` adds the entry. `bookmark_settings.xml` is not edited.
- `HomeViewModel.java` (edited, one line in `deleteBookmark`): `ConnectionPrefs.forget` removes a deleted
  bookmark's settings. Deleting is the only path that removes a bookmark. Two create one: the editor,
  which writes the whole entry on the first save, and since 3.35.0 upstream's backup import, which first
  removes every entry whose ID no bookmark has (`ConnectionPrefs.keepOnly`). So a new bookmark never
  inherits an old entry even if the database were recreated and its IDs started again.

**Adding a per-connection setting (later packages).** In `ConnectionPrefs`: declare the field (an `EnumField`
of an enum implementing `ConnectionPrefs.Stored`, with permanent stored names, or an `IntField` with a range),
add it to `FIELDS` and add a getter. On the screen: add a preference to `captantan_connection_options.xml`
whose `android:key` is the field's key (a `ListPreference` for an enum, a `SeekBarPreference` for an int; a
new kind of preference needs its getter and setter in `ConnectionOptions.Draft.Store`). Callers read
`ConnectionPrefs.load(context, bookmark.getId()).getX()`. Nothing else changes; never rename a key.

**Material 3 theme** (package 7.2a)

The theme foundation: Material 3 Expressive, the newest Material iteration that is stable for Views
(Material Components for Android 1.14.0, the first stable release with the `Material3Expressive` themes;
it needs minSdk 23 and compileSdk 35 or later). Upstream's layouts are not restyled (that is 7.2b), and no
upstream theme or layout file is edited.

- `freeRDPCore/build.gradle` (edited, one line): `com.google.android.material:material:1.14.0`. It is in
  the library because fork code there uses `MaterialAlertDialogBuilder`; the app module gets it from there.
- `aFreeRDP/src/main/res/values/captantan_theme.xml` (new): `Base.Theme.Captantan` (the colours, parent
  `Theme.Material3Expressive.DayNight`, with the fallback scheme), `Theme.Captantan` (system bars) and
  `Theme.Main` with parent `Theme.Captantan`. `values-night/captantan_theme.xml` (new) repeats
  `Theme.Main`, `values-v31/captantan_theme.xml` (new) makes `Base.Theme.Captantan` the
  `Theme.Material3Expressive.DynamicColors.DayNight` theme, so Android 12 and later take the colours from
  the wallpaper (no `DynamicColors` call in `GlobalApp`). The app module's resources override the
  library's of the same name and configuration, so `freeRDPCore/src/main/res/values{,-night}/theme.xml`
  are left as they are but no longer used for `Theme.Main`; upstream's `Theme.Main.Session` (parent
  `Theme.Main`, no action bar) follows. Upstream's hard-coded white status bar with dark icons, its
  "temporary workaround" for the light theme, is gone: `captantan_bools.xml` (new, `values` and
  `values-night`) gives dark bar icons on the light theme and light ones on the dark theme, and on Android
  15 and later the window background, the same tone as the action bar, shows behind the status bar.
- The same files restyle two things every upstream screen shows, by theme attribute only:
  `Widget.Captantan.ActionBar` (the action bar on `colorSurface` without a shadow, a Material 3 top app
  bar at rest; Material's own action bar style uses the "scrolled" colour and AppCompat's shadow) and
  `ThemeOverlay.Captantan.Dialog.Alert` with `drawable/captantan_dialog_background.xml` (new): AppCompat
  alert dialogs, which upstream and the preference screens use, get Material 3's extra-large corners on
  `colorSurfaceContainerHigh`, like the `MaterialAlertDialogBuilder` ones.
- `aFreeRDP/src/main/res/values{,-night}/captantan_colors.xml` (new): the fallback scheme for Android 10
  and 11, generated from the seed `#3A6EA5` (steel blue) by `aFreeRDP/captantan-palette.py` (new), which
  implements Material's tonal palettes (`--check` compares its output for Material's baseline seed with
  Material's published palette). The error colours are Material's. To change the fallback, change `SEED`
  in the script, run it from anywhere, and commit both files.
- `captantan/CertificatePrompt.java`, `SessionPrompts.java` (ours): `MaterialAlertDialogBuilder`
  instead of `android.app.AlertDialog.Builder`, with the same buttons, answers, Back and touch-outside
  behaviour; `BlockingPrompts.java` takes `androidx.appcompat.app.AlertDialog` (only the type changed).
- `assets/captantan_notices.html`: Material Components, the AndroidX libraries it brings and Error Prone
  annotations; also the Kotlin standard library, kotlinx.coroutines and JetBrains annotations, which AndroidX
  had already brought into the APK unlisted.
- APK size: the release APK went from 26,379,782 to 30,758,687 bytes (+4.4 MB: Material's code and
  resources and the AndroidX libraries it needs, unshrunk because upstream's release build has
  `minifyEnabled false`). Native libraries are unchanged.

**Physical keyboard: real key down and key up** (package 5.1)

Upstream sends a key of a physical keyboard as an instant press and release when Android reports the key
down, wrapped in whichever modifiers Android reports, and ignores the key up. Nothing can be held: no
Ctrl+click, no Shift+click, no Alt+Tab cycling, no repeat on the remote side, and Ctrl, Shift and Alt alone
send nothing. The fork sends such a key as an RDP scan code: down when it goes down, up when it goes up,
Android's repeats as repeats, and the modifiers as the keys they are.

- `freeRDPCore/.../captantan/PhysicalKeyboard.java` (new): one per `SessionInputManager`. It is handed every
  key event of the session before `KeyboardMapper`, and answers "not ours" (upstream's path carries on),
  "handled", or "refused" (reported unhandled, so the key goes to whichever window has focus).
- `freeRDPCore/src/main/cpp/captantan_keyboard.c`, `.h` (new): the Linux key code to RDP scan code mapping,
  one event type for upstream's input queue (so the session thread sends it, in order with everything else)
  and the four natives of `PhysicalKeyboard`. The natives belong to that class, not to `LibFreeRDP`, and are
  found by name; `LibFreeRDP.java` and `android_freerdp.c` are not edited.
- `SessionInputManager.java` (edited): the field and its construction, the hook at the top of
  `onAndroidKeyEvent`, and `forget()` in `cancelPendingEvents` (the session failed or ended). That method
  is where the window's key events (`SessionActivity.onKeyDown`, `onKeyUp`) and the accessibility service's
  (`SessionActivity.handleKeyEvent`) meet, so one hook covers both.
- `android_event.c` (edited): an include, a case in `android_process_event` and one in
  `android_event_free`. `cpp/CMakeLists.txt` (edited): the two new files.
- `KeyboardAccessibilityService.java` (edited, one statement): where it turns a physical Escape that the
  device reports as Back into an Escape event, the new event keeps the device, scan code, flags and
  source, so it is still a physical key. Its repeat code is not edited (below).
- `KeyboardMapper.java`, `SessionActivity.java`, `LibFreeRDP.java`: not edited.

**Which key events take the new path.** `ACTION_DOWN` and `ACTION_UP` whose device is a real one (not
the virtual keyboard, device ID -1, which the on-screen keyboard, `adb shell input` and other injected
events use; not `InputDevice.isVirtual()`), whose source has the keyboard class and is not a game
controller, and that are not Android's own fallback events. The kind of connection does not matter: USB,
Bluetooth, a dock and a keyboard cover are the same, and a device need not be alphabetic (a numeric keypad
counts). Left to Android whatever the device: the keys `KeyEvent.isSystem()` names (volume, mute, media,
brightness, search, Home, Back, power, ...) except Menu, and app switch, all apps, assist, notification,
sleep and wake. Back with scan code 1 is Escape (some devices report Escape as Back). A key with no RDP
scan code stays on upstream's path.

**The scan code.** `KeyEvent.getScanCode()` is the Linux (evdev) key code, which names the key's position.
`captantan_keyboard.c` maps it as the Wayland client does: WinPR's evdev table
(`GetVirtualKeyCodeFromKeycode(..., WINPR_KEYCODE_TYPE_EVDEV)`), then
`GetVirtualScanCodeFromVirtualKeyCode(..., WINPR_KBD_TYPE_IBM_ENHANCED)`. The remote machine's layout then
decides the character, as with a desktop client. Twelve keys WinPR's table lacks or maps to a virtual key
without a scan code come from a table of ours first (`captantan_keyboard_override`): the Menu key
(`KEY_COMPOSE`), keypad `=`, the JIS keys (Yen, Henkan, Muhenkan, Katakana/Hiragana, Katakana, Hiragana,
Zenkaku/Hankaku, keypad comma) and the Korean ones (Hangul, Hanja). The ISO extra key, Ro (also the ABNT
`/`) and the ABNT keypad `.` come from WinPR. An event with no scan code, or one that has no RDP scan
code, falls back to the key its Android key code names on a US keyboard (`EVDEV_BY_KEYCODE`). For Ctrl,
Shift, Alt, Meta and Caps Lock, Android's key code wins over the position when the two disagree, so
Android's "modifier keys" setting is honoured. Pause is sent as its sequence
(`freerdp_input_send_keyboard_pause_event`) when it goes down, and as Break (an ordinary key) when a Ctrl
is held, as the X11 client does.

**Modifiers and lock keys.** Ctrl, Shift, Alt (the right one is AltGr on the remote side) and Meta, left
and right, are ordinary keys. Caps Lock, Num Lock and Scroll Lock are sent as keys too, and the lock
states Android reports are sent with the first physical key after the session's window gains focus
(`freerdp_input_send_focus_in_event`, what the other clients send on focus; Android has no call to read
the states without a key event) and again whenever Android's states differ from what the server was last
told (`freerdp_input_send_synchronize_event`). The server reads either as "all keys up", so the held
modifiers (physical and on-screen) are pressed again after it.

**What is down, and when it is released.** `PhysicalKeyboard` keeps, per session, each key it sent down
(device and key, to the scan code sent). A key up is sent only for a key in that table. Everything in it
is released on the server when the window loses focus (a dialog, a menu, another window, another app),
when the view leaves its window, when the window lets go of the session (package 2.1: `SessionWindow`
calls `SessionInputManager.releasePhysicalKeys`; a key event for another session would also do it), and
for one device when it is removed; other keys first, then modifiers. When Alt or the Windows key is among them and no Ctrl is held, a
Ctrl press and release is sent first, so that the forced release does not open the menu bar or the Start
menu. The same Ctrl press goes in front of an Alt or Windows key up that Android marks as cancelled
(`KeyEvent.isCanceled()`): that is Android taking the key away because it kept the rest of a shortcut for
itself, not the user letting go. A held key is not pressed again when focus returns. Nothing is sent to a session that has been freed
(`GlobalApp.getSession(instance)` is null).

**The setting.** Upstream already has it: "Use Android keyboard layout" under Settings, User interface
(`ui.physical_keyboard_device_layout`, off by default). Off, physical keys take the new path. On, they
take upstream's path with Android choosing the characters, exactly as upstream with the setting on. No
setting was added. What is gone is upstream's behaviour with the setting off (the instant press and
release by key position).

**On-screen keyboards.** The system keyboard, the extended keyboards and their modifier buttons are
untouched: their events come from the virtual keyboard device or do not pass `onAndroidKeyEvent` at all.
A tapped on-screen modifier is down on the server already, so a physical key pressed next is combined
with it; it is released when that physical key comes up (not when it goes down, so repeats keep the
modifier), as it is after an on-screen key. A locked one stays.

**The accessibility service.** Its keys take the same path, since `handleKeyEvent` ends in the same
method. It repeats a held key itself, because a key it consumes never reaches the dispatcher that would;
its repeats are `ACTION_DOWN` with a repeat count, device and scan code kept, so they are sent as RDP
repeats, and a key is repeated either by Android or by the service, never both. One change in behaviour:
upstream's service handed over keys whichever window had focus, and upstream sent them to the session
even while a dialog of the app or another app's window had it. Since package 2.1 the service hands keys
only to the session window that has input focus (`SessionRegistry.getFocusedActivity()`), and a
physical key on the new path is refused anyway while the session's window does not have focus, so it
goes where the focus is.

**Logging.** Tag `captantan.keys`. Always, at INFO: each keyboard device when it first sends a key (name,
IDs, sources), lock states sent, and each release of held keys with its reason. One line per key
transition (`key down|repeat|up scan=<evdev> keycode=<android> rdp=0x<code> extended=<0|1> device=<id>
flags=0x<KeyEvent flags>`), and one for each key of a real device that was refused or not taken, with the
reason, is written at INFO only while the tag is switched to DEBUG, because it is everything that is typed:

```bash
adb shell setprop log.tag.captantan.keys DEBUG
```

```bash
adb logcat -s captantan.keys
```

Set it back to `INFO` afterwards (it also resets when the device restarts). Beside
`adb shell getevent -l`, one `EV_KEY ... DOWN` and one `UP` of the kernel should give one `key down` and
one `key up` line. `getevent -lt` stamps its lines with the monotonic clock, not the time of day: line the
two captures up on one key that is in both.

**Measured on a device on 2026-11-24** (an Android 17 phone, two keyboards, a Windows host; `getevent`
beside the key lines, two runs):

- Every key that reached the app gave one `key down` and one `key up` line, about 20 ms after the kernel's
  event, and a held key repeated on the remote side at Android's rate (once, also with the accessibility
  service on). No key was left down. In the second run all 30 key presses the kernel saw are accounted for:
  22 sent, 6 refused, 2 that are not keys (below).
- **Accessibility service off:** Android keeps some keys, and they never reach the app (package 5.2): Tab
  while Alt is held, and the Meta key. With Alt+Tab the app does get Alt down and its repeats, then an Alt
  up at the moment Tab goes down (Android's, not the user's), so the remote side sees Alt pressed and
  released alone. The cancelled-key rule above is for that case; whether Android flags that key up as
  cancelled is not confirmed (the `flags=` field of the key line shows it; it was added after that run).
- **Accessibility service on:** Alt held with Tab pressed three times, and the Meta key alone, arrive as
  ordinary keys and work on the remote side (the switcher cycles, the Start menu opens). A key that is
  not taken is then seen twice, once from the service and once from the window; both are left alone.
- Ctrl+click and Shift+click work: the modifier is down on the server when the click arrives.
- A key pressed while the notification shade has focus is refused (`key down refused`) and does not reach
  the remote side, with the service on.
- Unplugging a keyboard with a key held: the kernel itself sends the key up when the device goes, Android
  passes it on, and it is sent like any other. The device listener is a second line of defence. After
  plugging it in again (a new device ID) keys are taken as before.
- A keyboard that also has a pointer reports sources beyond the keyboard class (mouse, joystick) for the
  device, and one keyboard was reported as not alphabetic by `InputDevice.getKeyboardType()` on its first
  key and as alphabetic later. Its key events carry the plain keyboard source. That is why the test looks
  at the event's source and does not ask for an alphabetic device. One keyboard's pointer button also
  sends a key event with scan code 240 and key code 0: it has no RDP scan code and is not taken.
- Not measured: a GNOME Remote Desktop host, function keys, Menu, Print Screen, Pause, Escape, the JIS,
  Korean and ABNT keys, Num Lock and Scroll Lock, and the setting "Use Android keyboard layout" on.

**Live resizing: display control made safe** (package 3.1)

The remote desktop is resized without reconnecting over the RDP Display Control channel (`disp`,
[MS-RDPEDISP]): the client sends a monitor layout and the server changes its desktop. Upstream's Android
client sends that layout straight from the UI thread, whenever it is asked, whatever the state of the
channel: it does not wait for the server's capabilities, sends the same layout twice, sends as fast as it
is asked, and a request made while no channel is open (during a redirection, a reconnect) is lost. GNOME
Remote Desktop ends the session on a layout that arrives before it has sent its capabilities and on a size
outside 200 to 8192. The fork puts the rules of the desktop clients (`client/X11/xf_disp.c`,
`client/SDL/SDL3/sdl_disp.cpp`, `client/Wayland/wlf_disp.c`) between the request and the channel, so a
resize can be asked for at any moment without knowing the state of the protocol. This package is the
native half; the Java side that decides when to ask is package 3.2.

- `freeRDPCore/src/main/cpp/captantan_disp.c`, `.h` (new): the state per session, the rules, the layout,
  one event type for upstream's input queue (as `captantan_keyboard.c`), and the two natives of
  `DisplayControl`. Its head comment has the rules and the reason for every field of the layout.
- `freeRDPCore/.../captantan/DisplayControl.java` (new): one per `SessionHost`
  (`SessionHost.getDisplayControl()`). The request call, the listener, and the log.
- `captantan/SessionHost.java` (ours, changed): it makes the `DisplayControl`, and
  `onDisplayControlEvent` receives what the native side reports, on the session thread.
- `android_disp.c` (edited): `android_disp_init` and `android_disp_uninit` tell `captantan_disp.c` that the
  channel opened or closed (one line each), and the body of `android_disp_send_monitor_layout` is replaced:
  it queues a request instead of sending. So upstream's own path (`LibFreeRDP.sendMonitorLayout`, which
  `SessionActivity.onConfigurationChanged` called for a "Fit screen" bookmark until package 3.2) goes
  through the same queue and the same rules, with no edit to `LibFreeRDP.java` or the JNI function.
- `android_freerdp.c` (edited): `captantan_disp_new` at the end of `android_client_new`,
  `captantan_disp_free` in `android_client_free`, and the include. `android_freerdp.h` (edited): one
  pointer in `androidContext`. `android_event.c` (edited): an include, a case in `android_process_event`
  and one in `android_event_free`. `cpp/CMakeLists.txt` (edited): the two new files.

- `domain/BookmarkBase.java`: package 3.1 made "Fit screen" the default of a new bookmark, as a stopgap
  because only "Fit screen" followed the window then. Package 3.2 makes "Automatic" and "Fit screen"
  behave the same and dropped that edit: the file is upstream's again.

**The rules** (all on the native side, so they hold for every caller):

- **Queued, newest wins.** A request stores the wanted size and wakes the session thread
  (`EVENT_TYPE_CAPTANTAN_DISP`); requests made before that thread runs collapse into the newest. The send
  and every report to Java happen on the session thread. The channel's own callbacks arrive on the dynamic
  channel thread; they only change the state under its lock and wake the session thread.
- **Not before the caps.** Nothing is sent until the server's `DISPLAYCONTROL_CAPS_PDU` has arrived on the
  channel that is open now. A request made earlier is kept and sent after them.
- **A new channel resets.** After a server redirection (GNOME Remote Desktop's handover to the user's
  session) or a reconnect there is a new channel and a new server-side instance: what was sent before is
  forgotten, and the wanted size is looked at again once its caps are in.
- **No duplicates.** A layout equal to the last one sent on this channel is skipped. While nothing has been
  sent on this channel, a request equal to the session's desktop as it is (size and scale factors) is
  skipped too, so a session that reconnected at the wanted size sends nothing. `FLAG_FORCE` skips this
  check (for a server that did not act on the last layout); the caps and the interval are still waited for.
- **At least 500 ms apart** (the desktop clients' `RESIZE_MIN_DELAY`), and the caps count as a send,
  because Windows ignores a layout that follows its caps at once (the X11 and SDL clients found that). A
  request that comes too early is sent when the time is up, by a timer of the library's main loop
  (`freerdp_timer_add`); if a newer request arrives meanwhile, that one is sent. Package 3.2 debounces on
  top of this; this interval is the safety net.
- **Valid sizes only.** Width and height are brought into 200 to 8192 and the width is made even
  ([MS-RDPEDISP] 2.2.2.2.1), then the area is brought within what the caps allow (monitors x factor A x
  factor B, 2.2.2.1), keeping the shape. A size that is not positive, caps that allow no monitor, and an
  area limit below 200 x 200 are refused: nothing is sent and Java is told why.
- **Never ends the session.** The event always succeeds (a failed event ends the session in upstream's
  queue); a layout the channel does not take is reported as refused.

**The layout** is one monitor, the app's window: primary, at (0, 0), width and height as made valid.
Orientation is always landscape (0 degrees): the window is not a panel that was turned, a tall window is a
tall monitor, and when the device rotates Android hands the app a window of another shape. This is what
upstream's Android client sent in practice (the `/orientation` setting, which the app never sets) and what
SDL sends for a window whose display reports no rotation; GNOME Remote Desktop ignores the field, Windows
would mark the monitor as rotated, and FreeRDP-based servers reject a value other than 0, 90, 180, 270.
The physical size is 0 ("unknown", as upstream's Android client) unless the request gives one in
millimetres; X11 invents a 75 dpi monitor and SDL passes what its display reports, and both servers work
without it. The desktop and device scale factors are the session's settings (as upstream's Android client
and X11) unless the request gives them: 100 to 500, and 100, 140 or 180.

**Reconnects.** While a session is connected, `DesktopWidth` and `DesktopHeight` in the settings are the
server's: the library sets them when the server answers a layout (`gdi_ResetGraphics`, or the capabilities
of a reactivation), and gdi, the bitmap and the pointer mapping follow them, so the fork does not touch
them then. What a reconnect comes back with depends on its path:

- **Plain reconnect** (`rdp_client_reconnect`): it connects from the settings as they are, so it returns
  at the size the server last confirmed, which after a resize is the size last asked for, and is also the
  size gdi has. The fork leaves this alone on purpose. On a reconnect the library takes the server's size
  from its capabilities without calling `DesktopResize` (and without `PostConnect`: gdi is kept), and only
  the graphics pipeline's reset resizes gdi afterwards, so asking a server without that pipeline for
  another size than gdi has would leave gdi behind. A size that was asked for and never confirmed (asked
  while the connection was down) goes out as a layout once the new channel's caps are in.
- **Reconnect through the broker**, which is what a GNOME Remote Desktop remote-login session does
  (`rdp_client_reconnect_via_broker`, for a redirection with a one-time token): the library throws the
  settings away and starts again from the copy taken at the first connect, then calls the client's
  `Redirect` callback; the connection to the broker changes them once more before the redirection itself
  calls the callback again. Without the fork such a session comes back at another size, usually that of
  its first connect. `captantan_disp_new` sets `instance->Redirect`, and it writes the size last asked for
  (and the scale factors) into the settings each time, just before the redirected connection is made. The
  same callback runs for the redirections of the first connect, so a size asked for during the login leg
  is carried over. Such a server uses the graphics pipeline (GNOME Remote Desktop requires it), whose
  reset resizes gdi.
- Only the desktop size and the two scale factors go on the wire at connect for one monitor (the monitor
  block is sent only for more than one), so nothing else needs keeping current.
- After a reconnect the server may still give another size than asked; the request is then looked at
  again for the new channel and sent if the desktop differs.

**The Java-facing contract (for package 3.2).** Everything is on `DisplayControl`, reached with
`SessionHost.getDisplayControl()`:

- `int request(int width, int height)`: ask for a remote desktop of that many pixels, the rest as the
  session was connected. `int request(width, height, desktopScale, deviceScale, physicalWidthMm,
  physicalHeightMm, flags)`: the same with a scale (0 for the session's), a physical size (0 for unknown)
  and `FLAG_FORCE`. UI thread, any moment of a live session, as often as wanted. Returns the request's
  serial number, or 0 if the session is over. The native signature (`nativeRequest`) already has all of
  these, so 3.2 and 3.3 do not change it.
- `getAvailability()`: `NO_CHANNEL` (not connected yet, between two connections, or the server has no
  Display Control), `WAITING_FOR_CAPS`, `READY`. `getLimits()`: the caps (`maxMonitors`, `areaFactorA`,
  `areaFactorB`, `maxArea()`), null unless `READY`. A server without the channel stays `NO_CHANNEL` for
  good; nothing tells that apart from "not yet" except time after the session connected.
- `addListener(Listener)`: on the UI thread, `onDisplayControlAvailability(control)` whenever the two
  above change, and `onDisplayControlResult(control, result)` for what became of a request. A `Result` has
  the `serial`, an `Outcome`, `width` and `height`, a `Reason` and a `detail`:
  - `SENT`: a layout of that size left the device. It does not mean the server resized: that arrives as a
    new surface (`SessionWindow.onSurfaceChanged`).
  - `SKIPPED` with `LAST_SENT` or `CURRENT_SIZE`: the server already has it.
  - `DEFERRED` with `NO_CHANNEL`, `NO_CAPS` or `MIN_INTERVAL` (`detail`: milliseconds to go): kept, sent
    later. Reported once per reason.
  - `CLAMPED`: the size was not valid and `width` x `height` is used in its place; `detail` has the
    `CLAMP_*` bits (odd width, below 200, above 8192, above the server's area). Another result follows.
  - `REFUSED` with `INVALID_SIZE`, `NO_MONITORS`, `AREA_TOO_SMALL` or `SEND_FAILED` (`detail`: the
    channel's error code): not sent, not kept.
- One request can have several results, and gets results again with the same serial number when a new
  channel appears, because it is looked at again. A request that a newer one replaced before it was sent
  gets no further result.
- A request made through upstream's `LibFreeRDP.sendMonitorLayout` takes the same path and shows in the
  same log, but its caller gets no serial number.

**Log.** `adb logcat -s captantan.disp`, at INFO, every line naming the session (`s<n> "<title>"`):
`channel connected` and `channel disconnected`, `caps received` with the limits, `request #<n>`,
`layout sent #<n>`, `skipped #<n>`, `deferred #<n>`, `clamped #<n>`, `refused #<n>`, and
`next connection: ... will ask for <w>x<h> ..., not <w>x<h>` when a redirected connection is given the
size last wanted in place of what the settings held. The lines are
written on the session thread. Channel events that happened while that thread was busy connecting are
written when it gets to them, in order, with `(<n> ms ago)`.

**Measured on a device on 2026-11-24** (the Android 17 foldable phone; test builds of this package; a
Windows 11 host and a GNOME Remote Desktop 51 host in remote-login mode; the trigger was upstream's "Fit
screen" path: rotate, unfold, fold, drop a split-screen divider, and once a quick run of display-size
overrides with `adb shell wm size`, once on each host and once more on GNOME). 41 layouts were captured
in all.

- **Caps before any layout, on each of the twelve channels seen** (six Windows sessions with one channel
  each, two GNOME sessions with five and one). Both hosts send the same caps: 16 monitors, area factors
  8192 x 8192. The channel opens 1 to 2 seconds after the session connects and its caps follow within 4
  to 163 ms.
- **Windows 11:** 16 layouts, each answered with a desktop of the new size 53 to 96 ms later (one took
  2.1 s while the network was coming back, and the second of two layouts 501 ms apart took 260 ms), no
  reconnect, no drop. The new size arrived as a graphics
  reset on the graphics channel, as on GNOME; no second resize from a reactivation was seen.
- **GNOME Remote Desktop:** 22 layouts to a reachable session, each answered 54 to 104 ms later, no
  reconnect, no drop. A session went through up to five channels: the system daemon redirects at once, and
  when the user's session is not there yet a second redirection follows the login. After each one the
  state was reset: a waiting request was reported as deferred for "no disp channel", then for "caps not
  received yet", then skipped or sent.
- **Reconnect through the broker returns at the size last asked for** (GNOME, twice: once after the host
  machine had gone to sleep in the middle of a run, once after the connection was cut on the host with
  `ss -K`): both times the session, connected in portrait, came back at the size last asked for (a
  landscape size, then the unfolded size, 2.5 s after the cut), and the waiting request was then skipped
  because the desktop already had that size. The log
  showed the settings holding another size than the one wanted at every redirection of such a reconnect,
  not only after the library's reset, so the `Redirect` hook is what does it.
- **The one drop** (GNOME, first run): three layouts were sent and not answered, and 9.6 s after the first
  the connection ended with a TCP timeout and no error code; the next reconnect attempts could not
  resolve the host's name. The host machine had gone to sleep. A layout the server rejects would end the
  session with an error code and no automatic reconnect; that was never seen.
- **Newest wins:** two requests made while the session thread was reconnecting never showed; the third
  was the one acted on.
- **The interval and its timer** (three times, the same on both hosts): with size changes about 140 ms
  apart, the first was sent, the second was clamped and deferred ("356 ms to go"), the third replaced
  it ("217 ms to go") and was sent by the timer 501 ms after the first. Both servers answered with that
  size, GNOME in 54 ms, Windows in 260 ms.
- **Clamp:** odd widths were made even (1379 to 1378, 673 to 672, 1857 to 1856) and both hosts answered
  with the even width.
- **Scale:** the bookmark's 140 % went out as 140 / 140 with every layout.
- **Threads:** with the graphics pipeline, which both hosts use, the resize and paint callbacks arrive
  on the library's dynamic channel thread, not on the session thread (`SessionHost`'s comment says so
  now). The display-control lines are all on the session thread.
- **Upstream's trigger is inexact**, which is package 3.2's to replace: "Automatic" bookmarks never ask;
  a divider drag asks once, when it is dropped; and during quick changes it read sizes of a layout pass
  that had not finished (a height 103 pixels short, corrected by the request that followed 144 ms
  later).
- **Not exercised on a device:** a request equal to the last layout sent (the skip for "the desktop
  already has this size" was), the area clamp and the refusals (no server sent caps that small),
  `FLAG_FORCE`, a scale or a physical size given with a request, a plain reconnect without the broker
  (the Windows connection survived two airplane-mode attempts of 20 seconds), a server without the
  channel or without the graphics pipeline, and a tablet or desktop windowing.
- **After the runs** one thing was taken out: a second hook that wrote a not yet confirmed size into the
  settings before a plain reconnect (see "Reconnects" for why). It ran once in the runs, just before the
  broker path replaced the settings anyway. The final build differs from the one measured by that removal.

**Live resizing: the remote desktop follows the window** (package 3.2)

Every change of the space the remote desktop is shown in becomes one layout request through
`DisplayControl` (package 3.1), and the picture then fills that space at 1:1. Unfolding, folding, rotating,
entering and leaving split screen, a divider drag, a desktop window drag or maximise, and a session being
shown in another window all take the same path. No reconnect, and the window is not recreated.

- `freeRDPCore/.../captantan/SessionResizeController.java` (new): one per session window, made by
  `SessionWindow`. The viewport, the wait, the request, what is done with the result, the log. Its class
  comment is the reference.
- **The viewport** is the part of the window the remote desktop may cover: the session activity's root view
  (`session_root_view`) as laid out, minus the system insets the session is padded for, minus a reserved
  strip:
  - top: the status bar and the display cutout (none while the status bar is hidden by the app's
    setting), and the caption bar of a desktop window, which is always subtracted;
  - left, right, bottom: the navigation bar (none while it is hidden by the setting) and, with "fit rounded
    corners", the screen's rounded corners;
  - the reserved strip: `SessionResizeController.setReservedInsets(left, top, right, bottom)`, pixels per
    edge. The docked session bar (4.1) sets it to its strip outside full screen, and in full screen
    when it is kept there (4.2); a change resizes the session like any other change of the viewport. The controller only decides the size: the bar lays
    itself out, and the session activity pads the session view by the strip (`getReservedInsets()`).
    `getViewportWidth()` / `getViewportHeight()` say what the viewport is now.
    `SessionWindow.getResizer()` reaches it.
  - **Not** subtracted: the on-screen keyboard (IME), the app's key bar above it, the floating toolbar,
    the touch pointer, a system bar pulled in over a full-screen session by a swipe, dialogs and sheets.
    They lie over the picture; while the keyboard is up the session view is shorter and scrolls, as before. With target SDK
    37 the window is edge to edge, so the IME never resizes the root view; it arrives only as an IME inset,
    which the activity uses to lift the key bar and the controller ignores.
  - The activity computes these insets as before (`onWindowInsetsChanged`) and hands them over with
    `setSystemInsets`; the caption bar is new there.
- **When it asks.** Each change of the viewport (a layout pass that gives the root another size, new
  insets, a new reserved strip) starts a wait of `SETTLE_MS` = 400 ms, and the next change starts it again.
  When the viewport has stayed the same that long, the session the window shows is asked for it: one
  `DisplayControl.request(width, height)`. A configuration change triggers nothing by itself: the layout
  pass that follows a new window size does, so the size is the laid-out one, not a guess from the
  configuration (3.1 saw upstream's trigger read a height 103 pixels short during quick changes). The
  native side then makes the width even and keeps 500 ms between layouts.
- **Only a visible window asks.** Between `onStop` and `onStart` the window asks for nothing, and at
  `onStart` the wait starts again. Measured on the foldable: folding stops the window first (the inner
  screen goes to sleep), its bottom inset drops to 0 about 300 ms later, and the new configuration
  arrives only when the window starts on the outer screen, 500 ms after that; without this rule the
  half-folded insets went out as a layout of their own.
- **Attach.** When a window binds a session (first connect, a switch, "open in new window", a recreated
  window, a reconnect) it asks at once if the viewport is settled, so a switch resizes without a wait, and
  when it settles if a wait is running (a window that has just opened). Asking for the size a session already
  has costs nothing (the native side skips it). A session shown in no window is never asked anything; it
  keeps its size until a window shows it.
- **A new connection** is made at the size it would be resized to: `prepareConnect` (a hook after upstream's
  own size code in `SessionActivity.connect`) writes the viewport, made valid as a layout is made valid
  (even width, 200 to 8192), into the bookmark's screen settings for "Automatic" and "Fit screen". So the
  request on attach is skipped once the channel is up, and nothing is resized a second after connecting.
- **What the resolution settings mean now** (Bookmark, Screen, Resolution):
  - "Automatic" and "Fit screen": the same. Connect at the window's viewport and follow it live. The list
    says so ("Automatic (follows the window)", "Fit screen (follows the window)"; English only, the
    translations keep upstream's words). Existing "Automatic" bookmarks follow with no change to stored
    data. 3.1's change of the default for new bookmarks to "Fit screen" is undone, so the default is
    upstream's "Automatic" again.
  - "Custom" and the fixed sizes (640x480 ... 1920x1200): connect at that size, never resized. The picture
    is shown 1:1, centred or scrollable, and can be zoomed. A change of the window centres it again.
  - A quick connect is "Automatic" (upstream's new `BookmarkBase`), so it follows. A `freerdp://` link is
    not resized: its size is the link's (or FreeRDP's default).
- **The picture.** Until the server answers, and whenever it cannot resize, the picture is shown as it
  always was: 1:1, centred when smaller than the viewport, scrollable when larger, pinch to zoom. When the
  remote desktop changes size, and when the window starts showing another session, zoom and scroll are reset
  to 1:1 at the top left. A result the server cannot meet as asked, `CLAMPED` for another reason than the odd
  width (below 200, above 8192, above the server's area) or `REFUSED`, is said once per session in a short
  toast with the size shown ("The remote desktop cannot take this window's size; it is shown at W × H").
  An odd width losing one column is normal and not mentioned. A server without Display Control
  (`NO_CHANNEL` for good) is not mentioned to the user: the request stays deferred and the picture is shown
  as it is; 8 s after the session was shown the log says `no live resize`.
- **Configuration changes.** The session activity's `configChanges` now also has `fontScale`,
  `fontWeightAdjustment`, `uiMode`, `colorMode`, `touchscreen` and `layoutDirection` (it had `orientation`,
  `keyboard`, `keyboardHidden`, `screenSize`, `smallestScreenSize`, `density`, `screenLayout`,
  `navigation`). Checked against the Android documentation on 2026-11-24: a fold, a multi-window or
  freeform resize and a move between displays change `screenSize`, `smallestScreenSize`, `screenLayout`,
  `orientation` and `density`; a different display can also change `touchscreen` and `colorMode`; the
  user changes `fontScale`, `fontWeightAdjustment` and the night mode in `uiMode`; Android 17 no longer
  recreates by default for `keyboard`, `keyboardHidden`, `navigation`, `touchscreen`, `colorMode` and a
  desk-dock `uiMode` (not for night mode), so `uiMode` and `fontScale` were the real gaps. Not added:
  `locale`, `mcc`, `mnc`, `grammaticalGender`: a new language should rebuild every text, and recreating is
  cheap since 2.1 (the window detaches and attaches, no reconnect; it costs the on-screen keyboard and
  the zoom). `layoutDirection` alone (the developer option that forces right to left) is applied by the
  view system without recreating.
  - **Night mode without recreation.** `SessionWindow.onConfigurationChanged` sees the night bits change,
    rebases the activity's theme (dialogs and sheets made later take it), and builds the two views that
    read colours once when built again in their state: the key bar (`ExtendedKeyboardView.rebuild`: page,
    expanded, insets and modifier lamps kept) and the touch pointer (`TouchPointerView.rebuild`: its
    place kept; the window replays the remote cursor). The rest of the window is black or has fixed
    colours (upstream's floating toolbar).
- **One more thing in `SessionHost`**: a size report equal to the bitmap's size and format keeps the
  bitmap (a connect reported the same size three times, each a new 18 MB bitmap); the log line says
  `(unchanged, bitmap kept)`.
- `SessionWindow.java` (ours, changed): makes the controller, tells it about bind, unbind, a new surface
  and the window's end, `getResizer()`, `onConfigurationChanged`.
- Upstream files edited (each marked):
  - `SessionActivity.java`: `onConfigurationChanged` calls `window.onConfigurationChanged(newConfig)` in
    place of upstream's monitor layout for "Fit screen" (removed, not left beside it); in
    `onWindowInsetsChanged` the caption bar is added to the top inset (two lines) and the insets are
    handed to the controller (one call); in `connect` one line after upstream's size code,
    `prepareConnect`.
  - `freeRDPCore/src/main/AndroidManifest.xml`: the six `configChanges` values.
  - `SessionInputManager.java`: `PinchZoomListener.onScaleBegin` starts from the view's zoom (its private
    copy went wrong after any reset from outside, upstream's touch pointer "reset" button included).
  - `ExtendedKeyboardView.java`, `TouchPointerView.java`: one `rebuild()` method each.
  - `ScrollView2D.java`: `recenter()`, which the controller calls (posted) on every change of the
    viewport. `onLayout` keeps the picture's old top while its height stays the same, which is meant
    for the keyboard; on a rotation of a fixed-size session it left most of the picture below the
    screen (seen on the device: 1920x1080 in portrait, then landscape). And in that keyboard case the
    kept top is now lowered to what still fits above the keyboard (or to the top, from where the picture
    scrolls): a picture shorter than the window, centred, could otherwise not be scrolled out from under
    the keyboard (seen on the device with the same session).
  - `res/values/strings.xml`: `resolution_automatic` and `resolution_fit` say "(follows the window)", and
    the first two items of `resolutions_array` refer to them.
  - `domain/BookmarkBase.java`: back to upstream's (see package 3.1).
- **Log** (tag `captantan.resize`, INFO; with `captantan.disp` and `captantan.session` it tells the
  whole story):
  - `window w<n>: display <id>, <dpi> dpi, <w>x<h> dp, portrait|landscape, fullscreen|multi-window|freeform,
    night yes|no, font scale <f>, viewport <w>x<h>` when a window opens;
  - `configuration w<n>: changed [screenSize smallestScreenSize ...]; DISPLAY <a> -> <b>; <the same>` on
    every configuration change (the display part only if the display changed);
  - `viewport w<n>: <w>x<h> (was ..., layout|insets ...|reserved strip ...)`;
  - `connect from w<n> at <w>x<h> (viewport ..., display ..., ... dpi)`;
  - `request #<serial>: s<n> "<title>" <w>x<h> from w<n> (settled for 400 ms|attach; display ..., ... dpi,
    last configuration change [...])`, then `result #<serial>: ... SENT|SKIPPED|DEFERRED|CLAMPED|REFUSED ...`;
  - `remote desktop s<n> now <w>x<h> (was ..., viewport ..., <ms> ms after request #<serial> for <w>x<h>)`;
  - `zoom and scroll reset in w<n> (...)`, `not following w<n>: ... has a fixed size (...)`,
    `no live resize: ...`, `availability ...`.
  - To see that the activity is not relaunched, add `ActivityTaskManager`: a relaunch prints a `Relaunch`
    / `START` line for `SessionActivity` and `captantan.session` a second `window open: w<n> (recreated)`.
- **Measured on a device on 2026-11-24** (the Android 17 foldable phone, test builds of this package, a
  Windows 11 host and a GNOME Remote Desktop 51 host in remote-login mode, two runs with the
  maintainer; tags `captantan.resize`, `captantan.disp`, `captantan.session` and the window manager's
  lifecycle events):
  - **Unfolding is a configuration change on the same display**, not a move to another one: display 0
    folded and unfolded, in all 38 configuration changes logged. The bits were `screenLayout
    screenSize smallestScreenSize` (and the hidden window-configuration bit, `0x20000000`). The
    density did not change: Android reported 390 dpi on both screens of this phone, so following the
    density (3.3) does not come up on a fold here. Rotation:
    `orientation screenSize`. Split screen: `screenLayout screenSize smallestScreenSize`; a divider
    drop: `screenSize smallestScreenSize`.
  - **One layout per change**, 400 to 401 ms after the last viewport change, on both hosts: unfold,
    fold, rotation both ways folded and unfolded (both hosts), entering split screen, a divider drop,
    leaving split screen (Windows only). Each was answered with a desktop of the new size in 49 to 160 ms, so the picture filled the
    new space about half a second after the window settled. 25 layouts in all, no reconnect, no drop.
  - **The window was never recreated** (no relaunch event, no `window open ... (recreated)`) through
    all of that and two dark-theme switches, which rebuilt the key bar and touch pointer in place.
  - **New connections needed no resize:** each connected at the viewport (1080x2146 folded, 2076x1913
    unfolded) and its first request was skipped (`CURRENT_SIZE`) once the channel's caps came, 1 to 2 s
    after connecting.
  - **Attach:** a Windows session shown in a new window on the unfolded screen, after it had been
    connected folded, was resized to that window 400 ms after the window settled (2076x1913, answered in
    57 ms). An in-window switch to a fixed-size session asked for nothing.
  - **Odd widths** in split screen (1379, 1857) went out one pixel narrower, silently.
  - **The keyboard** opened and closed without a viewport change.
  - **Fixed size** (1920x1080 on GNOME): never asked to resize; rotation and the keyboard showed two
    upstream layout bugs that this package fixed (see `ScrollView2D.java` above).
  - **Found and fixed between the runs:** folding sent one extra layout for the half-folded window
    (the "only a visible window asks" rule above).
  - **Not exercised on a device:** a `CLAMPED` toast or `REFUSED` (no server limits that low), a
    server without Display Control, a reconnect after a resize, a recreated window, font scale and
    font weight changes, desktop windowing and the caption bar, the tablet, `setReservedInsets`, a
    `freerdp://` link, and an in-window switch from one following session to another after the window
    changed (the attach in a new window is the same path).
- **Not in this package:** a per-connection scale and following the density (3.3), the session bar (4.1,
  4.2), window titles and remembered bounds (6.1).

**Remote scale, and resizing checked on the phone and the tablet** (package 3.3)

Since 3.2 a session comes up at the window's real pixel size, so on a dense screen a remote desktop at
100 % has tiny text. "Remote scale" (RDP options, new category "Display") tells the server how large to draw
it. It is the connection's only scale setting: upstream's Screen -> Scale (100 %, 140 %, 180 %, custom) is
hidden and overwritten at connect.

- `freeRDPCore/.../captantan/RemoteScale.java` (new): the values, Automatic, the wire rule, the connect hook.
  Its class comment is the reference.
- **On the wire.** Two fields, in the client core data at connect ([MS-RDPBCGR] 2.2.1.3.2) and in every
  monitor of a Display Control layout ([MS-RDPEDISP] 2.2.2.2.1): `DesktopScaleFactor`, 100 to 500, and
  `DeviceScaleFactor`, 100, 140 or 180. A server must ignore both unless the desktop factor is in range and
  the device factor is one of the three. Windows uses the desktop factor as the session's display scale
  (the device factor only scaled Windows 8.1's full-screen apps, but must be valid). GNOME Remote Desktop
  passes the desktop factor to mutter as the monitor's preferred scale and ignores the device factor.
  So the device factor sent is the largest of 100, 140, 180 not above the desktop factor
  (`RemoteScale.deviceFor`), as FreeRDP's own `/scale:140` and `/scale:180` send.
- **The values** (`ConnectionPrefs.REMOTE_SCALE`, an `EnumField` of `RemoteScale`; stored names never change):
  - `auto`, **Automatic, the default** (the maintainer's choice after the device runs: "feels good on the
    tablet and phone"): the window's density times 0.75 x 100 / 160, rounded to the nearest of the steps
    below (ties keep the lower). 280 dpi gives 125 %, 320 dpi 150 %, 390 dpi 175 %, 440 dpi 200 %,
    480 dpi 225 %. Since package 8.3 a display of 10 inches or more (its diagonal) gets 1 x 100 / 160 per
    dpi instead: the tablet's 280 dpi gives 175 % (the owner's choice), an external display at 160 dpi
    100 %; see "Sweep (package 8.3)". It follows the window's density: the window asks again when the density changes
    (a change of the phone's display size, a move to another display). The screen shows what Automatic
    gives on this screen ("Automatic: 175 % on this screen (390 dpi)"). No documentation was found of what
    Microsoft's clients send for a density; this was not measured against them.
  - the steps Windows offers in its display settings: 100, 125, 150, 175, 200, 225, 250, 300, 350, 400,
    450, 500 (`100` ... `500`);
  - `custom`: any value from 100 to 500 in steps of 5, `ConnectionPrefs.REMOTE_SCALE_CUSTOM` (an `IntField`,
    default 150), a slider shown only while Custom is chosen.
  - A bookmark that never chose gets the default; a `freerdp://` link gets nothing (its own arguments).
- **Where it is used.**
  - At connect: `SessionResizeController.prepareConnect(bookmark)` (the hook in `SessionActivity.connect`,
    now taking the bookmark) writes the window's size as in 3.2 and then the scale, as upstream's custom
    scale (`ScreenSettings.setScale("custom", desktop, device)`), which `LibFreeRDP.setConnectionInfo`
    already passes as `/scale-desktop` and `/scale-device`. So `LibFreeRDP` needs no edit.
  - In every layout request: the controller computes the scale for the window's density and passes it to
    `DisplayControl.request`; the native side (3.1) sends a request whose scale differs from the
    session's even if the size is the same, and keeps it for reconnects. A fixed-size session (not
    following the window) asks with its own size and the scale, so only the scale can change.
  - A change of the setting while connected takes effect the next time the window asks: when the
    session is shown again after the editor (leave the session, edit the bookmark, come back) or at the
    next size change. **Windows** applied a new scale from a layout without a reconnect (the taskbar
    grew when a display-size change took Automatic from 175 % to 200 %; the maintainer compared 100,
    150, 200, 250 and Automatic changed while connected before choosing). **GNOME Remote Desktop**
    showed 150, 200 and Automatic (175) larger in turn, each set at connect; mutter takes the nearest
    scale it supports.
  - The remote desktop's pixels do not depend on the scale: the picture stays 1:1, so the pointer, the
    touch pointer, pinch zoom and the switcher's thumbnails work in pixels as before (checked at 200 % on
    Windows: taps land, zoom and thumbnails right).
  - Log (`captantan.resize`): `remote scale <setting> (bookmark <id>): connect at <desktop>/<device>
    (<dpi> dpi)`, and each `request #n` line ends `scale <desktop>/<device> (<setting>)`.
- **Desktop windowing in the log** (`SessionLauncher.describeWindowing`): the launch line says
  `desktop windowing yes|no (windowing mode <mode>, display's <mode>, DeX flag <n>, multi-window <b>)`.
  On the tablet desktop windowing shows as `windowing mode freeform`; Samsung's DeX flag exists and reads -1
  (off) there, so the freeform mode is what detects it.
- **Upstream files edited** (each marked):
  - `SessionActivity.java`, `connect`: the 3.2 hook line now passes the bookmark
    (`prepareConnect(session.getBookmark())`), so that the scale is set there too.
  - `res/xml/screen_settings.xml`: the "Scale" category gets `app:isPreferenceVisible="false"`. Its
    stored values stay in the database and are overwritten at each connect of a bookmark.
- Also changed (ours): `ConnectionPrefs` (two fields), `ConnectionOptionsFragment` (Automatic's summary, the
  slider shown only for Custom), `captantan_connection_options.xml`, `captantan_strings.xml`,
  `SessionResizeController` (the scale in each request; a density change starts the wait again),
  `SessionLauncher` (the windowing line), and the compile check (the class `RemoteScale`).
- **Validated on 2026-11-25** with the maintainer, test build `447d30d8a` (this package plus the bookmark
  editor fix), on the Android 17 foldable phone (390 dpi) and an Android 17 tablet with desktop windowing
  (280 dpi), against a Windows 11 host and two GNOME Remote Desktop hosts in remote-login mode. Tags
  `captantan.resize`, `captantan.disp`, `captantan.session`, `ActivityTaskManager`. In every step: one
  layout per settled size, the remote desktop at the new size 53 to 240 ms after the request, no
  reconnect, the session window never recreated. The table is in the pull request; in short:
  - phone: unfold, fold, rotate folded and unfolded (both hosts); a rotation 1.4 s after connecting; an
    in-window switch to a session of another size (resized on attach, 89 ms); split screen with a session
    in each half and divider drags; a video playing while rotating; a reconnect after a resize on both
    hosts, with rotations during the outage (back at the current size: the newest request waits, and is
    skipped or sent once the channel is up); a fixed-size bookmark (never resized); font size and bold text
    (nothing sent); a display-size change (Automatic 175 % -> 200 % live, and back);
  - tablet: rotation, split screen and divider drags (GNOME); desktop windowing: a new connection opens in
    its own window, drag-resizes, maximise and restore, two windows side by side resized independently,
    a taskbar animation (about 50 viewport changes in 450 ms, no layout), the caption bar not covering
    the desktop, the keyboard (no resize);
  - the scale: Automatic, the fixed steps and Custom at connect and while connected (Windows), 150, 200
    and Automatic (GNOME); Automatic at 125 % on the tablet and 175 % on the phone.
  - **Not run:** Windows on the tablet (no Windows bookmark there); moving a window to an external display
    (none available), so following the density across displays was seen only as a display-size change;
    a server without Display Control and `CLAMPED`/`REFUSED` (these servers accept 16 monitors of 8192 x
    8192); a very small window.
- **Platform behaviour found (not changed):**
  - Opening split screen settles in two steps on the phone: the new half first gets one size and, about
    500 ms later, its final size and insets, so a session opened into split screen gets two layouts
    (1080x1182, then 1080x1011). Lengthening the 400 ms wait for every change to cover it is not worth it.
  - A desktop window gets its caption-bar inset 11 to 37 ms after its first layout, after the connect size
    was taken, so a new connection in a desktop window is made 70 pixels too tall. GNOME's remote login
    hides it (its redirection reconnects at the corrected size: `next connection ... will ask for`). A
    server without that redirection (Windows) would get one layout right after the channel is up; not
    seen, since Windows was not run on the tablet. Waiting for the insets before connecting is for 6.1.
  - Folding turns the inner screen off first; the window is stopped and asks again when it starts on the
    outer screen (3.2's rule; seen again).
  - A request made while a session reconnects reaches the native side only when the session thread runs
    again; only the newest is kept.
  - A connect that waited 29 s at a certificate prompt on the tablet and was resized meanwhile still came
    up at the final size. (The prompt came at every connect there only because the maintainer chose
    "only this time" each time, on purpose, to test the prompt again: not a defect. After "Trust", a
    reconnect showed no prompt.)
- **For later packages.** Read the scale with `RemoteScale.desktopPercent(context, bookmark, densityDpi)`
  (0 for a link) and `RemoteScale.deviceFor(desktop)`; the setting with
  `ConnectionPrefs.load(context, id).getRemoteScale()`. To add a value: a new enum constant with a new,
  permanent stored name, and the same in `captantan_remote_scale_entries` / `_values` (the session
  bar's scale menu, 4.2, lists them from there). The quick scale switch (4.2) changes `REMOTE_SCALE`
  and then calls `SessionResizeController.askAgain`, since the controller asks on its own only at a
  size or density change, attach or start. Per-window scale or a different scale per display (6.x)
  would go into `desktopPercent`, which already takes the density.

**Bookmark editor: masked passwords, Save keeps changes** (found while testing 3.3, 2026-11-25)

`captantan/BookmarkEditor.java` (new), hooked into `presentation/BookmarkActivity.java` (edited: one line in
`onCreate`, one in the Save handler) through fragment lifecycle callbacks, so no upstream fragment changes.

- **Passwords are masked.** `credentials_settings.xml` and `gateway_settings.xml` set
  `android:inputType="textPassword"` on an AndroidX `EditTextPreference`, which AndroidX ignores, so both
  passwords were typed and shown in plain text. Each password preference (`bookmark.password`,
  `bookmark.gateway_password`; no other screen in `res/xml/` has one) gets a password `EditText` through
  `setOnBindEditTextListener`, in a Material text field (`res/layout/captantan_password_dialog.xml`, set
  with `setDialogLayoutResource`) whose eye icon shows the password while the dialog is open (each opening
  starts hidden), and a summary that only says "not set" or `*******`. A new password
  preference must be added to `BookmarkEditor.PASSWORD_KEYS`.
- **A text dialog is not cancelled by a tap outside it.** With an editor dialog open, the toolbar's Save
  button stays visible above the scrim; tapping it cancelled the dialog, dropping what was typed, and did
  not save, so the next Save stored the bookmark without the edit. Now the dialog ends only with OK,
  Cancel or Back.
- **Hooked when a screen's view is made** (fixed with 3.35.1; before, on its creation). The system
  restores the editor's screens after a rotation or a resize (the activity has no `configChanges`) and
  creates them inside the activity's `super.onCreate`, before `BookmarkEditor.install` registers its
  callbacks (androidx.fragment 1.5.4, `FragmentActivity.onCreate` → `dispatchCreate`), and a screen on
  the back stack is not created again when Back returns to it. So after a rotation the passwords were
  in clear and "Credentials" opened upstream's screen. The view is made every time a screen is shown,
  after `install` and before a dialog of it is built.
- **Save never discards.** On a bookmark without a label, host or port, upstream's Save asked "Cancel
  without saving?", and its main button, "Cancel", closed the editor and dropped every change. Save now
  says what is missing and leaves the editor open. Back keeps upstream's question.
- **Unchanged:** Save on any sub-screen saves the whole bookmark (all sub-screens, and the RDP options
  draft) and closes the editor; Back on a sub-screen returns to the main screen and keeps the edits.

**Session bar: docked and overlay** (package 4.1)

The fork's controls in the session window, in place of upstream's floating toolbar handle, which could
not be hidden and covered remote UI. Upstream's `FloatingToolbar` class and `floating_toolbar.xml` stay
(built and set up as before) but are not shown. The design was settled on the phone, in four
tries; what was dropped is listed at the end of this block, so it is not tried again.

- `freeRDPCore/.../captantan/SessionBar.java` (new): the bar, one per `SessionWindow`. Its class comment
  says what each mode does and where the bar sits.
- **Buttons**, in three groups with a gap between each:
  - left (input): Keyboard (upstream's `toggleKeyboard`: the system keyboard with the key bar), Input
    mode (upstream's touch pointer toggle until package 4.3; now a menu: direct touch, touch pointer,
    trackpad, see "Trackpad mode" below);
  - middle: Reset zoom (zoom 1:1 and scroll to the top left, the touch pointer's own reset), Remote
    scale (a menu, package 4.2 below), Session bar settings;
  - right: Sessions (`SessionSwitcher.open`), Full screen, Disconnect (asks first, as the switcher does).

  Since package 5.2 the left group also has the capture button (only while a physical keyboard is
  attached), the middle group is Reset zoom and Session bar settings, and the remote scale is a row of
  chips in the bar settings sheet ("System-key capture" below).

  Upstream's toolbar had two actions (touch pointer, keyboard) and 2.2 had added the switcher to it; all
  three are here, so nothing is lost with the handle. Material icon buttons on a `MaterialCardView` in
  `colorSurfaceContainerHigh`, no fixed colours. Docked, the two gaps (`Space`s) share the spare width,
  and the gap beside the smaller outer group also takes the width of the buttons it lacks, so the middle
  group is centred (`SessionBar.evenOutGaps`). Buttons shrink from 44 dp to 32 dp when the bar is too
  short for all of them (a small desktop window, split screen).
- **Docked mode** (the default). Outside full screen the bar is
  a toolbar across the top of the window, like a browser's: full width, flat, opaque. The remote desktop
  never lies under it. The bar's strip is passed to `SessionResizeController.setReservedInsets`, so the
  remote desktop is resized to the space below it. Upstream's insets listener pads the session view by the
  same strip. The status bar and the navigation bar take the bar's colour: the session's root view takes
  it, and the session view keeps black only inside its padding. Their icons turn dark when that colour is
  light. In full screen the bar and its strip are gone, and the remote desktop gets the whole screen,
  unless "Keep the bar in full screen" is on (package 4.2 below).
- **Overlay mode:** the bar floats centred at its edge (top, bottom, left or right; left and right make
  it a column), at the opacity, over the remote picture, in full screen too. The remote desktop keeps its
  size, and the system bars stay black.
- **Full screen** flips upstream's two app-wide settings, "Hide Status Bar" and "Hide Navigation Bar"
  (Settings, User interface), together: on if either is off, off if both are on. Upstream's own code then
  hides the system bars, and the remote desktop is resized (3.2). With the status bar hidden the session
  also draws under the camera cutout. It is app-wide, not per connection, because the settings are.
- **Back** (`SessionWindow.onBack`, after upstream's own uses of Back: hide the on-screen keyboard if it is
  up, or Alt+F4 if "Use Back as Alt+F4" is on):
  - in full screen it turns full screen off, as the button does (`SessionBar.leaveFullScreen`), whatever
    the mode;
  - otherwise it asks, as before, whether to leave the session running or disconnect it.
- **System bars in full screen.** From Android 12, upstream's `hideSystemBars` uses
  `BEHAVIOR_DEFAULT` instead of `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE` (marked edit). A swipe then
  brings the bars back for real: Home and the shade work at the first swipe, and the first Back is not
  eaten by the bars appearing. The bar puts them away again 5 s later (`HIDE_AFTER_MS`). The bar does
  not come with them. With only one of the two settings on, the timer does not run (it needs both), and
  bars pulled in by a swipe stay until upstream's next `hideSystemBars` call.
- **Seeing the bar in full screen without leaving it** (docked mode): the mouse pointer resting in an 8 dp
  band at the top for 250 ms (hover events still all reach the session), or a call:
  `SessionBar.reveal(cause)` or `revealInFocusedWindow(cause)` (meant for package 5.3, dropped by the owner on 2026-11-26). It then floats over the
  picture and hides again after a button is used, after a press anywhere else (that whole gesture is
  kept from the session, so hiding the bar never clicks on the remote side), or 5 s after it was last
  touched or hovered.
- `freeRDPCore/.../captantan/SessionBarSettings.java` (new): the enums and the per-connection values.
  Three `ConnectionPrefs` fields (a fourth, `bar_in_fullscreen`, came with 4.2), on the "RDP options"
  screen in a "Session bar" category and in the bar's own settings dialog:

  | Key | Values (stored names) | Default | Notes |
  |---|---|---|---|
  | `bar_mode` | `docked`, `overlay` | `docked` | docked: the remote screen is never covered |
  | `bar_edge` | `top`, `bottom`, `left`, `right` | `top` | overlay only (shown for it); docked is always at the top |
  | `bar_opacity` | 30 to 100 (percent) | 85 | overlay only; docked is opaque |

  Test builds before the first release stored `hidden` for docked; an unknown name reads as the default,
  which is docked. Docked uses the top whatever edge is stored (`SessionBar.pickEdge`): in the device run
  the docked bar read as a toolbar, and full screen covered the wish to move it. The code still docks at
  any edge (strip, orientation, mouse band), untested on the device, if that is offered again. The bar's
  dialog shows the edge choice only while overlay is selected; "RDP options" shows it as "Edge (overlay)".
  A session without a saved bookmark (quick connect, a `freerdp://` link) gets the defaults. A change made
  from its bar lasts for that session only (kept in `SessionBarSettings`, keyed by the session). A change
  from a bookmarked session's bar is saved under its bookmark, with its other settings kept. Changing the
  mode in the dialog applies at once, so the remote desktop may resize while it is open.
- `freeRDPCore/.../captantan/SessionBarGestures.java` (new): sees every touch and mouse event of the
  window before its views do, by wrapping the window's `Window.Callback` (in front of AppCompat's own
  wrapper; installed once, in `onCreate` after `setContentView`). Everything is passed on unchanged
  except the mouse reveal and the tap outside above. No upstream view is edited for it.
- **Where it sits.** In `captantan_session_bar_container`, a full-size layer on top of the session views
  in `session.xml`. The layer is padded by what the bar keeps clear of, recomputed at every layout: the
  visible system bars and a desktop window's caption bar (`systemBars()`), the camera cutout, the
  on-screen keyboard, and upstream's key bar when it is up. So it follows rotation, folding, split
  screen, window resizes and the keyboard. It takes the insets from upstream's insets listener before
  they are consumed (`SessionBar.onWindowInsets`). The docked strip is the bar's thickness (117 px at
  44 dp buttons on a 390 dpi phone). It is read from the button size, not from the session view's
  padding: that padding is set one insets pass later, and reading it made the strip pass through wrong
  sizes for a few frames. The keyboards do not change the strip: they lie over the picture, as before.
- **Following the session.** `SessionWindow.show` applies the settings of the session it now shows
  (`SessionBar.onShown`), so a switch in one window takes the other connection's mode and opacity.
  Letting go of a session hides the bar, clears its strip and closes its dialog. Light or dark changing
  rebuilds the bar with the theme's colours, and the system bars follow (`SessionWindow.onUiModeChanged`).
- **Log** (tag `captantan.bar`, INFO), each line naming the window and the session:
  - `applied (shown|settings changed): w<n> s<n> "<title>": mode <m>, edge <e>, opacity <o> %, in full
    screen kept|hidden (bookmark <id> | no saved bookmark)`;
  - `layout: w<n> edge <e> [(docked)], layer WxH at x,y, keeps clear l t r b, buttons <n> dp` (when it
    changes);
  - `docked strip: w<n> l t r b`;
  - `system bars: w<n> in the bar's colour|black, dark|light icons[ (navigation bar dark|light)]`;
  - `system bars (insets): w<n> status bar visible|hidden <now>/<size> px, navigation bar ...`,
    `system bars shown|hidden in w<n> [(full screen)]`, `system bars put away in w<n> (timeout 5 s | ...)`;
  - `full screen on|off in w<n> (button | Back; ...)`;
  - `reveal: ... (mouse at the top edge | <caller's cause>)`, `hide: ... (after <button> | tap outside |
    click outside | timeout 5 s | after settings | the window let go of ...)`;
  - `button: ... <name>`, `settings: ...`, `remote scale: ...` (4.2).
- Upstream files edited (each marked `captantan fork`):
  - `res/layout/session.xml`: `android:visibility="gone"` on the `floating_toolbar` include, and the
    layer `captantan_session_bar_container` (a `FrameLayout`, `match_parent`) after it, last child, so on
    top.
  - `SessionActivity.java`, four places:
    - `hideSystemBars()` is public (the full screen button and the bar call it);
    - in it, the system bar icons are dark when `window.getBar().lightSystemBars()` (was always light);
    - in it, `BEHAVIOR_DEFAULT` from Android 12 (was `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`);
    - in `onWindowInsetsChanged`, the session view's padding adds the docked strip
      (`window.getResizer().getReservedInsets()`), and one line after `setSystemInsets` calls
      `window.getBar().onWindowInsets(windowInsets)`.

  **Merging:** if upstream reworks `hideSystemBars`, keep the two decisions (icon appearance from the
  bar, `BEHAVIOR_DEFAULT` from API 31). If it reworks the scroll view's padding, keep adding the reserved
  strip to it. Without that the docked bar covers the top of the picture: the remote desktop is still
  resized for the strip, but the picture is centred in the whole view.
- Ours, changed: `SessionWindow.java` (the bar, `getBar()`, `onShown`/`onReleased` in `show`, `release`
  and `onSessionEnded`, rebuild on a night-mode change, `onDestroy`, and Back leaving full screen first in
  `onBack`), `SessionResizeController.java` (`getReservedInsets()`; `setReservedInsets` now used),
  `ConnectionPrefs.java` (three fields and getters), `res/xml/captantan_connection_options.xml` (the
  category).
- New resources: `res/layout/captantan_session_bar{,_settings}.xml`,
  `res/drawable/captantan_ic_{fullscreen,fullscreen_exit,zoom_reset}.xml` (the first two are Material
  icons, Apache-2.0; the zoom one is the fork's own drawing), strings in `captantan_strings.xml` (English
  only). Reused: upstream's `ic_keyboard`, `ic_touch_pointer`, `ic_tune`, and 2.2's `captantan_ic_sessions`
  and `captantan_ic_disconnect`.
- **Tried and dropped** (4.1 device run, phone, gesture navigation):
  - **a swipe in from the edge to reveal a hidden bar.** It registered every time, but it sits next to
    Android's Back, Home and shade gestures and is hard to hit consistently when going fast.
  - **Back revealing a hidden bar.** In full screen with transient bars, the first Back only brought the
    system bars in, so a hidden bar took two swipes.
  - **the bar coming and going with system bars a swipe pulled in.** With
    `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE` the app is never told about the transient bars: no insets or
    visibility change, measured. With `BEHAVIOR_DEFAULT` it is told, but the bar appearing with them was
    not wanted.

**For later packages (4.2, 4.3, 5.3, 6.1).** (5.3, key combinations, was dropped by the owner on 2026-11-26; its items below are
kept for a later key combination, should one be wanted.)

- **Adding a button** (4.3's trackpad toggle, say): a `Button` with `style="?attr/materialIconButtonStyle"`,
  an icon and a content description inside `captantan_bar_buttons` in `captantan_session_bar.xml`, in the
  group it belongs to (copy a sibling's attributes), and one `bind(id, "name", hidesAfter, action)` line
  in `SessionBar.bindButtons`. The bar sizes and logs it with the others, and keeps the middle group
  centred.
- **Showing the bar from code** (5.3's key combination, dropped): `SessionBar.revealInFocusedWindow("<keys>")`,
  or `window.getBar().reveal(cause)` for a given `SessionWindow`. It shows a docked-mode bar in full
  screen for a moment, does nothing when the bar is shown anyway, and logs the cause. `hide(cause)`,
  `isShown()` and `leaveFullScreen(cause)` are public too.
- **4.2** is done: "Keep the bar in full screen" and the remote scale menu, see "Session bar: kept in
  full screen, quick remote scale" below.
- **Not in this package**, written down for later:
  - zooming out below the fit (7.x);
  - a key combination (5.3; dropped by the owner on 2026-11-26: the app's UI is reached with Back,
    the bar's buttons and the mouse);
  - a full-screen setting, "true full screen" or "keep clear of the camera" (safe area). Asked for after
    the tablet's cutout hid GNOME's clock: the session draws under the cutout, and only the bar keeps
    clear of it (done in 8.3: "Camera cut-out", default keep clear);
  - full screen in a desktop window (done in 6.1: per window there, see "Window behaviour"). Android makes the window whole-screen without its caption. On
    leaving full screen the window stayed that way for about 7 s on the tablet before restoring, and the
    setting is app-wide;
  - session tabs in a desktop window's caption bar, as a browser has them (6.1, asked for in the device run).

**Trackpad mode** (package 4.3)

A third touch input mode beside upstream's direct touch and touch pointer: the whole session is a
trackpad that moves the remote pointer relatively, as on a laptop (asked for after using Microsoft's
Windows App on the phone, where small remote targets are hard to hit by direct touch).

- **Gestures** (`freeRDPCore/.../captantan/TrackpadInput.java`, new; its class comment is the
  reference):
  - one finger moving moves the pointer by the finger's movement times a speed-dependent gain, divided
    by the session view's zoom (so the pointer moves the same on screen at any zoom); it never jumps to
    the finger;
  - tap: a left click at the pointer, sent 250 ms after the finger lifts (`TAP_WAIT_MS`) unless a second
    touch follows;
  - tap, then tap again within that time: a double click;
  - tap, then touch again and move (or hold still for 300 ms, `HOLD_TO_DRAG_MS`): the left button is held
    until the finger lifts (drag and drop, selecting text). The drag starts where the pointer was; the
    first touch-slop of movement is the threshold, not applied;
  - two-finger tap: a right click at the pointer;
  - two fingers moving together: the mouse wheel, vertically and horizontally, one notch (120) per 40 dp
    of finger travel (`SCROLL_DP_PER_NOTCH`), sent at the pointer. Locked to one axis unless the start is
    clearly diagonal. Natural by default (the content follows the fingers);
  - two fingers moving apart or together: upstream's pinch zoom (`SessionInputManager`'s
    `PinchZoomListener`, fed by a `ScaleGestureDetector` of the gesture's own). Scroll or pinch is decided
    once per gesture, by whichever passes its threshold first (centre moved by the touch slop, or the span
    changed by twice the touch slop and more than the centre moved);
  - a third finger ends the gesture; a drag goes on with its own finger.

  A touch that does not travel beyond the touch slop within 250 ms (`TAP_MAX_MS`) is a tap, and the
  pointer goes back to where it was at the touch. So small movements are applied at once (nudging the
  pointer by a pixel works) and a tap still clicks exactly where the pointer was.
- **Speed.** Gain 0.6 below 60 dp/s finger speed (precise), rising smoothly (smoothstep) to 3.0 at
  900 dp/s and above (`TrackpadInput.gain`), times the per-connection pointer speed in percent. The speed
  is an average over the last samples (each event's history is used, so 120 Hz touch screens give every
  sample). The move log line gives the finger distance and peak speed of every move, to tune the curve.
- **The pointer has to be drawn.** Both hosts send the pointer as RDP pointer updates (shape, hot spot)
  and do not draw it into the picture. `android_freerdp.c` passes the shape to Java
  (`OnPointerSet` / `OnPointerSetNull` / `OnPointerSetDefault`; `Pointer_SetPosition` from the server is
  ignored), and upstream makes it the session view's `PointerIcon`, which Android shows only for a mouse
  or touchpad. A finger shows nothing. So `captantan/TrackpadPointer.java` (new) draws the host's
  current shape at the tracked position, in `SessionView.onDraw` in the view's scaled coordinates (it
  scales with the zoom as upstream's icon does). "Default" draws an arrow of the fork's own; "hidden"
  draws nothing, as the host asked. `SessionHost` keeps the last shape (2.1) and now also tells the
  window when it changes (`SessionWindow.onPointerChanged`).
- **Where the pointer is.** Tracked in `TrackpadInput` in remote desktop pixels, clamped to the desktop,
  per session (a switch and back finds it where it was). It starts at the last place a finger touched in
  direct touch or a mouse pointed, else at the centre, and is sent to the session when the mode is
  turned on or the session connects. When the remote desktop is resized it is clamped again. On a zoomed
  session the view scrolls to keep the pointer 32 dp inside it (`keepInView`); a one-finger drag never
  pans in this mode (the gesture tells the scroll view not to intercept it).
- **Direct touch: a one-finger drag scrolls** (`captantan/DirectTouchDrag.java`, new; asked for in the
  tablet run: on a Windows touchscreen one finger scrolls, and upstream needed two). Upstream's direct
  touch does nothing with a quick one-finger drag when the session fits the window; a finger held still
  for 200 ms (upstream's long press) and then dragged is a mouse drag. With `touch_drag` = `scroll`
  (the default) a finger that travels beyond the touch slop before that long press scrolls what is under
  it instead: the remote pointer moves to where the finger went down (Windows scrolls the window under the
  pointer), the travel becomes wheel notches as in trackpad mode's two-finger scroll (40 dp each, axis
  lock, `touch_scroll` direction), and upstream's detectors get a cancel so no tap or long press follows.
  Everything else stays upstream's: taps, hold-then-drag, two fingers (vertical wheel, pinch zoom), and a
  zoomed-in session, whose drags pan the view (ScrollView2D intercepts them; `DirectTouchDrag` leaves a
  session larger than its window alone). A second finger landing during the scroll ends it and the rest
  of that gesture does nothing. It is reached through `TrackpadInput`'s hook while trackpad mode is off,
  so it needs no upstream edit of its own, and for a finger it acts only while the mode in force is
  direct touch (a stylus's quick drag scrolls in every mode: "Pen input" below).
- **A mouse and a touchpad** are not affected. Mouse and touchpad events leave `SessionView`'s
  touch handling before the hook (upstream's mouse branch). The gestures above are a finger's only
  (`TOOL_TYPE_FINGER`). **A stylus** has its own handling in every touch mode since "Pen input" below
  (it was left to upstream's when this package was built). `SessionBarGestures` gives `TrackpadInput` every mouse and
  touchpad position outside the bar: while a mouse is in use, Android shows its own pointer with the
  remote shape, the drawn one is hidden, and the trackpad goes on from the mouse's place at the next
  touch.
- **The mode switch** (`captantan/TouchModeSwitch.java`, new): the session bar's touch pointer button
  is now the input mode button. It opens a small menu (AppCompat `PopupMenu`, themed by Material) with
  Direct touch / Touch pointer / Trackpad, the current one ticked, and its icon shows the current mode
  (`captantan_ic_touch_direct`, upstream's `ic_touch_pointer`, `captantan_ic_trackpad`; the two new ones
  are the fork's own drawings). A menu rather than a cycling button, so going from direct touch to
  trackpad never passes through the touch pointer; rather than an eighth button, so the bar keeps its
  size and one control stands for one either-or choice (4.2's remote scale menu became the eighth). A choice from the menu is saved under the
  session's bookmark; a session without a saved bookmark keeps it for that session only
  (`SessionBarSettings.save` with a `Consumer`, the same per-session store the bar's settings use). The
  touch pointer is upstream's puck (`SessionInputManager.toggleTouchPointer`): its own close button turns
  it off for the moment, the menu then shows direct touch, and the stored mode is unchanged.
- **Settings** (`ConnectionPrefs`, on "RDP options" in a "Touch input" category):

  | Key | Values (stored names) | Default | Notes |
  |---|---|---|---|
  | `touch_mode` | `direct`, `touch_pointer`, `trackpad` | `direct` | also from the bar's input mode menu |
  | `pointer_speed` | 25 to 300 (percent) | 100 | trackpad mode; multiplies the gain curve |
  | `touch_scroll` | `natural`, `traditional` | `natural` | trackpad's two-finger and direct touch's one-finger scroll |
  | `touch_drag` | `scroll`, `off` | `scroll` | direct touch: a quick one-finger drag scrolls, or does nothing (upstream) |

  The trackpad's wheel direction is its own setting: upstream's app-wide "Invert Scrolling" (which is on
  by default and is what makes a mouse wheel's axis come out right) is not applied to it.
- **The touchpad's two-finger scroll** (a keyboard cover's touchpad, not trackpad mode): it arrives as
  touch events from a mouse source with `CLASSIFICATION_TWO_FINGER_SWIPE` and the
  `AXIS_GESTURE_SCROLL_X/Y_DISTANCE` axes, which `SessionView.handleTouchpadScroll` turns into wheel
  notches. A mouse wheel arrives as `ACTION_SCROLL` with `AXIS_VSCROLL` / `AXIS_HSCROLL`, so the two can
  be told apart. Android applies its own touchpad scroll direction setting before the app sees the
  gesture (`TouchpadInputMapper` hands it to the gestures library as "Invert Scrolling"), so the
  distances already follow the user's choice. Upstream then also applied the app's "Invert Scrolling",
  which reversed it: with the default settings the touchpad scrolled the "old" way. The fork undoes
  the app's setting on this path (marked edit), so the touchpad follows Android's setting. Apps cannot
  read Android's touchpad setting (it is not a public API), and do not need to.
- **Log** (tag `captantan.trackpad`, INFO), each line naming the window:
  - `mode <direct|touch_pointer|trackpad>: w<n> s<n> "<title>" (shown | menu; saved for bookmark <id> |
    menu; this session only): pointer speed <p> %, scroll <natural|traditional>[, pointer at x,y of WxH
    (default arrow | host shape WxH | hidden by the host)][, one-finger drag <scroll|off>]`;
  - one line per gesture: `tap: w<n> left click at x,y`, `double tap: ...`, `two-finger tap: w<n> right
    click at x,y`, `drag (tap, then drag | tap, then hold): w<n> left button down at x,y`, `drag end
    (lifted | gesture ended): ...`, `scroll: w<n> vertical|horizontal|both axes, natural at x,y`,
    `pinch zoom: w<n> from <zoom>`, and at the end of a move `move: w<n> to x,y, finger <d> dp, peak <v>
    dp/s (gain <g>, zoom <z>)`, and in direct touch `drag scroll (direct touch): w<n> s<n> "<title>", <d>
    dp, notches for the finger down <n> right <n> (<natural|traditional>), <finger up | a second finger |
    cancelled>`. No line per move event.
- **Upstream files edited** (each marked `captantan fork`):
  - `SessionView.java`, three places: in `onTouchEvent`, after the mouse branch and before upstream's
    detectors, `if (TrackpadInput.onTouchEvent(this, event)) return true;`; in `onDraw`, after the
    surface is drawn and before `canvas.restore()`, `TrackpadInput.draw(this, canvas);`; in
    `handleTouchpadScroll`, the direction *sent* (`down`, `right`) is XORed with `getInvertScrolling` (one
    line reads it). Only what is sent changes: the loop that drains the accumulated distance must keep
    stepping towards zero by the distance's own sign, or it never ends (the first test build froze the
    app and flooded the host with wheel events that way).
    `TrackpadInput` is found by a view tag (`R.id.captantan_tag_trackpad`) that `SessionWindow` sets, so
    `SessionView` has no new field.

  **Merging:** keep the touch hook after every branch that handles mouse or touchpad events and before
  anything that handles fingers; if upstream adds a finger path in front of its detectors (or in
  `dispatchTouchEvent`), the hook goes in front of it. Keep the draw hook inside the scaled canvas,
  after the picture. If upstream starts drawing the remote pointer for touch itself, or moves pointer
  drawing elsewhere, drop `TrackpadPointer` and use upstream's. If upstream reworks
  `handleTouchpadScroll` or the meaning of "Invert Scrolling", check the touchpad's direction against
  Android's setting again (both settings, both directions) and keep the touchpad independent of the
  app's setting.
- Ours, changed: `SessionWindow.java` (`getTrackpad`, `getTouchModes`, the hooks in `show`, `release`,
  `bind`, `unbind`, `onSurfaceChanged`, `onPointerChanged`), `SessionHost.java` (`showPointerOn`, and the
  window told of each pointer change), `SessionBar.java` (the button's binding, `showTouchMode`,
  `onMouseAt`), `SessionBarGestures.java` (mouse positions to the trackpad), `SessionBarSettings.java`
  (`save` with a `Consumer`), `ConnectionPrefs.java` (four fields and getters),
  `res/xml/captantan_connection_options.xml` (the category), `captantan_ids.xml`, `captantan_strings.xml`.
- **Device runs** (2026-11-26; the full tables are in PR #25), Windows host, phone and tablet:
  - **Trackpad mode:** moves, slow aiming at small targets, tap, double tap, two-finger tap,
    two-finger scroll, tap-then-drag, pinch with the view following the pointer, the mode switch
    and its save, and a reconnect coming back in trackpad mode all worked. The ¼ s click delay was
    found acceptable. Precise final approaches ran at about 500 dp/s, gain 1.9, so the curve's
    middle is in use; fast moves reached the 3.0 top. The numbers were kept.
  - **Touchpad scroll:** the first build froze the app on the tablet's touchpad scroll (see "Upstream
    files edited"). Fixed, it follows Android's direction.
  - **Direct touch:** needing two fingers to scroll felt wrong on the tablet; `touch_drag` came from that
    and worked on both devices.
  - **Not run:** the GNOME host, Android's touchpad setting flipped both ways together with the app's
    "Invert Scrolling".
- **Not in this package**, written down for later: inertia (a fling after a one- or two-finger scroll), smooth
  (sub-notch) wheel deltas, a server-side pointer move (`Pointer_SetPosition`, which `android_freerdp.c`
  ignores), drag lock (lifting the finger during a drag and going on), three-finger gestures, and RDP
  touch input (the multitouch channel, rdpei), so that the host handles touch gestures itself as
  Windows App does. The channel is loaded since "Pen input" below, which sends a pen through it; fingers
  go through it in the touchscreen mode since "Real touch (package 8.4)"; in the other modes they are
  sent as a mouse.

**Pen input**

Asked for after a device run of 4.3: in direct touch the tablet's pen moved the pointer while hovering
and clicked with a tap, as upstream has it, but a pen drag did nothing, and the question was whether the
pen can be sent to the host as a pen.

- **What was found.** An evidence build first logged every stylus and mouse motion event at each stage it
  passes through a session window (`captantan/PenProbe.java`, still there behind a test switch), on the
  tablet (Android API 37), in a full window and in a desktop window:
  - A pen event has source `0x5002` (touchscreen and stylus) and tool type `STYLUS`, with pressure 0 to
    1, tilt, orientation and hover distance. It is never turned into a mouse, in either kind of window.
  - Hover arrives at the view's hover handler, contact at its touch handler. A touch-down is
    `HOVER_EXIT` and `ACTION_DOWN` in the same millisecond, a lift `ACTION_UP` and `HOVER_ENTER` in the
    same millisecond.
  - The side button is only a bit of the button state (`BUTTON_STYLUS_PRIMARY`) while it is held, in the
    air and in contact. There is no button press event for it.
  - Nothing withholds a stroke. Android's stylus handwriting (which, from Android 13, can take a stylus
    drag over a view that takes text) leaves the session view alone: `isAutoHandwritingEnabled()` is
    false for it without the fork doing anything, and whole strokes arrive. So nothing is switched off;
    `PenInput` logs what the platform says once per window, for a device where it differs.
  - Upstream's `ScrollView2D` takes a pen drag to pan the session view when the view is larger than the
    window (zoomed in, or the keyboard is up), as it takes a finger's.
  - Upstream's direct touch did nothing with a quick pen drag for the same reason as with a finger
    (4.3): its detectors wait for a long press before a drag.
  - FreeRDP has a pen API (`freerdp_client_handle_pen`, `client/common/client.c`), used by the X11
    client only. It sends through the input channel ([MS-RDPEI], "rdpei", a dynamic channel), which is
    built into the Android library but was never loaded by the Android client.
  - **Both hosts open the input channel** and announce protocol 3.0 with multipen. Windows takes pen
    events. GNOME Remote Desktop has the channel from version 49, injects touch from it, and its pen
    callback is a stub that returns success: every pen event is dropped. So "the channel is open" cannot
    mean "send a pen". The two can be told apart by the system the host names in its general capability
    set: the Windows host says Windows (1), the GNOME host Unix (4).
- **Two paths** (`captantan/PenInput.java`, new; its class comment is the reference), chosen per
  connection by `pen_mode` and by the host:
  - **A pen** (`pen_mode` = `pen`, the default, and a host that opened the channel, whose protocol version
    has pen events (2.0 or later) and that says it is Windows): hover, contact, pressure (0 to 1024),
    tilt along both axes, the side button as the barrel button and the eraser end are sent as pen
    events, in remote desktop pixels (mapped as `SessionView.mapTouchEvent` does: view pixels divided by
    the zoom, clamped to the desktop). The host does with them what it does with a pen of its own, in
    every touch mode. A stroke asks the scroll view not to take it, so a pen never pans. The host is told
    the pen left 150 ms after a lift, or 60 ms after a hover ends, unless the pen is seen again.
  - **A pointer whose drag scrolls** (everywhere else, and with `pen_mode` = `scroll`): hovering moves the
    remote pointer and a tap clicks (upstream's); a quick drag scrolls what is under the pen, as a
    finger's does in direct touch (`DirectTouchDrag`, same `touch_scroll` direction, whatever `touch_drag`
    says); a pen held still for upstream's long press and then dragged is upstream's drag with the left
    button; a tap with the side button held is a right click where the pen is. This is the same in direct
    touch, touch pointer and trackpad mode: a pen points at a place, so it is not a trackpad finger.
    `TrackpadInput`'s hook hands a stylus gesture to `DirectTouchDrag` in every mode; the trackpad's
    pointer goes on from where the pen was.
- **The native side** (`cpp/captantan_pen.c` and `.h`, new):
  - It keeps its own note of whether the host has opened the channel (PubSub channel events, subscribed
    when the client context is created so they run before FreeRDP's common handlers), behind a lock
    that is also held around every call into the channel. FreeRDP's pen helper asserts that the channel
    is there, so it is never called without it, and a channel that is closing waits for an event being
    sent.
  - `nativeState` gives the Java side the path's conditions at any moment; `nativeDescribe` has the
    session thread read the channel's version and features and the host's system (libfreerdp keeps the
    capability sets the host sent in `FreeRDP_ReceivedCapabilityData`) and log them; `nativePen` queues
    one pen event (`EVENT_TYPE_CAPTANTAN_PEN`, 0x4B03) for the session thread, as the keyboard and
    display events are queued.
  - On the session thread an event becomes one call of `freerdp_client_handle_pen`, in the X11 client's
    order: register once (the tip as pen 1, the eraser end as pen 2 with `FREERDP_PEN_IS_INVERTED`),
    motion while hovering, press, motion, release, `freerdp_client_pen_cancel_all` when the pen leaves.
  - **Pacing.** The channel keeps one state per pen and sends it every 20 ms, so a state set twice in
    that time is sent once: a press followed at once by a motion, or a release by a hover, would never
    reach the host, which then sees a pen that draws without having been put down or stays down for
    good. (The channel guards touch contacts against this, not pens.) After a press or a release the
    next state waits 30 ms (`PEN_FLUSH_MS`): a motion in that time is left out, anything else is held
    back for the rest of it.
  - FreeRDP keeps "pressed" and "hovering" per pen across a channel that closes. Both hosts were seen
    closing the channel and opening it again a few seconds into a session; the pens are started again
    when a new channel is first used.
- **Loading the channel.** `/multitouch` was passed when the bookmark's `pen_mode` is `pen`; since
  package 8.4 it is passed for every connection (see "Real touch"). It loads the rdpei plugin; the host
  then opens the channel or does not. The client sends nothing through it but pen events and, in the
  touchscreen mode only, touch contacts, so fingers in the other modes, mice and touchpads go as before.
- **Setting** (`ConnectionPrefs`, on "RDP options" in the "Touch input" category):

  | Key | Values (stored names) | Default | Notes |
  |---|---|---|---|
  | `pen_mode` | `pen`, `scroll`, `always` | `pen` | `pen`: a pen where the host takes one, else as `scroll`. `scroll`: a pointer whose drag scrolls (until 8.4 the input channel was then not asked for). `always` (8.4): a pen on every host that opened the channel, whatever system it names |

- **Log** (tag `captantan.pen`, INFO; windows and sessions by number, never by title):
  - `connect: bookmark <id>, pen mode <pen|scroll|always>, touch mode <mode>: the input channel is asked
    for (/multitouch)` (since package 8.4 it names both modes and the channel is always asked for; before,
    `pen mode <pen|scroll>: ... | is not asked for`);
  - from the native side `channel: the host opened the input channel (...)`, `channel: the input channel
    was closed`, `channel: input protocol <v>, features <f>, pen events <yes|no>, host system <name>
    (<major>/<minor>)`, `channel: the host has not opened the input channel`, and `pen registered: the
    tip | eraser end, as pen <n>`;
  - `path: w<n> s<n>: as a pen (...) | a pointer whose drag scrolls (<why>)` whenever a session's path
    changes; `stylus: ...` once per stylus device; `handwriting: ...` once per window;
  - one line per stroke (`stroke: ... tip|eraser[ with the side button], <n> events, <d> px in the view,
    pressure up to <p> of 1024, lifted|cancelled`), per drag scroll (`drag scroll (pen): ...`) and per
    `side button tap: ... right click at x,y`. No line per move.
  - `adb shell setprop log.tag.captantan.pen.probe DEBUG` before the window opens turns on `PenProbe`:
    every stylus and mouse motion event at the window's callback and at the view's listeners, runs of
    moves as one line. No keys and no text.
- **Upstream files edited** (each marked `captantan fork`):
  - `LibFreeRDP.java`, in `setConnectionInfo(Context, long, BookmarkBase)` after `args.add("/disp")`:
    `if (PenInput.wantsChannel(context, bookmark)) args.add("/multitouch");`.
  - `android_freerdp.c`: the include, `captantan_pen_new(instance)` in `android_client_new` before
    `captantan_disp_new`, `captantan_pen_free(instance)` in `android_client_free`. `android_freerdp.h`:
    the `captantanPen` pointer in `androidContext`.
  - `android_event.c`: the include, a case in `android_process_event` and one in `android_event_free`.
    `cpp/CMakeLists.txt`: the two new files.
  - `SessionView.java` is not edited: `PenInput` sets the session view's touch and hover listeners
    (which upstream does not use) and passes on what it does not take.

  **Merging:** see the checklist under "Merging a new upstream release".
- Ours, changed: `TrackpadInput.java` (a stylus gesture goes to `DirectTouchDrag` in every mode,
  `onPointerAt`, `getInstance`, the desktop's size), `DirectTouchDrag.java` (a stylus's drag always
  scrolls), `SessionWindow.java` (owns the `PenInput`), `SessionBar.java` and `SessionBarGestures.java`
  (events to the probe), `ConnectionPrefs.java` (the field and its getter), `TouchMode.java` (a comment),
  `res/xml/captantan_connection_options.xml`, `captantan_strings.xml`.
- **What each host does:**
  - **Windows:** opens the channel (protocol 3.0, multipen) and takes the pen as a pen: a pen cursor
    while hovering, strokes with pressure in a drawing application, the side button as the pen's barrel
    button (a right click). With `pen_mode` = `scroll` the pen is a pointer there too.
  - **GNOME Remote Desktop 49 or later:** opens the channel and drops pen events, so the pen is a
    pointer whose drag scrolls, unless `pen_mode` is `always` (8.4), which sends it as a pen and the host
    then gets nothing from it. Before 49 there is no channel and the pen is a pointer in every mode.
- **Device runs** (2026-11-26, the tablet; the phone has no pen; the table is in the pull request):
  - Evidence build: see "What was found".
  - The build with the behaviour: on the Windows host hover, tap, strokes with pressure in a drawing
    application, the side button, in each touch mode, in a full window and a desktop window, and both
    values of `pen_mode`; on the GNOME host hover, tap, the quick drag that scrolls, the held drag and the
    side button's right click. Fingers and the keyboard cover's touchpad were rechecked with the channel
    loaded: as before, and Windows showed no touch feedback. All of it was reported as working.
    The log of the first part of the run agrees (pen registered, about 25 strokes with pressure up to 814
    of 1024, none cancelled; drag scrolls on the GNOME host; the path following a switch of sessions in
    one window).
  - **Not run:** the eraser end and tilt in an application that shows it (the pen has no eraser end;
    tilt is sent but nothing was looked at that uses it), a host older than GNOME 49, a second pen, a
    stylus on another device.
- **Not in this package**, written down for later:
  - real touch, so that the host handles finger gestures itself: built in package 8.4 ("Real touch"),
    as an input mode of its own;
  - a pen on GNOME: its pen callback is a stub until libei can submit pen events (read again on
    2026-12-02 on GNOME Remote Desktop's main branch: `input_pen` in `src/grd-rdp-dvc-input.c` still
    returns success and drops the event; libei's main branch has gained an `ei_stylus` interface that the
    host does not use yet). The "says it is Windows" test is in `PenInput.asPen` (the native side only
    reports `CAPTANTAN_PEN_STATE_WINDOWS`); since 8.4 `pen_mode` = `always` leaves it out, so a host that
    starts injecting pens needs no new build: choose "Always a pen" for it;
  - rotation (the pen's twist) is not sent: the tablet's pen does not report it;
  - the flags the client announces to the host (`CS_READY`: touch visuals and so on) are FreeRDP's
    defaults.

**Session bar: kept in full screen, quick remote scale** (package 4.2)

The two things left over from the session bar's docked mode (4.1): a docked bar that stays in full
screen, and a button that changes the remote scale (3.3) during a session.

- **Keep the bar in full screen** (`bar_in_fullscreen`, off by default; docked mode only). On, full
  screen hides the system bars only: the docked strip stays at the top, opaque, and the remote desktop
  is sized to the rest, exactly as outside full screen (`SessionBar.docked()` is true in full screen
  too). Off, full screen is 4.1's. In detail:
  - **Cutout and corners.** The bar's buttons keep clear of the camera cutout and of the screen's
    rounded top corners; the strip paints behind both in the bar's colour. In portrait the bar sits
    below the cutout, and the strip passed to `setReservedInsets` is the bar's thickness plus the
    cutout (the session view is not padded for the cutout in full screen), so the picture starts
    below the bar. In landscape the cutout is beside the bar, which starts after it. The corners are
    read from `WindowInsets.getRoundedCorner` (Android 12 and later): where a top corner reaches down
    to the bar's top row, that end of the bar is pushed in (`SessionBar.keepClearOfTopCorners`). The
    remote desktop still draws under a cutout beside it, as in 4.1's full screen: the "safe area or
    true full screen" setting is still for later (8.3 built it: "Sweep (package 8.3)").
  - **System bars a swipe pulls in** lie over the bar (and the picture) until they are put away after
    5 s, as in 4.1; the bar does not move for them, so the remote desktop is not resized twice per
    swipe. For a bar kept in full screen the bar places itself from the cutout and caption insets
    only. The status bar then lies over the strip and gets dark icons when the bar's colour is light;
    the navigation bar lies over the picture and keeps light icons (`SessionBar.lightNavigationBar`).
  - **Back** still leaves full screen first. A bar kept in full screen is never "revealed": no 5 s
    timeout, no hide after a button, no mouse dwell (it is shown already).
  - **Changing it during a session** (the bar's settings dialog, a switch under the mode, shown for
    docked) takes effect at once: in full screen the strip comes or goes and the remote desktop gets
    one layout request for the new size after the usual 400 ms. On "RDP options" it is a switch in
    the "Session bar" category, enabled only while the mode is docked.
  - **Also fixed by it** (with the option off too): with only "Hide Status Bar" on (not full screen),
    the docked bar sat below the cutout but its strip did not include the cutout, so it covered that
    many pixels of the picture. The strip now always reaches down to the bar's bottom
    (`thick + max(0, bar top - what the session view is padded for at the top)`, the latter from
    `SessionResizeController.getSystemInsets()`), which is the bar's thickness whenever the bar sits
    right below what the session view is padded for, so nothing changes in the usual cases.
- **Remote scale menu** (`freeRDPCore/.../captantan/RemoteScaleSwitch.java`, new). *Since package 5.2 a
  row of chips in the bar settings sheet; the button and `captantan_ic_remote_scale` are gone (see
  "System-key capture" below). What follows is 4.2's version.* A bar button in the
  middle group (reset zoom, remote scale, bar settings) with a Material icon ("format_size",
  Apache-2.0, `captantan_ic_remote_scale`). It opens an AppCompat `PopupMenu`, like the input mode
  menu: "Automatic (175 %)" with what Automatic gives in this window, then the steps 100 % to 500 % from
  `captantan_remote_scale_entries` / `_values`, and "Custom (160 %)" only while the setting is Custom
  (its percentage is set in "RDP options"). The value in force is ticked; the button's tooltip and
  content description say the percent in force.
  - A choice is saved as the bookmark's `remote_scale` (its other settings kept), so it is there after
    a reconnect and in the bookmark editor, and the window asks the server again at once:
    `SessionResizeController.askAgain(cause)` (new, public) restarts the usual 400 ms settle wait,
    then one request goes out with the viewport's size and the new scale. Nothing is skipped as "same
    size": every request carries the scale, and the native side skips a layout only when its size
    *and* scale equal the last one sent (or the session's own). Both hosts apply a scale-only layout
    without a reconnect (3.3).
  - **Quick connect** (no saved bookmark): the choice applies to that session only, kept in
    `SessionBarSettings`' per-session store like the bar's other settings and the input mode. For
    that, the controller reads the scale for the session, not the bookmark
    (`RemoteScale.desktopPercent(context, SessionHost, dpi)`, new). The native side keeps the scale
    in the session's settings (3.3), so the session's own reconnects keep it too.
  - **A `freerdp://` link** has the scale of its own arguments: the button is shown but disabled, so
    the bar does not change shape between sessions in one window.
- **The bar is fuller.** Eight buttons now. Docked, the gaps give the smaller outer group (input, two
  buttons) the width of the button it lacks against the right group (three), so a full-size bar needs
  9 x 44 dp + 2 x 4 dp + 2 x 2 dp = 408 dp (7 buttons: 364 dp). The phone's narrowest screen, the
  cover screen in portrait, is 1080 px at 390 dpi = 443 dp, so the buttons stay at 44 dp there. Below
  408 dp (split screen, a small desktop window) they shrink towards 4.1's 32 dp floor as before, only
  sooner. If that is too small in use, the proposal is to fold reset zoom and remote scale into one
  "view" menu (7 buttons again, 364 dp) rather than shrink further.
- **Settings** (`ConnectionPrefs`, new key):

  | Key | Values | Default | Notes |
  |---|---|---|---|
  | `bar_in_fullscreen` | boolean | `false` | docked only; in the bar's dialog and on "RDP options" |

  `ConnectionPrefs` got a `BoolField` for it (stored with `putBoolean`; a value of another type reads
  as the default), and the "RDP options" data store (`ConnectionOptions.Draft`) reads and writes
  booleans, so a `SwitchPreferenceCompat` edits any `BoolField` by its key. The remote scale menu writes
  the existing `remote_scale`.
- **Log** (tag `captantan.bar`): `applied` and `settings` lines say `in full screen kept|hidden`;
  `remote scale: w<n> s<n> "<title>": <stored name> (<percent> % in this window; saved for bookmark
  <id> | this session only)`; the `system bars` line names the navigation bar when its icons differ.
  Tag `captantan.resize`: `ask again w<n>: s<n> "<title>" (remote scale <name> (<percent> %) from the
  session bar)`, then the usual `request #n` line with `scale <desktop>/<device> (<name>)`.
- **Upstream files edited** (each marked `captantan fork`):
  - `SessionActivity.java`, in `hideSystemBars`: the navigation bar's icon appearance comes from
    `window.getBar().lightNavigationBar()` (was `lightSystemBars()` for both bars; an edit of 4.1's
    marked line).
- Ours, changed: `SessionBar.java` (`docked()`, the setting, the dialog switch, the scale button,
  `showScale`, the layout's insets and corners and the strip's height, `lightNavigationBar`),
  `SessionBarSettings.java` (`save` takes the new setting), `SessionResizeController.java`
  (`askAgain`, `getSystemInsets`, the scale read for the session), `RemoteScale.java` (the
  `SessionHost` overloads, `percent()`), `ConnectionPrefs.java` (`BoolField`, the field and its getter),
  `ConnectionOptions.java` (booleans in the data store), `ConnectionOptionsFragment.java` (the switch
  enabled for docked), `TouchModeSwitch.java` (a comment), `res/layout/captantan_session_bar{,_settings}.xml`,
  `res/xml/captantan_connection_options.xml`, `captantan_strings.xml` (the remote scale and bar notes say
  what the new controls do).
- **Device runs** (2026-11-26; the table is in PR #27). On the phone (inner and cover screens), GNOME host:
  - **Kept in full screen:** one layout request per change, whether full screen is entered or left,
    the switch is flipped in full screen, the phone is folded or unfolded, or it is rotated. Switching
    it on outside full screen sent nothing.
    - Strips: 277 px in portrait (the bar plus the cutout) and 117 px in inner-screen landscape, with the
      buttons 85 px clear of both rounded corners. On the cover screen in landscape the buttons kept
      clear of the cutout on the left.
    - The buttons stayed at 44 dp on the cover screen in portrait (all eight fit).
    - Back left full screen. A swipe-in of the system bars over the bar caused no resize; they went
      away after 5 s.
  - **Option off:** full screen with the bar hidden as before (one request, the whole screen).
  - **Remote scale:** 125 %, 300 % and 175 % were each one request with the same size and the new scale,
    applied without a reconnect, and the bookmark editor showed the last choice.
  - **Still working:** overlay mode, trackpad mode, the input mode menu.

  On the tablet, GNOME and Windows hosts:
  - **Kept in full screen:** a 114 px strip (the bar plus the 29 px cutout), one request per change on
    both hosts. That covered the switch and the mode flipped in full screen and outside it, and a new
    window for a session that already had the size (skipped as the last layout sent).
  - **Option off and overlay mode:** as before.
  - **Remote scale:** "Automatic" gave 125 % at 280 dpi; then 300 % and 175 %, each without a reconnect.
  - **Reported after the log stopped (no log):** the scale menu on the Windows host, trackpad mode,
    the input mode menu and a reconnect.
  - **Not run:** the phone on the Windows host.
- **For later packages.**
  - **A bar button with a menu:** copy `RemoteScaleSwitch` or `TouchModeSwitch` (a `PopupMenu`
    anchored on the button, closed by the bar in `onShown`/`onReleased`/`rebuild`/`onDestroy`, the
    choice saved with `SessionBarSettings.save(context, host, Consumer)`, then `hide("after ...")`).
  - **Asking the server again** for anything that changes what a request carries but not the
    viewport: `window.getResizer().askAgain(cause)`.
  - **Safe area / true full screen** (deferred; built in 8.3 as described here, through upstream's
    safe-area padding): the bar already keeps clear of the cutout; the
    setting would subtract the cutout from the viewport (`setSystemInsets`) and pad the session view
    by it, and then a kept bar's strip needs no cutout of its own (the formula above gives that by
    itself, since the session view would be padded for it).
  - **A bar kept in full screen at another edge** (the code docks at any edge, untested): the corner
    and cutout handling here is for the top only.

**System-key capture** (package 5.2)

While a session window has focus, Android's system shortcuts (the Meta key alone, Meta+letter,
Alt+Tab, Ctrl+Esc, Alt+F4, ...) go to the remote machine as real key down and key up on 5.1's path
(`PhysicalKeyboard`), instead of Android acting on them.

- **Mechanism.** Android 16 QPR2 (API 36.1) lets a focused window ask for keyboard capture
  (`WindowManager.LayoutParams.setKeyboardCaptureEnabled`, applied with `Window.setAttributes`). It needs
  the normal-level permission `android.permission.CAPTURE_KEYBOARD`; without it, Android ignores the
  request silently. Every call is behind `KeyCaptureController.isSupported()`
  (`SDK_INT >= 36 && SDK_INT_FULL >= BAKLAVA_1`), so the app runs as before on API 29 to 36.0, where
  the keyboard accessibility service (upstream's, off unless enabled in Android's settings) stays the
  only way to get these keys.
- `freeRDPCore/.../captantan/KeyCaptureController.java` (new), one per `SessionWindow`. Capture is set
  while the window has focus, is started, shows a connected session, and capture is wanted. It is
  cleared as soon as one of these stops holding: a dialog, menu or other window takes focus, the
  session is released, or the window stops or closes. Android itself applies capture to the focused
  window only, so with two windows side by side each one captures only while it has focus.
- **Focus hook:** none new. `SessionActivity.onWindowFocusChanged` already calls
  `SessionWindow.onFocusChanged` (package 2.1), which now also tells the controller.
- **The setting** (`ConnectionPrefs`, new key, per bookmark):

  | Key | Values | Default | Notes |
  |---|---|---|---|
  | `key_capture` | boolean | `true` | "RDP options", new category "Keyboard"; the bar button; the bar settings sheet |

  The bar button and the sheet save it with the bookmark (`SessionBarSettings.save`; for quick connect,
  for that session only). The key is permanent once released.
- **The bar.** A capture button (Material "keyboard_command_key", Apache-2.0,
  `captantan_ic_key_capture`; struck through when off, `captantan_ic_key_capture_off`) at the end of the
  left group. It is shown only while a physical alphabetic keyboard is attached
  (`KeyCaptureController.findKeyboard`, kept current by an `InputDeviceListener` while the window is
  started), so a phone without a keyboard keeps the narrower bar. Below API 36.1 it is disabled and its
  description says why. To make room, reset zoom went back on the bar in 4.2's remote scale slot, and the
  remote scale became a row of filter chips in the bar settings sheet (`captantan_scale_chip.xml`,
  `RemoteScaleSwitch.fill`), above the new capture switch. A choice still saves `remote_scale` and asks
  the server again at once, and the sheet stays open. `captantan_ic_remote_scale` and the scale button
  were removed. Docked, the middle group is centred only if that does not shrink the buttons below 44 dp
  (`SessionBar.layout`). Hidden buttons are no longer counted as buttons (`shownButtons`).
- **Upstream files edited** (each marked `captantan fork`):
  - `aFreeRDP/src/main/AndroidManifest.xml`: `<uses-permission android:name="android.permission.CAPTURE_KEYBOARD" />`
    in the fork's own permission block (2.3's). It goes in the app module rather than the core library,
    because that block is already ours: upstream's permission list in the core manifest stays
    untouched, and a merge conflicts at most with our own lines. **Merge:** keep the line. If upstream
    declares it itself, drop ours.
  - Nothing else. `SessionActivity` is not edited: Escape arrives as Escape (see below), so the
    Back-with-scan-code-1 case needed no fix here.
- Ours, changed: `SessionWindow` (the controller and its hooks), `SessionBar` (the button, the sheet's
  chips and switch, `shownButtons`, the centring rule), `RemoteScaleSwitch` (chips in place of the menu),
  `ConnectionPrefs` (`KEY_CAPTURE`), `captantan_session_bar{,_settings}.xml`,
  `captantan_connection_options.xml` and `captantan_strings.xml`.
- **Escape.** While capturing, Android keeps a long press on Escape for itself: it is the user's way
  out. On the tablet the first Escape press of a capture showed Android's own message explaining the
  long press (once, not on every press). Holding Escape left the session window: the session stayed
  connected, and capture came back on when the window got focus again. Ctrl+Esc shows the same message.
- **Keys by mechanism** (tablet with the keyboard cover, GNOME host, capture on, service off;
  full window and desktop window gave the same results):

  | Keys | Window capture (API 36.1+) | Android keeps it | Accessibility service (any API) |
  |---|---|---|---|
  | Meta alone | to the remote | | to the remote (5.1) |
  | Meta+L | to the remote (locks the remote session) | | not measured |
  | Meta+Enter | to the remote | | not measured |
  | Alt+Tab (held, Tab ×3) | to the remote | | to the remote (5.1) |
  | Meta+E | nothing visible either side (the GNOME host has no binding) | | not measured |
  | Ctrl+Esc | Android's capture message | | not measured |
  | Ctrl+Space | to the remote while Android's language shortcut is off (no visible effect on GNOME) | while Android's keyboard-language shortcut is on | not measured |
  | Meta+D | | yes (the tablet's desktop) | not measured |
  | Meta+H | | yes (the tablet's home screen) | not measured |
  | Escape held | | yes (leaves the window) | |
  | Home, Overview, power, volume | | yes (Android's docs) | |

  No modifier was left stuck after any of them. Below API 36.1 the "window capture" column is empty, and
  only the service gets these keys.
- **What can never be captured:** whatever Android keeps for itself, as listed above (Meta+D, Meta+H,
  the long press on Escape, Ctrl+Space while it switches Android's keyboard language, and the system
  buttons). Android publishes no list, so a new Android version may keep more or fewer keys.
- **Lone modifier.** When Android takes a chord (Meta+D, Meta+H), the remote side has seen Meta down
  but not its partner. Both of those leave the window. On focus loss 5.1 releases what is down with a
  Ctrl tap in front of the Meta key up, so the remote side does not open its Start menu or Activities
  view. A chord that Android swallowed without the window losing focus would leave a lone Meta tap on
  the remote side; none was seen. This is not handled further.
- **No double sends with the service on.** The service filters keys before any window gets them and
  hands the ones it consumes to the focused session (2.1), so a consumed key never reaches the window.
  Not re-measured in this package (see "Not run").
- **Log** (tag `captantan.keys`, INFO; no per-key lines, those stay at DEBUG as in 5.1):
  - once per window and session: `key capture: w<n> s<n> "<title>" mechanism <window keyboard capture
    (API 37.0, ...) | none from the window (<why>)>; the keyboard accessibility service is on|off;
    setting key_capture on|off; physical keyboard attached|none`;
  - each change: `key capture on|off: w<n> s<n> "<title>" (<cause>)`, with the causes focus gained,
    focus lost, window stopped, session released, session ended, session bar button, session bar
    settings;
  - `key capture wanted|not wanted: w<n> (<cause>, saved for bookmark <id> | this session only)`;
  - `physical keyboard attached|gone: w<n> (<cause>): the bar shows|hides its capture button`.
- **Device run** (2026-11-26, test builds of this package; the table is in the PR):
  - **Tablet** (API 37.0, keyboard cover, GNOME host), full window and desktop window: the key table
    above, and the Escape message and long press as described.
  - Capture followed focus between two session windows, and between the session and its menus and
    dialogs. The bar button and the sheet switch turned it off and on and saved it. The on-screen
    keyboard, menus, trackpad mode and pen input worked as before.
  - **Phone** (API 37.1): the bar. The capture button appears when the Bluetooth keyboard connects and
    goes when it disconnects. Reset zoom is on the bar and the scale chips are in the sheet. Capture
    went on at focus.
  - **Not run:** the key list on the phone, Alt+F4, the accessibility service turned on together with
    capture, a Windows host, and a device below API 36.1.
- **For a key combination** (package 5.3, dropped by the owner on 2026-11-26; kept should one be wanted later):
  - `KeyCaptureController.inFocusedWindow()` returns the focused window's controller, or null;
  - `isCapturing()` says whether capture is set on the window now;
  - `isWanted()` gives the setting in force for the session;
  - `setCapture(on, cause)` changes it for this session only (not saved), and `toggle(cause)` flips it;
  - `setSaved(on, cause)` does what the bar does;
  - `isSupported()` and `isKeyboardAttached()` for the UI.

  A combination meant for the app has to be one that capture does not swallow. Anything Android keeps
  (above) never reaches the app either. Keys that arrive go to `PhysicalKeyboard` and so to the remote,
  unless a key combination takes them first.

**Window behaviour** (package 6.1)

Session windows behave as desktop windows: each is labelled with its connection, connects at the size it
really gets, comes back where it was, and has a full screen of its own. Session tabs in the caption bar
and a one-window default are the next package, not this one.

- **Window titles.** `SessionWindow` sets the task's label (`Activity.setTaskDescription`, a label
  only) to the title of the session the window shows, and back to none (the app's name) when it shows
  none; a switch sets it once (posted). `dumpsys activity activities` shows it per task
  (`taskDescription: label="..."`). **On the tablet the system does not show it:** its caption bar,
  taskbar and Recents all say the app's name ("RDP debug" for the test build), measured. It is kept
  because it costs nothing and other launchers and Recents implementations read it; showing the
  connection in the caption bar is for the tabs package (drawing in the caption area).
- **The connect size in a desktop window.** A desktop window gets its caption bar after its first
  layout (3.3), and the size of a new connection was taken at that first layout. Now
  `SessionWindow.start` hands the connect to `SessionResizeController.connectWhenSized`: in a desktop
  window whose caption bar is not there yet the connect waits for it, at most `CAPTION_WAIT_MS` =
  300 ms (then it goes on, so a connect never hangs on insets that do not come), and the size is taken
  again right before connecting in every case (which also covers a permission question that came in
  between). Outside desktop windowing nothing waits. Chosen over subtracting a caption height because
  it needs no edit to `SessionActivity` at all (`connectWithTitle`'s body is already
  `window.start`) and needs no guess at a height that is only known once it arrives.
  - **How the caption bar arrives on the tablet:** not as a caption bar inset. Android lays the
    content out below it, so the root view is shorter than the window (1201 then 1131 px, 70 px, two
    to twenty ms later). The controller counts both: the caption bar inset
    (`WindowInsets.Type.captionBar()`, Android's documented way) and a root view shorter than the
    window's bounds.
- **Window bounds.** `captantan/WindowBounds.java` (new). Per saved bookmark, the state value
  `window_bounds` in `ConnectionPrefs` (see the table): written when a desktop window that shows the
  bookmark's session stops (closed, minimised, hidden) or lets go of it (a switch, "Leave running"),
  only if it changed; used as launch bounds (`ActivityOptions.setLaunchBounds`) when a new window opens
  from a desktop window or from the list in desktop windowing (`SessionLauncher.launch` and
  `openInNewWindow`). Not stored: a window outside desktop windowing, a window that covers the whole
  display (maximised or full screen; the bounds from before are kept, so the next window opens at its
  normal size), quick connects and links (no bookmark: the system places them), below API 30.
  Ignored, with the reason in the log: another display size or density (another display, a rotation,
  a changed display size), a size above the display or below the minimum; a window that fits but lies
  partly off the display is moved onto it. A launch display chosen in upstream's display picker is
  kept in the same `ActivityOptions`.
- **Default and minimum size**: a `<layout>` element on `SessionActivity` (core manifest):
  `defaultWidth` 60 %, `defaultHeight` 75 %, centred; `minWidth` / `minHeight` from
  `captantan_window_min_width` / `_height` (280 x 240 dp: the bar's eight buttons at their 32 dp floor
  need 268 dp). The minimum is in force on the tablet (`dumpsys` shows `minWidth=490 minHeight=420` px
  at 280 dpi) and also applies to split screen. **The default is not:** a new window first gets it
  (1776x1240 px, centred) and Android's desktop windowing then moves and resizes it to its own choice
  (1601x1201 px, cascaded) before the first layout. Launch bounds are honoured as given.
  "Open beside" (`LAUNCH_ADJACENT`) is ignored in desktop windowing, as before: a second window
  without remembered bounds is cascaded by the system.
- **Full screen in a desktop window is the window's own** (`captantan/FullScreen.java`, new; the
  owner's choice on 2026-11-26). Outside desktop windowing full screen is upstream's two app-wide
  settings as before (4.1). In a desktop window the app-wide settings are ignored (a desktop window
  opens out of full screen), and the button and Back hide or show that window's session bar and system
  bars only; the other windows are not touched. The window keeps its bounds. To cover the whole
  display, maximise it with the caption bar's button (on the tablet a maximised window takes the
  whole display and hides its caption), then full screen hides the bar too.
  - **What the "7 s caption-less state" of the 4.1 run was:** not reproduced in this package.
    Hiding the system bars leaves a desktop window at its bounds with its caption bar; the
    whole-display, caption-less window is the tablet's own maximise (seen twice in the first run,
    without the app's button). The likely reading of 4.1's observation is a maximised window.
  - **Tried and removed:** `Activity.requestFullscreenMode` (API 34). On the tablet it takes the
    window out of desktop windowing into the tablet's full-screen mode, and the request to leave is
    refused ("Fullscreen request denied by system policy"), so the window cannot go back; the owner
    had to close it and open it again.
- **Returning to an open session.** A tap on a bookmark whose session a window shows already brought
  that window to the front (2.2, `SessionLauncher.launch`), and one whose session no window shows
  opened it in a window without connecting again. The gap was upstream's display picker
  (`ExternalDisplayManager`), which asked which display to use before that, whenever an external
  display is connected: it now brings the window to the front first. A second connection of the same
  bookmark is never offered: both hosts give one desktop per user, so a second session would take the
  first one's desktop.
- **The system's "New window"** (`android.window.PROPERTY_SUPPORTS_MULTI_INSTANCE_SYSTEM_UI`): not
  declared, and not tried on the tablet. The system offers "New window" by starting the app again
  in a new task. The app's session windows are already separate tasks, one per session, made on
  purpose; a second, empty session window has nothing to show (it closes), and one started from a
  session window's own intent would name that window's live session and take it from the old
  window, which closes (a move, not a new window). On the connection list it would give a second
  list. "New connection" in the switcher and the list
  already open new windows. Samsung's legacy keep-alive meta-data: not added, no device run showed a
  need (the session window handles density and size changes itself since 3.2 and was never
  relaunched).
- **Stored state** (`ConnectionPrefs`, new; per bookmark; permanent once released):

  | Key | Format | Notes |
  |---|---|---|
  | `window_bounds` | `1;<left>,<top>,<right>,<bottom>;<w>x<h>;<dpi>` | format version, window bounds in display pixels (caption bar included), the display's size in pixels and density they were taken on; since 6.2 format version 2, an entry per display (see External displays) |

  It is state, not a setting: kept under the bookmark's prefix with `ConnectionPrefs.getState` /
  `putState`, never on the options screen, kept by `saveAs` (an options save does not drop it), and
  removed by `forget` with the rest when the bookmark is deleted. A new state key goes into
  `ConnectionPrefs.STATE_KEYS`. A later format uses another version and ignores this one.
- **Log** (INFO):
  - `captantan.session`: `window title: w<n> "<title>" (s<n> ...), task <id>` or `... the app's name
    (no session)`; `window bounds stored: ...`, `window bounds not stored: ... covers the whole
    display ...`, `window bounds used for bookmark <id>: WxH at x,y[ (stored ..., moved onto the
    display)], display <id>`, `window bounds ignored for bookmark <id>: <why>`, `window bounds: none
    stored ...`; `bring to front: ... (s<n> ... is open there)` for a tap on an open session's
    bookmark.
  - `captantan.resize`: `connect <s> waits for the caption bar of desktop window w<n> (...)`, then
    `connect size <s>: WxH from w<n> (viewport ...; as first taken | first taken at WxH; <why>)` where
    why is `not a desktop window`, `a desktop window, caption bar N px already in the insets`, `...
    arrived N ms after the first size`, `... no caption bar after 300 ms`, or the window closing during
    the wait; the window's bounds now end the `window` and `configuration` lines (`bounds WxH at x,y`).
  - `captantan.bar`: `full screen on|off in w<n> (<cause>; this desktop window only, ...)` or
    `(...; Hide Status Bar and Hide Navigation Bar, app-wide)`.
- **Upstream files edited** (each marked `captantan fork`):
  - `SessionActivity.java`: in `hideSystemBars` and in `onWindowInsetsChanged`, the two lines that
    read Hide Status Bar and Hide Navigation Bar read `FullScreen.hideStatusBar(this, window)` and
    `FullScreen.hideNavigationBar(this, window)` (and one import). **Merging:** wherever upstream reads
    those two settings in the session activity, read them through `FullScreen` (`window` may be null
    in `onCreate`). Nothing else in `SessionActivity` changed: the connect wait hangs off
    `window.start`.
  - `freeRDPCore/src/main/AndroidManifest.xml`: the `<layout>` element in `SessionActivity`.
    **Merging:** keep it inside the activity; if upstream adds its own `<layout>`, keep one, with our
    minimum.
  - `ExternalDisplayManager.java`: two lines at the top of `launchSessionWithDisplayPicker`
    (`SessionLauncher.bringToFrontIfShown`; since 6.2 `launchFromList`, which calls it outside desktop
    windowing). **Merging:** keep them before any display question.
- Ours, changed: `SessionWindow` (title, bounds at stop and release, the connect hook, the window's own
  full screen), `SessionResizeController` (`connectWhenSized`, the caption check, bounds in the log),
  `SessionLauncher` (launch bounds, `bringToFrontIfShown`), `SessionBar` (full screen through
  `FullScreen`), `ConnectionPrefs` (state keys), `captantan_dimens.xml`, the compile check.
- **Device runs** (2026-11-26, three test builds of this package; the table is in the pull request).
  Tablet (API 37, 280 dpi, desktop windowing), GNOME and Windows hosts; tags `captantan.*` and
  `dumpsys activity activities`:
  - **Two windows side by side:** two session tasks, each with its own bounds; resizing one resized
    only its own session (one request each); key capture followed focus. Titles: set per task
    (`dumpsys`), not shown by the tablet's caption bar, taskbar or Recents (see above).
  - **New connections in a desktop window** (five): before the fix the caption bar was not seen and
    each connect waited the full 300 ms, still at the right size; after it, the caption bar arrived 16
    and 20 ms after the first size, and each connection came up at its final viewport (2054x1404,
    1470x1404) with its first request skipped as `CURRENT_SIZE`: no resize and no reconnect after
    connecting.
  - **Bounds:** a closed window came back at its bounds; one that had been dragged partly off the left
    edge came back moved onto the display; after a switch, the window's bounds went to the session it
    had shown and the next window of the other bookmark opened at the switched window's bounds; a
    maximised window stored nothing and the bounds before it were used next. "Open in new window"
    from the switcher used the bookmark's bounds too. The minimum size was in force.
  - **Full screen:** with hiding the bars alone, only the bar went away (first build); with
    `requestFullscreenMode` the window left desktop windowing for good (second build, removed); in the
    third build, by the owner's word (the log was lost to a wireless adb drop): full screen hid only
    that window's bar, in a normal and in a maximised window, the window stayed in desktop windowing,
    the button and Back left it, and the other window did not change.
  - **A tap on an open session's bookmark** brought its window to the front (`bring to front: ...
    is open there`).
  - **The tablet's full window** (outside desktop windowing): connect, the bar, full screen and Back
    as in release `.8` (owner's word, third build).
  - Phone (API 37, 390 dpi, third build), GNOME host: connect in the one session window ("not a
    desktop window"), at the size below the docked bar (1080x2029; before, the first size was taken
    before the bar's strip, 1080x2146); the bar's buttons; app-wide full screen on with the button
    and off with Back, one request each way. As in `.8`.
  - **Not run:** an external display (none at hand; package 6.2), the system's "New window" (not
    declared), a desktop window below API 34, DeX.

**Session tabs** (package 6.1b)

In a desktop window the open sessions are tabs in the window's caption bar, like a browser's; one
window is the default, and a tab can be ejected into a window of its own. Outside desktop windowing
(the tablet's full window, split screen, the phone) nothing is shown and the session switcher stays the
way to switch.

- **What the tablet's caption bar allows** (measured with a probe build on 2026-11-27, API 37, 280 dpi,
  desktop windowing; the owner's word for what was seen, `captantan.bar` for the numbers):
  - A window that asks for `WindowInsetsController.APPEARANCE_TRANSPARENT_CAPTION_BAR_BACKGROUND`
    (API 35) gets its content laid out under the caption bar: the root view is the window's full
    height, and the caption bar is a real inset, `captionBar()` top 70 px (40 dp), visible. Without the
    flag (6.1) the content was laid out below it and the inset read 0. The inset arrives 14 to 40 ms
    after the window's first layout, as before.
  - `WindowInsets.getBoundingRects(captionBar())` names what the system keeps drawing over it: the app
    icon with its menu at the left (0 to 144 px) and the window buttons at the right (424 px: minimise,
    maximise, full display, close). Everything between is the app's to draw.
  - **Input:** the system takes every touch and mouse press in the caption bar that the app has not
    taken with `View.setSystemGestureExclusionRects`, whether the app's view is clickable or not: a
    clickable view there gets the down and then a cancel, also for a tap that does not move, and the
    window drags. Where the app has taken it, taps and clicks reach the view and the window does not
    drag. This is what Android's desktop windowing guide says too ("Support desktop windowing").
  - The system's caption icons are drawn light over a light strip unless the app also sets
    `APPEARANCE_LIGHT_CAPTION_BARS` (seen in the probe: barely visible).
  - The caption's "maximise" keeps the caption (the window fills the area below the status bar,
    2960x1654 at 0,82); its "full display" button makes the window cover the display (2960x1848) and
    hides the caption bar: the inset is 0, the bounding rects empty.
  - So: tabs in the caption bar, taken from the system's gestures, with empty caption left to drag.
- `freeRDPCore/.../captantan/SessionTabs.java` (new): which window lists which session. Every live
  session is a tab of at most one window, the one that showed it last (`take`, from `SessionWindow.show`):
  a new connection, a switch, an eject, a launch. A window that lets go of a session for another tab
  keeps it. A window that closes hands its tabs to the session window used (focused) last, or, with no
  other window, to none (since 8.1 only a window on the same display, else none); the next session window that opens as the only one takes every session that
  belongs to no window. So closing an ejected window with "Leave running" puts its session back as a
  tab of the remaining window, and Back "Leave running" on the only window and a later launch from the
  list give one window with all the sessions as tabs. Tabs are in the order the sessions started.
- `freeRDPCore/.../captantan/SessionTabStrip.java` (new): the strip, one per window, drawn by the app:
  - **In the caption bar:** under the whole caption bar, its tabs and "+" at the left between the
    system's elements, the session bar's buttons at the right end, both taken from the system's
    gestures; the space between, at least 72 dp, stays the system's, to drag the window. Tabs are 104
    to 240 dp wide and share what is left; "+", the bar's buttons and the switcher are 36 dp. The
    caption's icons are dark while the strip is light. The remote desktop is not touched: it was
    already below the caption bar, so the tabs cost nothing and a tab switch changes nothing in the
    viewport.
  - **Compact** (a narrow window, the owner's choice in the second run): when the window's tabs do not
    fit at 104 dp, the strip shows the shown session's tab alone and the switcher's button (the bottom
    sheet with every session, as outside desktop windowing) before "+"; widened, the tabs come back.
    The first build scrolled the tabs instead, which left pieces of tabs at the edges.
  - **Colours and shape:** the strip has one end of the theme's surface containers (highest in a light
    theme, lowest in a dark one) and the shown tab the other; the shown tab is a pill floating on the
    strip (the theme's medium corners, 5 dp clear above and below), with a press and hover highlight of
    the same shape; the other tabs have no fill, with a short divider between two of them.
  - **Why a pill (the owner's rule, keep it):** a tab joined to what lies below it, as Chrome's tab and
    address bar, is the better style when there is something for the tab to anchor to; Firefox's pills
    feel disjointed from its address bar. Under these tabs there is nothing but the remote picture, so
    the pill is better here. Three builds were compared on the tablet: the first gave the shown tab the
    bar's colour against a near-equal grey (hard to tell which tab was shown); the second ran a stroke
    in the shown tab's colour along the strip's bottom and curved the tab into it, as Chrome's tab
    shape, to give it something to anchor to (looked off without an address bar); the third, the pill,
    was kept. The dividers between inactive tabs stay (the owner: dropping them as Firefox does would
    go the wrong way). If a toolbar ever comes back under the tabs, bring back the joined tab.
  - **A row of its own**, 40 dp, at the top of the window, when a desktop window has no caption bar
    (the full-display state; or a caption bar that is not an inset, below API 35). The viewport leaves
    it out (`SessionResizeController.setTabStripTop`, added to `getReservedInsets` so upstream's
    insets code pads the session view by it); the bar's buttons are in the row too. A new window does
    not show the row while it waits for its caption bar.
  - **The session bar's buttons** (the owner's choice after the first tablet run): in a desktop window
    the session bar is not shown and takes no strip (`SessionBar.inTabStrip`). Five of its buttons are
    on the strip: keyboard, input mode, key capture (only with a physical keyboard, as on the bar),
    reset zoom and the bar's settings, pressed through the bar's own actions
    (`SessionBar.pressOnTabStrip`), with the key capture and input mode icons kept as the bar has them.
    The other three are left out there: the switcher (the tabs are it), full screen (the caption
    bar's maximise and full-display buttons; the bar's per-window full screen of 6.1 did not do what
    the owner expected in a desktop window, and the full-display state is the whole screen), and
    disconnect (a tab's close control). The remote desktop gets the bar's 85 px back. The bar's
    settings sheet says that its place and opacity apply outside desktop windows. Outside desktop
    windowing the bar is as before, with all eight buttons.
  - **Full screen** (the window's own, 6.1): no longer offered in a desktop window. A window that was in
    it already (from its saved state) keeps the bar until Back leaves it; the row of the full-display
    state is hidden then.
  - **A tab:** the connection's name (ellipsised), a progress ring while connecting or ending, the
    error icon while it waits for an answer (certificate, login), a close control (asks, then
    disconnects), a tooltip with the state for the mouse. A tap or click shows it (`switchTo`, no
    reconnect); a long press or right click opens a menu: "Open in new window" (the eject; not for a
    window's only tab) and "Disconnect" (asks). Since 8.1 also "Move to window"; a tab can be dragged
    to another window; a touchpad's or mouse's long press opens nothing (`TabDrag`). A session that ended with an error is not kept as a
    tab: the window shows the next tab and says so as upstream did (a toast), and a session that
    ended in no window is told as in 2.3.
  - **"+"** opens the connection list with its search field, as the switcher's "New connection" (since
    8.1 the window's page, as a "New connection" tab).
  - The controls never take keyboard focus: a physical keyboard keeps typing into the session.
- **One window by default.** "Open new connections" defaults to "In the session window (a new tab in a
  desktop window)" (`this_window`); the three stored values and what they do are unchanged. The
  entries were reordered (the default first) and `this_window` reworded. Since the app's settings
  screen stores each setting's default the first time the app runs, a stored `desktop` cannot be told
  from a choice: at app start, once (`captantan_new_connection_default_moved`), a stored `desktop`
  becomes `this_window`. **A user who had chosen `desktop` on purpose gets the new default once and
  has to choose it again; `this_window` and `new_window` are kept.** With `new_window` or `desktop`
  everything is as in release `.9`: a new connection in desktop windowing opens a window of its own,
  and a tap on a running session in the list moves it into a new window. With `this_window` a tap on
  a session that is a tab of a window brings that window to the front and shows the tab.
- **The eject.** "Open in new window" (`SessionLauncher.openInNewWindow`) opens a window of its own for
  the session, at its bookmark's remembered bounds (6.1). The window it left shows its next tab (to the
  right, else to the left), as a browser does, and closes only if it has none. The same holds when the
  shown session of a desktop window ends (disconnect, failure, the server): the window shows its next
  tab instead of closing. Outside desktop windowing both close the window as before.
- **Which bounds a window keeps** (6.1 stored a window's bounds for every bookmark it showed, which with
  tabs would move the main window to whichever tab it showed last):
  - A *window of its own* (opened with `FLAG_ACTIVITY_MULTIPLE_TASK`: an eject, "Open in new window",
    or the settings `new_window` and `desktop`) stores its bounds for the bookmark it shows, at stop and
    at a release, as in 6.1 (not for a session it loses to another window).
  - The *session window* (the one a plain launch makes or reaches, with the tabs) stores its bounds
    for the app, at stop: `captantan_tab_window_bounds` in the app's preferences, same format as
    `window_bounds`. A plain launch that makes the session window (none is open) in desktop windowing
    opens it there. An open session window is reached as it is (no launch bounds: they would move it).
  - So the main window comes back where it was whatever tab it showed, and an ejected window comes
    back where that connection's own window was.
  - The role is fixed when the window is made and kept in its saved state.
- **Back** in a desktop window with several tabs adds to the question that "Leave running" closes the
  window and the other sessions in its tabs keep running. "Disconnect" ends the shown session, and the
  window shows its next tab. (Since 8.1 Back in a session shows the page, without a question.)
- **The connect that waits for the caption bar** (6.1 review): a second connect in the same window
  within the 300 ms wait no longer replaces the first: the waiting one goes first, at the size of now
  (`connect size ...; a desktop window, another connect started in it after N ms of waiting`).
- **The system's "New window"** (`PROPERTY_SUPPORTS_MULTI_INSTANCE_SYSTEM_UI`): still not declared. With
  tabs a second empty session window would have nothing to show either (a session window without a
  session closes; since 8.1 it shows the page), "+" and the list make new tabs, and the eject makes a second window with a session in
  it. A window with only a tab strip and no session was not built.
- **Stored state** (new, app-wide, in the app's default preferences; permanent once released):

  | Key | Format | Notes |
  |---|---|---|
  | `captantan_tab_window_bounds` | as `window_bounds` (6.1) | the session window's bounds, stored at stop in desktop windowing |
  | `captantan_new_connection_default_moved` | boolean | true once a stored `desktop` was moved to the new default |

  `captantan_new_connection_window` keeps its key and values; its default is now `this_window`.
- **Log** (INFO):
  - `captantan.bar`: `tab strip w<n>: a desktop window, transparent caption bar asked for`; `tab strip
    w<n>: in the caption bar, 70 px high at y 0, from x 144 to 1631, the system's elements [...]; 3
    tab(s) of 200 dp, 380 dp left for dragging (<why>)`, or `a row of its own ... (no caption bar: the
    window covers the display)`, or `none (<why>)`; `tab strip w<n>: taken from the system's gestures x
    A to B`; `tab strip w<n>: caption bar icons dark|light`; `tabs w<n>: 3: s1 "..." (shown), s2 "..."
    connecting, ... (<why>)` at each change; `tab: w<n> switch to s<n> (touch|mouse|pen)`, `tab: ...
    close ...` (the tool read from the event's source, `touchpad` for a touchpad's finger, with the raw
    `(tool N, source 0x...)`: the first build logged mouse clicks as touch), `tab: ... menu of ...
    (long press|right click)`, `tab: ... open ... in a new window`,
    `tab: ... "+"`; `bar w<n>: not shown, its buttons are on the tab strip (<why>)`; `button: w<n> s<n>:
    keyboard (tab strip, mouse ...)`.
  - `captantan.session`: `window open: w<n>, the session window | a window of its own`; `tabs: s<n> is a
    tab of w<n> (was w<m> | was in no window's tabs; shown)`; `tabs: w<n> closed, N tab(s) go to w<m> |
    belong to no window`; `tabs: w<n> takes N session(s) no window had`; `tabs: w<n> shows its tab s<n>
    (s<m>: <why>; not closing)`; `open new connections: desktop -> this_window ...` or `kept ...`; `window
    bounds stored: w<n> (the session window, for the app) ...`, `window bounds used for the session
    window: ...`. `window bounds used for` / `ignored for` now name `bookmark <id>` or `the session
    window`.
  - `captantan.resize`: `viewport w<n>: ... (tab strip row N px)`.
- **Upstream files edited** (each marked `captantan fork`):
  - `res/xml/settings_app_ui.xml`: the `ListPreference` of "Open new connections" (2.2) has
    `android:defaultValue="this_window"` (was `desktop`). **Merging:** keep the default and the entries'
    array names; the values array is ours.
  Nothing else upstream changed: the strip is added to the activity's content view by
  `SessionWindow`, and its row reaches upstream's insets code through the existing
  `getReservedInsets` edit (4.1).
- Ours, changed: `SessionWindow` (tabs, the strip, the next tab on eject and end, the window's role and
  bounds, the Back note), `SessionResizeController` (`setTabStripTop`, `getBarReservedInsets`, the
  connect that waits), `SessionBar` (keeps clear of the row; compares its own strip; not shown in a
  desktop window, its actions shared with the strip, the sheet's note), `SessionLauncher`
  (the default and its move, a launch to the tab's window, the session window's bounds),
  `SessionRegistry` (calls the move at start), `WindowBounds` (the session window's bounds),
  `captantan_strings.xml`, three Material icons (`captantan_ic_close`, `_add`, `_attention`;
  Apache-2.0), the compile check.
- **Tried and dropped:** the probe build's four test zones (`CaptionProbe`, step 1), replaced by the
  strip; a row under the caption bar on every desktop window (not needed: the caption bar takes the
  tabs at no cost to the remote desktop); a visible eject icon on the shown tab (the owner chose the
  menu only); the shown tab in the bar's colour, joined to the docked bar below it (too close to the
  strip's grey; and the bar left the desktop window); a stroke along the strip with the shown tab
  curving into it (in pull request #34's history; see "Why a pill"); scrolling tabs in a narrow window (replaced
  by compact); listing every session no other window shows in each strip, or every session with the
  others marked (the owner chose a window's own tabs).
- **Device runs** (2026-11-27, four test builds after the probe; the table is in the pull request).
  Tablet (API 37, 280 dpi, desktop windowing, the owner's touchpad and touch), GNOME and Windows
  hosts; tags `captantan.*` without `captantan.keys`:
  - **First build:** the stored `desktop` moved to `this_window` at the first start. Three connections
    from the list became three tabs of one window. Tab switches by touch: no reconnect, and every
    resize request after a switch was at the same size and skipped (`CURRENT_SIZE`): no stray resize.
    Close asked first; "+" opened the list and the new connection became a tab. The eject (right
    click, twice) opened the session at its bookmark's bounds and the old window kept its shown tab;
    closing the ejected window with "Leave running" (Back's question and the bar's disconnect
    question) brought the session back as a tab, both times. Maximise, restore and an edge resize:
    one request each. The full-display state: the tabs became the 70 px row and the viewport
    2960x1693 (the bar's 85 px and the row), back in the caption bar on restore. Two windows side by
    side after an eject: each resized its own session and listed its own tabs. The owner: the height
    is right; the shown tab was hard to tell; the bar's full-screen button did nothing in a desktop
    window (no press reached the log); and asked for the bar's buttons in the caption bar.
  - **Second build** (the bar's buttons in the caption bar): the presses came with source `0x2002` and
    tool type finger (the touchpad), so the first build's log had called them touch; now `touchpad`.
    Key capture from the strip. A half-screen window with three tabs scrolled them at 112 dp. The
    tablet outside desktop windowing: one session window, no strip, the bar with its eight buttons,
    its disconnect. The session window opened at its stored bounds (`window bounds used for the
    session window`). The owner: liked it; asked for tighter gaps, a fallback to the switcher in
    narrow windows, and a shown tab that looks attached.
  - **Third build:** a narrow window (three tabs) went compact with 72 dp left to drag, and the
    switcher's button opened the sheet twice. The stroke with the curved tab looked off.
  - **Fourth build:** the pill, kept (see "Why a pill").
  - **"Open new connections" set to "In a new window"** in desktop windowing: a new connection opened
    a window of its own, as in `.9` (the owner's word; no log was taken).
  - **Phone** (API 37, fourth build): with nothing stored the new default was kept (`open new
    connections: kept the default`); one session window, no strip ("not a desktop window"), the docked
    bar and its switcher, two connections each at 1080x2029, below the bar, as in 6.1 and `.9`.
  - **Not run:** an external display (none at hand; package 6.2), DeX.

**Connection statistics** (package 7.1)

A panel of live figures for the session a window shows, like the Windows client's connection
information: opened from a signal-bars button, closed by its own close control, the button again or
Back.

- **Where it opens from:** the session bar's ninth button, in the middle group between reset zoom and
  the bar's settings (groups of 3, 3 and 3; on the phone in portrait nine 44 dp buttons need about
  416 of 443 dp, and the bar's own shrinking applies below that). In a desktop window, the tab strip's
  sixth tool, before the bar's settings. The strip reserves its 72 dp for dragging before the tabs get
  anything (`SessionTabStrip.place`), so the sixth tool takes its 36 dp from the tabs, not from the
  drag area; compact is reached 36 dp sooner. Not in the switcher (not asked for).
- **Narrow desktop windows** (found in the first tablet run, the owner's design): a 607 dp window
  had no room even for compact (the shown tab 0 dp, -6 dp to drag; with 6.1b's five tools it would
  have been 30 dp). Now, when the shown tab cannot get 104 dp and the drag area 72 dp beside "+",
  the switcher and the bar's buttons, the caption bar shows the shown session's title alone, takes
  nothing from the system's gestures (all of it drags the window), and the session bar comes back
  with every button, as outside desktop windowing (`bar w<n>: shown as its settings say ... (a
  desktop window too narrow for the tab strip's buttons)`, `tab strip w<n>: ... the title only, N dp
  is too narrow ... (needs N dp): the session bar instead`). A row of its own (no caption bar) is
  dropped in that case. Widened, the tabs and the strip's buttons come back. The docked bar takes
  its strip from the remote desktop then, as it does outside desktop windowing.
- **Form** (the owner's choice after step 1): a card (`res/layout/captantan_stats_panel.xml`, Material
  card, theme colours) over the top end corner of the session view, 8 dp inside the docked bar and the
  tab strip's row, at most 300 dp wide. It is not modal: nothing in it takes keyboard focus, a touch
  or click on the card stays on the card, and everything around it reaches the session as before. It
  does not resize the remote desktop. It is not remembered (no stored key): a window opens with it
  closed. A bottom sheet was the fallback if the card is in the way.
- **What each row reads** (`captantan/StatsPanel`, `captantan/ConnectionStats`,
  `cpp/captantan_stats.c`):

  | Row | Source | Notes |
  |---|---|---|
  | Round trip | `TCP_INFO` of the connection's socket (`tcpi_rtt`, `tcpi_min_rtt`, `tcpi_rttvar`, `tcpi_total_retrans`) | the device's own kernel, measured on the RDP traffic; the socket is taken from the transport's `TCPConnect` callback |
  | Server's measure | the server's Network Characteristics Result ([MS-RDPBCGR] 2.2.14.1.5): average and base round trip, bandwidth | only if the server sends one; "not reported" otherwise |
  | Graphics | the GFX channel's bytes per codec ID in the last second (`rdpgfx_stats_value_for_index`, FreeRDP 3.27+) | "AVC444", or a mix "AVC444 92 %, ClearCodec 8 %"; "…, idle" when nothing changed |
  | Asked for | the connection's graphics mode (1.4) and the bookmark's GFX and H.264 options, as `LibFreeRDP` applies them | |
  | Frames | the GFX channel's frames ended per second and frames not yet acknowledged | |
  | Decoder | the H.264 decoder of a GFX surface (`freerdp_captantan_h264_decoder`), hardware or software from `MediaCodecList` | |
  | Remote desktop | the session's bitmap size and the remote scale the connection asks for (3.3) | |
  | Received, Sent | `freerdp_get_stats`: bytes of the whole connection, the rate over the last second and the total | |
  | Security | `FreeRDP_SelectedProtocol`, the TLS version and cipher (`freerdp_captantan_tls_info`) | |

  No transport row: this build is always TCP. UDP (`-DWITH_RDPEUDP`, [MS-RDPEMT]) is experimental
  upstream and off here, so every UDP offer of a server is declined; the panel would show a figure
  that never changes. Anything a source does not give reads "not reported"; no figure is guessed,
  and rates are never computed across two sessions, two GFX channels or a reconnect.
- **Measured per host** (2026-11-28, both hosts, tablet and phone; `sources` and the native lines):

  | Source | GNOME host | Windows host |
  |---|---|---|
  | TCP round trip | read at every connect (6 to 18 ms at the handshake), every sample | the same (24 ms at the handshake) |
  | Server's auto-detect | connect time: one bandwidth test, round-trip requests and a result (lowest 2 to 5 ms, average 5 to 8 ms, 50 to 72 Mbit/s); then continuous round-trip requests (2 to 7 a second over three runs) and a result about every 1.3 s | continuous bandwidth tests and round-trip requests from the start (56 requests, 50 tests and 17 results in the first 7 s), and results; its first result reads 400 ms and 512 kbit/s, a starting value, not a measure |
  | GFX | AVC444v2 | ClearCodec and Progressive (this host sent no H.264) |
  | Decoder | MediaCodec, the vendor's hardware decoder on the tablet and the phone | none (no H.264) |
  | Security | RDSTLS after the GNOME host's handover (a redirection: a second TCP connect and a new GFX channel), TLSv1.3 | NLA (extended), TLSv1.3 |

  No row read "not reported" on either host. The GNOME host's handover shows as `tcp: connect 2`
  and `gfx: channel 2 opened`; the panel's rates start again over it. Right after a new GFX channel
  the decoder can read "no H.264 picture yet" for a sample or two (the surface's decoder is made with
  its first H.264 frame, and the lookup skips a busy surface).
- **Live, and free when closed.** While open, the window is started and it shows a live session,
  `StatsPanel` takes one snapshot a second; nothing else. `ConnectionStats.take` returns the last
  sample the session thread took and asks it for the next one (one `EVENT_TYPE_CAPTANTAN_STATS`
  event on upstream's queue, never two at once), so figures are at most a second old, and a session
  thread busy elsewhere gives no new sample (the panel says so after 3 s) rather than an old one with
  a new time. Closed: no timer, no layout listener, no native call. What runs anyway, panel or not:
  the GFX channel's own counters (upstream's), a counter under a lock for each auto-detect request
  the server sends, and a wrapper around `TCPConnect` and `TransportDisconnect` (once per connect).
- **Following the session.** The panel shows the session its window shows: a tab switch or a switch
  through the switcher makes it follow (`panel w<n>: follows s<n>`), with rates starting again. A
  session that ends: in a desktop window with other tabs the panel follows the next tab; otherwise
  the window closes and the panel with it.
- **Thread safety.** `captantan_stats.c` keeps the GFX channel's context from its ChannelConnected to
  its ChannelDisconnected event (the context is freed later, when the plugin is terminated after
  every channel was closed) and reads it under its own lock. The decoder's name is looked up under the
  GFX context's `mux`, which is only tried: a decode in progress keeps the last name. Settings, the
  transport and the socket are replaced by a reconnect or a redirection on the session thread, so
  only the session thread reads them. The socket is forgotten in `TransportDisconnect`, before it is
  closed, and its peer is compared at each read. The Java side calls only on the UI thread and only
  while the `SessionHost` is live: the instance is freed only after the UI thread has seen the
  session end.
- **The libfreerdp addition** (the owner's choice after step 1: the public API cannot say which H.264
  decoder a session got, nor the TLS version and cipher). New, the fork's own:
  `include/freerdp/captantan.h` and `libfreerdp/core/captantan.c` (`freerdp_captantan_h264_decoder`,
  `freerdp_captantan_tls_info`). Edited, each marked: `libfreerdp/codec/h264.h` (a field for the
  MediaCodec codec's name), `libfreerdp/codec/h264_mediacodec.c` (one line copying the name, beside
  1.3's edit), `libfreerdp/core/CMakeLists.txt` (one source line). Merge guidance is under "Merging a
  new upstream release".
- **Android client files edited** (each marked): `android_freerdp.c` (`captantan_stats_new` and
  `_free` in `android_client_new` and `_free`), `android_freerdp.h` (the `captantanStats` pointer),
  `android_event.c` (the include and two cases), `cpp/CMakeLists.txt` (two source lines). Ours,
  changed: `SessionWindow` (the panel, Back closes it first, start, stop, show, end, light and dark),
  `SessionBar` (the `STATS` button), `SessionTabStrip` (the sixth tool), `captantan_session_bar.xml`,
  `captantan_strings.xml`, the compile check. New: `captantan_ic_stats` (Material Icons'
  "signal_cellular_alt", Apache-2.0), `captantan_stats_panel.xml`.
- **Connection settings unchanged.** The client already advertises network auto-detect (FreeRDP's
  default connection type is auto-detect; the Android client passes `/network:auto`), and nothing
  about how a connection is made changed: the IO callbacks are observed, not replaced.
- **Log** (tag `captantan.stats`, INFO; sessions as `s<n>`, never a title, which may be a host name):
  - Java: `panel open: w<n> s<n> (session bar|tab strip)`, `panel closed: w<n> s<n> (its close
    control|the button again (...)|Back|window closed)`, `panel w<n>: follows s<n> (shown|session
    ended|tick)`, `sampling started: w<n> s<n> (...)`, `sampling stopped: w<n> s<n> (panel
    closed|window stopped|shows another session|no live session)`, and once per session shown
    `sources s<n>: tcp round trip yes|no; server's auto-detect N round-trip request(s), N bandwidth
    test(s), N result(s); gfx counters, codecs used [...]; decoder ...; security ...`.
  - Native (every session, panel or not): `gfx counters: found by name`, `gfx: channel N opened` and
    `closed`, `autodetect: the server's first round-trip request (continuous|connect time)`, `... first
    bandwidth test`, `... first network result ...`, `tcp: connect N, session 0x...: round trip X ms`,
    `tcp: TCP_INFO cannot be read`, and at the context's free `summary, session 0x...: the server sent
    N round-trip request(s), ...`.
  - No line per sample or per frame.
- **Also in this package** (6.1b review): `SessionTabStrip` holds the bar's buttons only from API 30,
  where it is ever placed, so a freeform window on API 29 keeps its session bar; the 6.1b block and
  the class comment cite "pull request #34's history" for the stroke build. The card takes a
  mouse's and a touchpad's generic motion and hover events; the session bar's overlay mode (a card
  over the picture too) may let a click fall through the same way: not seen, not checked.
- **Tried and dropped:** reading the transport, the settings and the GFX counters straight from the UI
  thread (settings and transport are replaced on a reconnect); a hook in the GFX path to count frames
  or name the decoder (the channel counts frames itself, and the surface's decoder can be read when
  asked); a decoder row inferred from the device's first H.264 decoder (the owner chose the libfreerdp
  addition so a fallback to OpenH264 shows).
- **Device runs** (2026-11-28, two test builds; tablet: API 37, desktop windowing, touchpad and
  touch; phone: API 37; tags `captantan.*` without `captantan.keys`; the table is in the pull
  request):
  - **First build:** the panel from the bar (tablet full window, phone) and the tab strip (desktop
    window): every row plausible to the owner; it followed tab switches both ways and a session
    that ended (to the next tab); sampling stopped at every close; the phone's bar kept nine 44 dp
    buttons in portrait; several minutes open on a busy session: no slowdown (the owner) and no
    log line per sample. Found: a touchpad click on the close control also clicked the remote
    desktop under it (generic motion and hover events fall to the views behind a view that does
    not take them), the close control's hover highlight was off its icon, and a narrow window left
    the tab 0 dp.
  - **Second build:** the click stays on the card, the highlight is centred, a 318 dp window showed
    the title only with the session bar, and widened it went back to the strip.
  - **Seen in the run, not this package's:** the app crashed once on the tablet when a new intent
    that names no session reached the session window (`SessionActivity.processIntent`, null
    extras, after `SessionWindow.leaveFor` had already let go of the shown session); a follow-up.
  - **Not run:** an RD Gateway (the round trip is then to the gateway), an external display (6.2),
    a reconnect after a network loss with the panel open, API 29.

**External displays** (package 6.2)

Session windows on the tablet with an external display attached: where a window opens, what a move
between displays does to it, and what each display remembers.

- **Measured** (2026-11-28, a log-only build, the tablet with an external display over USB-C, extended;
  `captantan.*` at INFO):
  - The external display is display 8, 2560x1440 at 160 dpi, a presentation display, freeform only
    (desktop windowing cannot be turned off there). The tablet's own display is 2960x1848 at 280 dpi.
    **Unplugged and plugged in again it is display 9**: a display's id is not stable.
  - **A move between displays reconfigures the window, it is not recreated** (the session activity's
    `configChanges` cover it): `changed [touchscreen screenSize density colorMode fontScale]; DISPLAY 0 ->
    8`. The window keeps its size in dp, so its size in pixels follows the density (a 1601 px wide window
    on the tablet is 914 px on the external display), and the font scale goes from 1.0 to 0.9. One resize
    request per move; the automatic remote scale follows (125 % on the tablet, 100 % on the external
    display). Key capture follows the focus, and the statistics and the pen channel go on.
  - The caption bar's inset arrives stale after a move: 70 px (the tablet's 40 dp) for 30 to 50 ms on
    the external display, then 40 px. The strip is placed again when the real one arrives.
  - Unplugging moves the windows to the tablet (reconfigured, the pixel size kept). Plugged in again, the
    system moves them back to the display by itself, under its new id.
  - Upstream's display question (`ExternalDisplayManager`) came at every launch from the list, and **the
    pick was lost** whenever stored bounds were used: `WindowBounds` (6.1) read the launch display under
    `android:activity.launchDisplayId`, while ActivityOptions keeps it as `android.activity.launchDisplayId`
    (a dot), so the options it built again had no display and the window opened on the list's display.
  - **The caption bar after a move had the other display's sizes**: big icons in a thin pill on the
    external display, small icons in a tall pill on the tablet. The tab strip, the session bar, the
    statistics panel and the touchpad took the density once, when they were built; only the caption
    bar's height comes from the system in the new display's pixels.
  - The connection list is recreated when moved to the other display (its `configChanges` do not cover
    it); harmless.
  - Display metrics read through the application's context are wrong while the app's focus is on the
    other display (display 0 read 2560x1440). Read a display through a context made from an activity, as
    `WindowBounds` does; `Displays` logs both and is only a log.
- **Where a window opens** (the owner's choices after the first run):
  - **No display question in desktop windowing.** A tap on a connection opens it for the display the
    list is on (`SessionLauncher.launchFromList`, called first in upstream's
    `launchSessionWithDisplayPicker`). Outside desktop windowing upstream's question stays, its pick
    now kept. (Since 8.1 the list is a window's page: a tap goes through `launchFromPage`, with no
    display question anywhere; another display is "Open on".)
  - **"Open on"** (`captantan/OpenOnMenu.java`, new): while a presentation display is attached, a
    connection's menu in the list has "Open on" after "Connect", with the main screen and each such
    display (the list's own marked "(this screen)"). It opens the connection as a tap would, for that
    display.
  - **"This window" is per display.** Each display has its own session window. A launch for a display
    whose session window is open, or else (the owner's choice after the second run) the window used last
    on that display, which then becomes the display's session window, is handed to that window by the
    app itself
    (`SessionWindow.deliver`, which runs the activity's `onNewIntent` through the window's ports): a
    plain launch would reach whichever of the app's tasks Android finds first. A display without one
    gets a new one, a task of its own (`NEW_DOCUMENT | MULTIPLE_TASK` with the extra
    `com.freerdp.freerdpcore.captantan.session_window`, so it is not taken for a window of its own), at
    the session window's bounds for that display. Outside desktop windowing a launch onto the
    launching activity's own display that no session window takes stays a plain launch.
  - **The eject** ("Open in new window") opens on the display of the window it comes from.
  - **A session shown on another display moves.** A tap in the list (or "Open on") for a session that a
    window on another display shows brings the session to this display: into its session window, or a
    new window as the setting says (the extra `com.freerdp.freerdpcore.captantan.take` lets the window
    take it from the one that shows it, which shows its next tab or closes). On the same display the
    window comes to the front, as before. A notification or a shortcut still brings the window to the
    front where it is.
  - The connection list opens on the display of the window that asks for it ("+" on the tab strip, the
    switcher's links, "Leave running"): Android moves the list's task to that display (seen both ways).
    (Since 8.1 it is that window's page: nothing moves.)
  - A window of its own that a plain launch reaches becomes the session window of its display if that
    display has none (the 6.1b review's rule, now per display); a closed window's tabs go to the session
    window used last on the same display first (`SessionTabs.closed`; since 8.1 only there, else to no
    window).
- **Built again for another density** (`SessionWindow.onConfigurationChanged`): when the density or the
  font scale changes without a recreation (a move between displays), the tab strip is made anew in the
  same place among the content's views (`SessionTabStrip.discard` and a new one), the session bar, the
  key bar, the touch pointer and the statistics panel are inflated again (the same path as a light/dark
  change), and the touchpad's distances (slop, scroll notch, the pointer's arrow) follow.
- **Stored state** (formats of existing keys; the keys are unchanged):

  | Key | Format | Notes |
  |---|---|---|
  | `window_bounds` (per bookmark) | `2;l,t,r,b;WxH;dpi[;l,t,r,b;WxH;dpi...]` | an entry per display, the one written last first, at most 4; a display is known by its size and density |
  | `captantan_tab_window_bounds` (app-wide) | as `window_bounds` | the session windows of all displays share it, an entry per display |

  Version 1 (`1;l,t,r,b;WxH;dpi`, 6.1 and 6.1b, released) is still read, as one entry, and is kept as an
  entry of version 2 at the next write unless the same display's bounds replace it. A release before
  6.2 reads a version 2 value as not readable and lets the system place the window.
- **Also in this package** (no display needed, from the 6.1b and 7.1 reviews):
  - `SessionTabs.closed` hands a closed window's tabs to a window on the same display first.
  - A window that the system destroys without closing it (recreated) keeps its tabs for the window that
    replaces it, which names them in its saved state (`com.freerdp.freerdpcore.captantan.window.tabs`); if
    no window takes them back by the next turn of the UI thread, they are handed on as a closed window's
    (since 8.1 they wait in no window for the window that replaces it).
  - The role of a window of its own that a plain launch reaches follows what it has become (above).
  - The native statistics look up the H.264 decoder only once the GFX channel's mux exists
    (`captantan_stats_gfx_ready`, called from `android_freerdp.c` after upstream's
    `gdi_graphics_pipeline_init`), not on a count of the channel's commands. If upstream's GFX init fails
    before it makes the mux (out of memory), the flag is still set; upstream's own GFX code would fail
    there too.
  - The session bar's card takes presses, clicks and hover on its padding (overlay mode with a mouse or
    touchpad let them fall through to the remote desktop, as the statistics card did in 7.1).
- **Log** (INFO):
  - `captantan.session`: `displays: id 0 (default), WxH px at D dpi (metrics D), WxH dp, max window ...,
    windowing ..., on, 60 Hz, flags 0x...; id 8, ...` at start, `display added|removed|changed: ...` (no
    names: they name the hardware); `launch from <activity> on display N: <session> opens in a new
    window | the session window w<n> | the window used last there, w<n> | a new session window | the session
    window on display N (setting
    ..., asked display ..., session windows [w1 on display 0, ...])`; `display question not asked
    (desktop windowing): ...`; `open on display N: ...`; `move: s<n>, shown in w<n> on display A, goes to
    display B (...)`; `launch handed to w<n> (display N): ...`; `list asked for from ...`; `list:
    created|shown on display N, bounds ...`, `list: configuration changed, DISPLAY a -> b, ...`; `window
    open: ..., on display N, bounds ..., task N`; `window closed: w<n> (display N, finishing ...)`;
    `window role: w<n> is the session window of display N now | stays a window of its own ...`; `tabs:
    w<n> destroyed without closing ...`, `tabs: w<m> takes back N tab(s) of w<n> (recreated, display N)`,
    `tabs: ... go to w<m> (display N, the same display | no session window on display N)`; `window bounds
    stored: ... (<why>; display N, WxH at D dpi)`, `window bounds used for ...: ..., display N (WxH at D
    dpi, N display(s) remembered)`, `window bounds ignored for ...: none stored for display N (...);
    stored for ...`; `bring to front: w<n> (..., display N)`; `focus: w<n> (s<n>, display N)`; `display
    picker from ... on display N: asks: the main screen or ...` (outside desktop windowing).
  - `captantan.session`: `density changed in w<n> (280 -> 160 dpi, font scale 1.0 -> 0.9, display 8): tab
    strip made anew; ...`; `captantan.bar`: `tab strip w<n>: ... (made anew for another density)`.
  - `captantan.stats` (native): `gfx: channel ready, session 0x...`.
- **Upstream files edited** (each marked `captantan fork`):
  - `presentation/ExternalDisplayManager.java`: the line at the top of `launchSessionWithDisplayPicker`
    calls `SessionLauncher.launchFromList` (was `bringToFrontIfShown`, 6.1). **Merging:** keep it first;
    if upstream changes the question, its pick must still reach `SessionLauncher.launch` as the launch
    display of the options.
  - `utils/BookmarkListAdapter.java`: one line after the menu is inflated, `OpenOnMenu.addTo(menu, anchor,
    refStr)`. **Merging:** keep it; `OpenOnMenu` relies on the ids `bookmark_connect`, `bookmark_edit`,
    `bookmark_delete`, `bookmark_export` of `bookmark_context_menu.xml` and on upstream's string
    `display_main_screen`.
  - `presentation/SessionActivity.java`: `windowPorts.relaunch(intent)` calls `onNewIntent(intent)`.
    **Merging:** keep it with the other ports. The session activity's `configChanges` must keep
    `density`, `fontScale`, `touchscreen` and `colorMode`: without them a move between displays recreates
    the window (the tabs then come back through its saved state, but that path has not been run on a
    move).
  - `cpp/android_freerdp.c`: `captantan_stats_gfx_ready(context, gfx)` after upstream's
    `freerdp_client_OnChannelConnectedEventHandler` in the RDPGFX branch.
- Ours, changed: `Displays` (new), `OpenOnMenu` (new), `SessionLauncher` (the placement above, the list's
  display), `SessionWindow` (deliver, the extras, the role per display, the density rebuild, saved
  tabs), `SessionTabs` (same display first, the tabs of a recreated window), `SessionTabStrip`
  (`discard`, a new strip in place), `SessionBar`, `StatsPanel`, `TrackpadInput`, `TrackpadPointer`,
  `DirectTouchDrag` (the density again), `WindowBounds` (format 2, the launch display, the display's own
  minimum size), `HomeSessions` and `SessionRegistry` (display log lines), `captantan_stats.c/.h`,
  `captantan_strings.xml`, the compile check.
- **Tried and dropped:** keeping upstream's display question in desktop windowing (the owner: one more
  dialog at every connect, and "this window" is the usual choice); a session window for the whole app
  across displays (the owner chose one per display); bounds keyed by display id (ids change at a
  replug).
- **Device runs** (2026-11-28, the tablet, API 37, desktop windowing, with the external display over
  USB-C; the GNOME and Windows hosts; three test builds; the table is in the pull request):
  - **First build** (log only): the measurements above. Found: the display question's pick was ignored,
    and the caption bar had the other display's sizes after a move.
  - **Second build:** the caption bar right on both displays after moves both ways, again and again
    (`density changed in w<n>` at each move); no display question; a connection from the list on the
    external display opened there; "Open on" after "Connect", the list's display marked, opened on the
    other display; a session shown on the other display moved to the list's (its old window showed its
    next tab, or closed with none left); "+" on the strip brought the list to that window's display,
    both ways; the eject stayed on its display; bounds remembered per display (`2 display(s)
    remembered`); a closed window's tabs went to the window on the same display. Found: with a window of
    its own on the external display (opened while the setting was "new window"), a "this window" launch
    there made a new session window instead of using it.
  - **Third build:** the tablet: launches for each display went to that display's session window
    (`launch handed to w<n>`), a display without one got a new session window at its remembered
    bounds (`2 display(s) remembered`), a closed window's tabs went to the other display's window
    (`no session window on display 0`); unplugged with a session live and plugged in again (display 9,
    then 10), the window came back on the external display by itself, focused there. The phone (no
    desktop windowing, no external display): no display question, a plain launch into the session
    window, "Leave running" back to the list, the next connection's window took the running session
    as its tab, as before.
  - **Not run:** the third build's fix on a device (a "this window" launch for a display with only a
    window of its own: in both tries the display also had its session window); an RD Gateway; a
    mirrored external display (this one extends only); a second external display; desktop windowing
    turned off and on with sessions live (the external display has freeform only); a window recreated
    by the system on a move (none was: the activity handles the change).

**Restyle of upstream's screens** (package 7.2b)

Upstream's screens in the same Material 3 Expressive form as the fork's, so that the app reads as one.
Nothing any screen stores changed: the same bookmark fields, preference keys and `ConnectionPrefs` keys
are read and written, and every function a screen had is still there. Material Components stays at
1.14.0: it is the newest release (Google Maven, 2026-11-28), and the Views library is in maintenance
mode since Google I/O 2026 (new work is in Compose).

- **Connection list** (`HomeActivity`; since 8.1 a session window's page, built by `ConnectionPage`
  in the same frame). `captantan/ConnectionList.java` (new), installed by the
  existing `HomeSessions.attach` hook (since 8.1 by `ConnectionPage`; the hook was removed in 8.3), builds a frame around upstream's views
  (`res/layout/captantan_connection_list.xml`): upstream's RecyclerView is moved into it and the action
  bar is hidden.
  - **Top bar:** a Material search bar. Its menu is upstream's `home_menu` without Search and New:
    Settings in the bar, Help and About behind a "more" button in the fork's menu; every item goes to
    upstream's `onOptionsItemSelected`.
  - **Search and quick connect:** a tap opens Material's search view; the text goes to upstream's
    `HomeViewModel.loadBookmarks` and the results are upstream's rows (its "Connect to" row, history,
    matches). Enter or Go taps the "Connect to" row of what was typed. A tap on a result is upstream's
    tap; upstream then clears its query and the view closes; closing the view clears the search. A
    search open over a recreation is opened again (the query is in upstream's view model).
    `SessionLauncher.showConnectionList(..., true)` opens it (was the action bar's search field).
  - **Rows:** `captantan/ConnectionRows.java` (new) wraps upstream's `BookmarkListAdapter`; upstream
    still inflates and binds `bookmark_list_item.xml`, and the wrapper then gives the row its form: a
    two-line list item (tonal icon circle, `TitleMedium` name, `BodyMedium` host), a 48 dp options
    button that keyboard focus reaches (upstream made it unfocusable), one rounded group (large corners
    at its ends, 4 dp between, 2 dp apart), state layers for hover, press and focus and a focus ring.
    Right click and the context-menu key open the row's menu. The icon says what the row is: secondary
    container, primary for a live session, error while it waits for an answer, primary container for
    the "Connect to" row. `HomeSessions.mark` now only sets the second line.
  - **Running sessions:** a "Running" card at the top (the switcher on a tap; error colours while a
    session waits) with section labels, instead of 2.2's floating button.
  - **New connection:** an extended floating action button (upstream's New), shrinking while the list
    scrolls down. **Empty state** when nothing is saved, with "Connect once" (the search).
  - **Width:** at most 720 dp, centred; the list scrolls behind the navigation bar.
  - **Row menu:** `captantan/ConnectionMenu.java` (new). Upstream's `showBookmarkMenu` calls
    `ConnectionMenu.prepare` (the 6.2 line, which called `OpenOnMenu.addTo`; it still does) and
    `ConnectionMenu.show` instead of `popup.show()`: icons, "Open on", and **Delete asks first**
    (the owner's choice; upstream deleted on the tap), then calls upstream's
    `HomeViewModel.deleteBookmark`, as upstream's handler did.
- **Menus.** `captantan/MaterialMenu.java` (new) draws any `Menu` as a Material 3 Expressive menu: a
  panel with large corners on `colorSurfaceContainer`, 48 dp rows with their icons, a rounded state
  layer, a chevron on a submenu, destructive items in the error colour. A choice runs through
  `MenuBuilder.performItemAction`, so the item's own listener and then the `PopupMenu`'s listener run
  as before. A menu is as wide as its widest row, within Material's 112 to 280 dp. Used by the row
  menu, the search bar's "more" and the tab menu. AppCompat's popup menu in
  Material 1.14's style (small corners, plain rows) looked older than the rest.
- **Preference screens** (bookmark editor and sub-screens, app settings, RDP options). No preference
  XML, fragment or key is edited.
  - `freeRDPCore/src/main/res/values/captantan_preference_styles.xml` (new), named by
    `Theme.Captantan` as its `preferenceTheme`: checkboxes and switches are Material 3 switches
    (`layout/captantan_preference_checkbox.xml` under `android:id/checkbox`,
    `captantan_preference_switch.xml` under `switchWidget`), `BodyLarge` titles, `BodyMedium`
    summaries, `TitleSmall` category titles in the primary colour, no empty icon space.
  - `captantan/SettingsStyle.java` (new), installed from `GlobalApp.onCreate` (one marked line):
    every `PreferenceFragmentCompat` of every activity gets the list's page tone, no dividers, each
    category's preferences as one rounded group (a wrapper around `PreferenceGroupAdapter`, which also
    implements its position callback), at most 720 dp wide; the window and action bar take the page
    tone.
  - **Credentials in one dialog** (the owner's feedback): `captantan/CredentialsDialog.java` (new),
    hooked by `BookmarkEditor` on the editor's main screen: "Credentials" opens one Material dialog
    with user name, password (masked, the eye icon) and domain instead of upstream's
    `CredentialsFragment` with a dialog per field. Same three keys; only changed values count as a
    change; a tap outside does nothing; a recreation keeps what was typed. Upstream's screen is kept,
    unreached. (Since 3.35.1 the keys are in upstream's in-memory `BookmarkEditStore`, and what is
    typed is kept in memory, not in the saved state: see "Upstream 3.35.1 merged".)
  - **Save** in the editor's top bar is the word "Save", not a floppy icon (`BookmarkEditor`, a
    `MenuProvider` on upstream's item).
  - **What Save and Back do (the owner's feedback, checked in the code):** Save, on any editor
    screen, stores the whole bookmark (every sub-screen and the RDP options) and closes the editor;
    Back on a sub-screen goes to the main screen and keeps the edits; Back on the main screen asks
    "save?" when something changed. The lost edits the owner saw were the tap-outside bug that pull
    request 18 fixed (Save tapped with a field's dialog open cancelled the dialog). Unchanged here.
- **About, help and notices pages.** `captantan/ThemedPages.java` (new) adds a style sheet made from
  the theme's colours to each page as it loads, so they follow light, dark and dynamic colour (page
  in `colorSurface`, upstream's dark heading bars as rounded secondary containers, licence texts as
  rounded blocks that wrap, links in the primary colour, the system font). `AboutActivity` styles the
  page it builds and attaches the web view (two marked lines), `HelpActivity` attaches its web view
  (one); the HTML files are not edited. The help pages still show upstream's floating toolbar, which
  the fork hides since 4.1: out of date, only recoloured. (Package 8.3: Help opens the fork's own
  page instead; upstream's stay in the assets, unreached.)
- **Connecting dialog.** `SessionDialogs.java` (upstream) uses `MaterialAlertDialogBuilder`
  (`androidx.appcompat.app.AlertDialog`) and a Material circular indicator (six marked lines). Only
  its connecting dialog is still reached; the session's prompts are the fork's since 2.1. (Package
  8.3 put the three unreached builders, certificate, credentials and experimental feature, back to
  upstream's lines: three marked lines.)
- **Touch pointer and extended keyboard colours.** `aFreeRDP/src/main/res/color{,-night}/tp_*.xml`
  and `kbd_*.xml` (new) override upstream's fixed colours (with a dark set) with colour state lists of
  theme attributes, in both configurations. `tp_shadow`, `tp_leader` and `kbd_ripple` stay upstream's.
  `floating_toolbar.xml` (#757575) is left: the toolbar is not shown since 4.1.
- **Session bar sheet.** The remote scale is a Material exposed dropdown (`RemoteScaleSwitch`), not a
  row of chips (the owner found them too big); `layout/captantan_scale_chip.xml` is gone. In a desktop
  window the sheet no longer shows the mode, full-screen, edge and opacity controls (they apply
  outside desktop windows only); its note says so.
- **Tab menu:** the fork's Material menu with icons.
- **Statistics panel:** words and units in `captantan_strings.xml` (`captantan_stats_*`), numbers in
  the user's locale (the owner wants it translatable). Codec, protocol and decoder names and the log
  lines are unchanged.
- **Session launcher (from the 6.2 review):** a "this window" launch for a display whose session
  window cannot be brought to the front (`bringToFront` false) is no longer handed to that window,
  where it happened out of sight: a new session window opens for the display (`launch not handed to
  w<n>: its task could not be brought to the front`, WARN).
- **Material 1.14.0 bug, worked around in the theme:** its light
  `Theme.Material3Expressive.DynamicColors.Light` takes `colorOnPrimaryContainer`,
  `colorOnSecondaryContainer` and `colorOnTertiaryContainer` from its fixed baseline palette
  (`m3_ref_palette_primary30`, a purple) instead of the dynamic one, so text and icons on those
  containers were purple whatever the wallpaper (the phone's grey palette: purple on dark grey).
  `aFreeRDP/src/main/res/values-v31/captantan_theme.xml` sets the dynamic ones (the system's tokens on
  Android 14 and later); `values-night-v31/captantan_theme.xml` (new) keeps Material's dark theme,
  which is right. **Check again when Material is updated**; the compile check asserts the override.
- **Device runs** (2026-11-28 and 29, the tablet (API 37, desktop windowing, touchpad and keyboard,
  the external display over USB-C) and the phone (foldable, monochrome system colours); the owner
  operated both; the GNOME and Windows hosts; five test builds; the table is in the pull request):
  - **Iterations:** the list on the tablet looked right at once. Found on the phone: purple text and
    icons on the containers (the Material bug above). Then: the three-dot menus looked older than the
    rest (now `MaterialMenu`); the menus were all 112 dp wide (a label sized by weight measures as
    nothing); still "Conn…" (the list adds its selector's insets to its own padding, now counted);
    Delete moved last in the row menu.
  - **Final build** (`c94916796`): the owner ran every check and found nothing wrong: each restyled
    screen in light and dark with dynamic colour on both devices; the phone folded and unfolded; the
    tablet in a full window and in a narrow and a wide desktop window, with touch, mouse and keyboard;
    a bookmark added, edited (stored values unchanged), shared and deleted (Delete asks first); a
    connection from the list in each "Open new connections" setting; in a session the sheet's scale
    dropdown and its hidden controls, the statistics, the touch pointer and extended keyboard colours,
    the connecting dialog; the external display (the list moved across, "Open on", a "this window"
    launch with an ejected window). The fork's log lines recorded during the runs (`captantan.*`) had
    no warning or error.
  - **Not run:** a second language (the statistics strings are in resources, but nothing is
    translated yet); the log of the final build's external-display run was not recorded (the tablet's
    wireless debugging had dropped), so the 6.2 "this window" fix is confirmed by the owner's eye, not
    by its `launch handed to` line.

**Upstream files edited** (each line marked `captantan fork`), and how to merge them:

| File | Edit | At a merge |
|---|---|---|
| `utils/BookmarkListAdapter.java` | `ConnectionMenu.prepare(...)` (was 6.2's `OpenOnMenu.addTo`), `ConnectionMenu.show(popup, anchor)` instead of `popup.show()` | keep both; if upstream changes the menu's ids, `ConnectionMenu` and `OpenOnMenu` follow |
| `application/GlobalApp.java` | `SettingsStyle.install(this)` | keep |
| `presentation/AboutActivity.java` | `ThemedPages.attach(mWebView)`; `ThemedPages.style(this, html)` in `loadDataWithBaseURL` | keep; a new page loaded another way needs the same |
| `presentation/HelpActivity.java` | `ThemedPages.attach(mWebView)` (and 8.3's `ThemedPages.openHelp`) | keep |
| `presentation/SessionDialogs.java` | AppCompat `AlertDialog` import, `MaterialAlertDialogBuilder` for the connecting dialog (×4 until 8.3), `CircularProgressIndicator` | keep; the other three dialogs are upstream's lines and unreached |

**Bypassed, not edited** (a change upstream makes there may not show; look at each at a merge):
`home.xml` (frame added in code; its root must stay a `RelativeLayout` with `recyclerViewBookmarks`),
`bookmark_list_item.xml` (restyled in code by id: `bookmark_icon1`, `bookmark_icon2`,
`bookmark_text1`, `bookmark_text2`), `home_menu.xml` (shown in the search bar, not the action bar),
`HomeActivity`'s search field (hidden with the action bar; its query handling still runs),
`CredentialsFragment` and `credentials_settings.xml` (not opened), the colour values `tp_*`/`kbd_*`
(overridden), every preference XML (styled by theme and `SettingsStyle`). The compile check asserts
the hooks, the upstream ids the restyle uses and the theme overrides.

**UI conventions added by 7.2b** (see "UI conventions"): lists and settings are rounded groups on the
page tone (`ConnectionRows.pageColor` / `elementColor`: light `colorSurfaceContainer` with elements
`colorSurfaceContainerLowest`, dark `colorSurface` with `colorSurfaceContainerHigh`), large corners
(`shapeCornerSizeLargeIncreased`) at a group's ends and small ones (`shapeCornerSizeExtraSmall`)
between, 2 dp apart; at most 720 dp wide; menus through `MaterialMenu`.

**Connection list as the new-tab page** (package 8.1)

The connection list is no longer a screen of its own: it is what a session window shows when it shows
no session, the owner's "new tab" page. In the owner's words, it is the first launch, Back on the phone,
and a new connection on the desktop. HomeActivity only forwards.

- **What was agreed with the owner** (before the first build and in the device runs):
  - **The page.** A window shows the list when the app is opened, after Back in a session (the session
    goes on, as a tab of the window), on "+" in a desktop window's tab strip, from the switcher's
    "Connection list" and "New connection", and when its shown session ends with no other tab to show.
    A window no longer closes because it has nothing to show.
  - **Back in a session** shows the page, with no question (2.1's "Leave running" or "Disconnect" is
    gone). **Back on the page:** an open search closes first; in a desktop window with tabs the page
    closes, back to the tab shown before; otherwise the window closes, and if sessions would go on it
    asks first: "Leave running", "Disconnect" ("Disconnect all" for the last window) or "Cancel" (the
    owner liked the old dialog and kept it). With nothing running, upstream's "ask on exit" setting
    decides, as on upstream's list.
  - **"Open new connections":** `this_window` opens the connection in the page's own tab;
    `new_window` (and `desktop`) opens a new window, and the page's window goes back to the tab it
    showed, or closes if the page was all it had. The stored keys and values are unchanged.
  - **"+"** in the tab strip is a "New connection" tab after the session tabs, shown while the page is
    (`captantan_tab_page`); its × closes the page (back to the tab before, or the window closes).
  - **A closed window's sessions** (the 6.2 open points): its tabs go to the session window used last on
    the **same display**; with none there they belong to no window (under "Running" on every page and
    in the switcher) until a session window opens alone on its display and takes them. A recreated
    window's tabs wait for the window that replaces it. A notification for a session shown on another
    display brings that window to the front.
  - **Closing a window while sessions run** (after the first run: "I could see myself missing that and
    being like, wait why is it still connected? Also, when I close the last window, I was expecting the
    app to be closed"):
    - Outside desktop windowing, a window the system closed (Recents, the caption's ×) whose sessions
      went on to another window: that window asks "Keep" or "Disconnect"; to no window: "Leave running"
      or "Disconnect".
    - **In desktop windowing nothing is asked** (the owner, after the fourth build: "it feels too
      much"): the sessions are tabs of the window that takes them.
    - **The last window:** "Close all sessions?" ("Leave running" or "Disconnect all"), on both devices.
  - **"Open in new window"** always makes a new window, and a tab's menu has **"Move to window: <what
    it shows>"** for each other session window (the owner's matrix run: the second eject went into the
    existing window, and there was no way to pick a window).
  - **Dragging a tab** as in a browser (the owner, after the fourth build): onto another session window
    it moves there; off the tab strip in its own window, or where no window of the app is, it opens in a
    new window (not a window's only tab); back onto its own strip, nothing.
- **What was built:**
  - `captantan/ConnectionPage.java` (new): upstream's list, as HomeActivity built it (`home.xml`,
    `HomeViewModel`, `BookmarkListAdapter`), in 7.2b's Material frame (`ConnectionList`), laid over the
    session's views in the session activity's content, below the tab strip. It does what
    HomeActivity's code did: a tap opens the connection (`SessionWindow.openFromPage`), delete through
    the view model (the menu asks first, 7.2b), share writes an .rdp file, the top bar's Settings, Help
    and About open over the page in the window's task. While it is shown nothing is bound: the session
    view, key capture, the session bar, the touch pointer and the statistics have nothing; the page
    takes every touch and the keyboard focus. A page is built again for a theme or density change.
  - `SessionWindow` (ours): `showPage`, `hidePage`, `closePage`, `closeWindow`, `openFromPage`,
    `EXTRA_PAGE` and `EXTRA_PAGE_SEARCH` (a launch that shows the page in the window it reaches), the
    page in the saved state, Back as above, a session that ends shows the page (with upstream's toast),
    `otherWindows`, `describeForMenu`, `moveTab`, `tabStripUnder`.
  - `SessionLauncher` (ours): `launchFromPage` (a tap on the page: a window that shows the session
    comes to the front, on another display the session comes here; a tab of this window is shown; else
    the setting decides); `showConnectionList` shows the asking window's own page, or the page of the
    display's session window, or a new one; `startNewWindow` (below).
  - `HomeSessions.forward` (ours) is the hook at the top of HomeActivity's `onCreate`: the launcher
    icon, an .rdp file or an rdp: link go to a session window, which shows its page (for a file, with
    upstream's editor over it, which imports it); HomeActivity then finishes before drawing anything.
    HomeActivity has the session window's task affinity, so the launcher icon opens in the session
    window's task: one window, nothing opening and closing (`entry: the launcher icon ...`).
    `HomeSessions.attach` stayed for upstream's screen, unreached (removed in 8.3).
  - `SessionResizeController` (ours): a connect from the page waits for the insets of the window
    without the page (the page shows the system bars; a session may hide them), at most 300 ms, so the
    remote desktop is sized once (`connect ... waits for the insets of w<n> (the connection list
    closed ...)`; they arrived 12 to 31 ms after the list closed on both devices). `FullScreen` shows
    the system bars over the page.
  - `SessionTabs` (ours): the same-display rule and the tabs that wait in no window (above); `handOn`
    returns the window that took the tabs, for the close questions.
  - `SessionTabStrip` (ours): the page's tab, "Move to window" in the tab menu, the drag (below), no menu
    on a touchpad's or mouse's long press.
  - `captantan/ClosePrompts.java` (new): the close questions. Back on the page asks before closing
    (`askBeforeClosing`). After the system closed a window (`SessionTabs.closed` calls `afterClose`), the
    heir asks outside desktop windowing. "Close all sessions?" for the last window is asked while that
    window **pauses** on its way out (a lifecycle observer, `windowFinishing`): from `onDestroy` Android's
    background activity launch rules no longer let the app open anything. The question is
    `ClosePromptActivity` (new), a dialog with no window behind it (`Theme.Captantan.Prompt`). If it has
    not appeared within 2 s (a Recents swipe: the app is in the background already) and sessions still
    run with no window, it is a heads-up notification with "Disconnect all"
    (`SessionNotifications.postCloseAll`, tag `captantan.close_all`, gone after 10 minutes, when it is
    answered, or when the keep-alive service stops).
  - `captantan/NewWindowActivity.java` (new): a launch meant to make a new window carries its options and
    a timestamp (`SessionLauncher.startNewWindow`: the eject, "Open in new window", `new_window`, the
    page on another display). Android hands a singleTop launch to the top session window when two exist
    in desktop windowing, despite `MULTIPLE_TASK` and `PREVIOUS_IS_TOP` (6.1b); the window that gets one
    (`NewWindowActivity.misdelivered`: the timestamp is under 5 s old and made no window) keeps what it
    shows and sends the launch again from this activity, which has no display and another component,
    without `PREVIOUS_IS_TOP` (`launch: a new-window launch reached w<n> (... N ms after it was asked
    for): sent again from a window of no session`, 32 ms on the tablet). A window's own base intent
    coming back (Recents, a recreation) is older or made a window, and is not sent again.
  - `captantan/TabDrag.java` (new): a tab pressed and moved past the touch slop is picked up with
    `View.startDragAndDrop` (`DRAG_FLAG_GLOBAL_SAME_APPLICATION` on API 35 and later, `DRAG_FLAG_GLOBAL`
    before; the shadow is the tab). The drag carries one private MIME type
    (`application/vnd.dev.captantan.session-tab`) and no text; what is dragged is kept in the process,
    since every window is in it. Each session window's decor view takes it (`TabDrag.install`) and is
    outlined in the primary colour while the tab is over it. Let go: on another window, `moveTab`; in its
    own window off the strip (`SessionTabStrip.isUnder`), or where no window of the app is (the drag ends
    unhandled), `openInNewWindow`, except for a window's only tab; on its own strip, nothing. A
    touchpad's or mouse's long press opens no menu (their menu is the right click, as a browser's tabs)
    and does not buzz; a release without a move is the click. The touch screen's long press keeps the
    menu.
  - `captantan_strings.xml`: `captantan_tab_page`, `captantan_tab_page_close`, `captantan_close_all_title`,
    `captantan_close_window_title`, `captantan_close_moved_title`, `captantan_close_keep`,
    `captantan_tab_move_to`, and the plurals `captantan_close_all_message`,
    `captantan_close_window_message`, `captantan_close_moved_message`,
    `captantan_close_background_message`. `aFreeRDP/.../captantan_theme.xml`: `Theme.Captantan.Forward`
    (draws nothing) and `Theme.Captantan.Prompt`.
  - The compile check asserts the classes, the resources, the two activities in the manifest,
    HomeActivity's forward, affinity and theme, the hooks (`ClosePrompts.afterClose(`,
    `new TabDrag.Starter(`, `TabDrag.install(this)`), that no fork code starts HomeActivity, and the log
    strings below.
- **Upstream files edited** (each marked `captantan fork`), and how to merge them:

  | File | Edit | At a merge |
  |---|---|---|
  | `presentation/HomeActivity.java` | `if (HomeSessions.forward(this)) return;` right after `super.onCreate` | keep at the top of `onCreate`; the rest of upstream's `onCreate` is not reached. A new start reason for HomeActivity (a new intent filter) needs a case in `forward` |
  | `aFreeRDP/src/main/AndroidManifest.xml` | HomeActivity: `taskAffinity="com.freerdp.session"` (the session window's) and `theme="@style/Theme.Captantan.Forward"` (was `Theme.Main`); two new activities, `captantan.NewWindowActivity` and `captantan.ClosePromptActivity` | keep the affinity equal to SessionActivity's (the check asserts it); a new HomeActivity attribute upstream adds is fine |

  Bypassed, not edited: upstream's `HomeActivity` list code and `home.xml` as a screen (the page
  inflates `home.xml` itself and does its callbacks: a change upstream makes to the list's behaviour
  must be followed in `ConnectionPage`); `SessionActivity`'s `onBackPressed` path for a session (the
  window's Back runs first, as since 2.1).
- **Log** (INFO):
  - `captantan.session`: `page: w<n> shows the connection list (<why>; N session(s) live, N tab(s)
    here, display N)`, `page: w<n> hides the connection list (s<n> takes the window)`, `page: w<n>'s tab
    becomes s<n> (...)`, `page: w<n> opens <reference> (a tap|Enter|...)`, `page: ... closes the
    connection list (...): the window closes, N session(s) live`; `entry: the launcher icon in a new
    task N: ...`; `close: Back on w<n>'s connection list asks first (...)`, `close: w<n> closed with N
    session(s) running; w<m> asks (...)` or `...; desktop windowing, nothing asked (...)`, `close:
    w<n> is closing|closed, the last session window; N session(s) still running: asking whether to
    close all (...)`, `close: "Close all sessions?" shown (...)`, `close: all: leave running|disconnect
    ...`, `close: the "Close all sessions?" dialog did not appear within 2000 ms (...); asked in a
    notification instead` (WARN); `launch: a new-window launch reached w<n> (...)`; `move: s<n> from
    w<n> to w<m> (its tab's menu|its tab dragged there; display a -> display b)`; `drag: s<n> picked up
    from w<n>'s tab strip (tool N, source 0x...)`, `drag: s<n> let go on w<m> (from w<n>)`, `... let
    go in its own window, off the tab strip: a new window`, `... let go where no window of the app is:
    a new window`, `... on w<n>'s own tab strip; it stays`, `...; the only tab of w<n>, it stays`.
  - `captantan.bar`: `tab: w<n> long press of s<n> (touchpad ...): no menu (a move drags it, a release
    clicks it)`; `tab: ... menu of ... (long press (touch ...)|right click)`.
- **Tried and dropped:**
  - "Close all sessions?" opened from the last window's `onDestroy`: Android did not let the app start
    it from the background, and nothing appeared (second build). Now from `onPause` while finishing, with
    the notification after.
  - The "Keep" or "Disconnect" question in desktop windowing (second to fourth builds): too much there.
  - The tab menu on a touchpad's long press: a one-finger press moves little at first, so the menu came
    before the drag, and the drag needed a click with one finger and a move with a second (fifth build).
  - A closed window's tabs going to a window on another display (6.1b and 6.2): they wait in no window.
  - The new window placed where the tab is let go: the drag's end has no position outside the app's
    windows, so a new window opens where "Open in new window" opens it (its bookmark's bounds).
- **Device runs** (2026-11-29, six test builds; the phone, a foldable, API 37, and the tablet, API 37,
  desktop windowing, touch, touchpad, mouse, pen and the external display over USB-C; the owner
  operated both; Windows and GNOME hosts; tags `captantan.*` without `captantan.keys`; no warning or
  error from the fork in any run but the expected ones below; the table is in the pull request):

  | Build | Commit | What was run | Result |
  |---|---|---|---|
  | 1 (`a01d3b9d`) | `dd3d355ae` | phone and tablet: launcher icon, Back and return many times, the switcher's links, a second window, "+", the page tab's ×, `this_window` and `new_window`, the eject, a narrow compact window, closing a window | all as agreed; the remote desktop resized once after the page (insets 12 to 31 ms after it closed). The owner asked for the close questions |
  | 2 (`2d6cf3dd`) | `24169146b` | the close questions | "Keep"/"Disconnect" liked; closing the only window left its session running: "Close all sessions?" from `onDestroy` never appeared |
  | 3 (`3f1b6ae4`) | `f8714279a` | the close questions; then the owner's matrix | the tablet's × showed "Close all sessions?"; a Recents swipe on the phone gave the notification, its "Disconnect all" worked. Matrix: on the phone the page after Back, a notification tap, a session that ended to the page, the last one to an empty page; on the tablet two findings: a second "Open in new window" went into the existing window, and no way to move a tab to a chosen window |
  | 4 (`743b70d2`) | `b865c3645` | the two findings | a third window opened (`a new-window launch reached w2 ... sent again`, 32 ms); "Move to window" moved a tab, and the window it emptied closed. The phone: "feels great". The owner asked to drop the question in desktop windowing and for dragging |
  | 5 (`b3ba3ed0`) | `2d46f954f` | dragging tabs; closing a desktop window | drops onto another window moved the tab, off the strip opened a new window, the only tab stayed; nothing asked. On the touchpad the drag needed two fingers |
  | 6 (`997a9957`) | `9cc7a2679` | the touchpad drag; the rest of the matrix | one-finger touchpad and mouse drags, the drop back on its own strip; the tablet outside desktop windowing (the page in a full window, a connection in it); the external display (the window moved across, the strip made anew for 160 dpi, "+" there, a tab dragged off to a new window there, drags between its windows and to a window on the tablet, "Open on" to it); resizing; the pen's drag scrolling; closing desktop windows (no question); the phone (build 5, same code there): Back, a notification tap, the last session ending to the page, light and dark on the page, the Recents swipe. Quick connect, the editor, share, delete and key capture: by the owner's word (they leave no `captantan.*` line) |

  - **Seen, not changed:** after a Recents swipe, the launcher icon tapped 1.3 s later opened a window
    before the 2 s check, so neither the dialog nor the notification came (by design: a window is
    open). A desktop window closed while the window that took its tabs was minimised put them there
    out of sight (the rule "nothing asked in desktop windowing"); the notification's "Disconnect all"
    ended them.
  - **Not run:** DeX; a second language (8.2, in parallel, has no strings of 8.1 yet); a theme change
    while a session is shown on the phone; an .rdp file or rdp: link opened from another app (the
    forward to the page and upstream's editor over it).

**Translations** (package 8.2)

The app is in English and Italian. The system's per-app language setting (Settings, Apps, RDP,
Language, Android 13 and later) offers exactly these two; English is the default.

- **Italian: complete.** Every translatable string of the fork, of upstream and of the app module, and
  the About page (its licence texts and `captantan_notices.html` stay English, as licence notices
  are never translated). The help pages stayed English for Italian: they describe a toolbar the fork
  no longer shows. Package 8.3 replaced them with the fork's own page, in English and Italian
  (`captantan_help_page/`, `it_captantan_help_page/`); a new language adds its own copy.
- **Upstream's own partial translations** (`values-de`, `-es`, `-fr`, `-ja`, `-ko`, `-nb-rNO`, `-nl`,
  `-pt-rBR`, `-sv`, `-zh`, `-zh-rTW`, about half of upstream's strings each) are still in the APK
  and Android uses them on a device whose system language is one of those: upstream's screens are
  then partly translated and the fork's text is English. They are not offered in the per-app
  setting. Spanish (Latin American, inside `values-es`), French and Brazilian Portuguese are
  planned as a follow-up the owner has not yet confirmed.

**Where the translations are.** Upstream's translation files (`freeRDPCore/src/main/res/values-<lang>/strings.xml`)
are upstream files and are never edited, so a merge never conflicts on them. The fork's translations
are new files beside them, one per English source:

| English | Translation |
|---|---|
| `freeRDPCore/src/main/res/values/captantan_strings.xml` (the fork) | `freeRDPCore/src/main/res/values-<lang>/captantan_strings.xml` |
| `freeRDPCore/src/main/res/values/strings.xml` (upstream) | `freeRDPCore/src/main/res/values-<lang>/captantan_upstream_strings.xml`: only the names upstream's `values-<lang>/strings.xml` lacks (for Italian all but nine, the backup's, which upstream has since 3.35.0) |
| `aFreeRDP/src/main/res/values/strings.xml` (the app's overrides) | `aFreeRDP/src/main/res/values-<lang>/captantan_strings.xml` |

The app module's overrides (`accessibility_keyboard_label`, which names the app) are translated in
the app module: a library `values-it` entry would win over the app's `values/` one on an Italian
device. The `*_values` arrays and every `translatable="false"` name are stored values and are never
translated; arrays whose items are all `@string/` references are not repeated (their items resolve
to the translated strings). One name in two files of one module and folder is a resource merge
error, and in both modules one would shadow the other; the check forbids both.

**Italian glossary and wording** (chosen by the owner). Buttons and menu items are short
imperatives, as Android's Italian has them (Connetti, Disconnetti, Annulla, Salva, Elimina,
Modifica); setting descriptions are impersonal or noun phrases; "tu" only where a sentence has to
address the user, never "Lei". Percentages without a space (`175%`). Decimal numbers take the
comma from the locale (`getString` formats with it), so the statistics panel shows `12,3 MB`.
Protocol, codec and decoder names, and key names on the keys (Alt+F4, Esc), stay as they are.
Italian adjectives agree with the noun, so a button shared by prompts about one session or several
takes a form with no agreement ("Lascia in background", not "Lascia attiva"), and a message that
names sessions by `%1$s` says "La sessione %1$s è..." / "Le sessioni %1$s sono..." (a
connection's name alone has no gender to agree with).

| English | Italian |
|---|---|
| session | sessione |
| connection, bookmark (a saved connection) | connessione |
| connection list | elenco delle connessioni |
| host, host name | host, nome host |
| window, desktop window, desktop windowing | finestra, finestra desktop, modalità finestre desktop |
| tab | scheda |
| session bar | barra della sessione |
| session switcher | selettore delle sessioni (its title: Sessioni) |
| Leave running (the button); running sessions | Lascia in background; sessioni attive |
| Keep (a session moved to this window) | Tieni qui |
| key capture, system keys | cattura dei tasti, tasti di sistema |
| trackpad (the input mode) | touchpad; a real one is "touchpad fisico" |
| touch pointer, direct touch | puntatore touch, tocco diretto |
| touchscreen (the input mode, 8.4) | Touchscreen; "touch input" is "input touch" |
| remote scale | scala remota |
| full screen | schermo intero |
| overlay, docked (the bar) | sovrapposta, ancorata |
| external display, this screen | schermo esterno, questo schermo |
| gateway, RD Gateway | gateway, Gateway Desktop remoto |
| certificate, fingerprint, trust | certificato, impronta, accetta |
| settings | impostazioni |
| remote computer | computer remoto |

**Adding a string.** Every new translatable fork string gets every shipped language in the same pull
request: the English in `values/captantan_strings.xml`, the translation in each
`values-<lang>/captantan_strings.xml`, with the same format arguments and, for plurals, the
language's quantity classes (Italian: `one`, `many`, `other`). The compile check fails with the
name and the file to add it to. A string upstream adds at a merge goes to
`values-<lang>/captantan_upstream_strings.xml` the same way.

**Adding a language** `<lang>` (a resource qualifier: `fr`, `pt-rBR`, `b+es+419`):
1. Create the three files of the table above with every translatable name (for upstream's, only
   those its `values-<lang>/strings.xml` lacks; a name it already has stays upstream's, even if
   worded differently; note clear mistakes in the findings, do not override them).
2. Add the language to `aFreeRDP/src/main/res/xml/captantan_locales_config.xml` (as a BCP 47 tag:
   `pt-BR`, `es-419`) and its plural classes to `QUANTITIES` in `.github/captantan/check_translations.py`.
3. Optionally an About page: `aFreeRDP/src/main/assets/<language>_about_page/about.html` and
   `about_phone.html`, a copy of the English one with the prose translated; `AboutActivity` picks the
   folder by the language code alone, so one page serves every country of a language. Since
   8.3 also the help page: `aFreeRDP/src/main/assets/<language>_captantan_help_page/help.html`, a
   copy of `captantan_help_page/help.html` with the prose translated (same headings, list items and
   bold terms: the compile check counts them for Italian).
4. Run `python3 .github/captantan/check_translations.py` from the repository root (it reads XML
   only), push, and look at every screen on a device in that language for truncation.

**The per-app language declaration** is a hand-written `aFreeRDP/src/main/res/xml/captantan_locales_config.xml`,
named by `android:localeConfig` on the app's `<application>` (one marked edit in
`aFreeRDP/src/main/AndroidManifest.xml`). Not the build plugin's `generateLocaleConfig`: it lists
every `values-<lang>` of the app and its libraries, so it would offer upstream's partial
translations. The check asserts that the list is exactly English plus the languages with a
`freeRDPCore/src/main/res/values-<lang>/captantan_strings.xml`.

**Other text made translatable.** The statistics panel's "RDP security" and "NLA (extended)"
(`StatsPanel.protocolShown`; the log keeps `ConnectionStats.protocol()`'s English). Left as they
are: `xml/credentials_settings.xml`'s literal "Credentials" (an upstream screen the fork never
opens since 7.2b), the fallbacks `codec 0x..`/`protocol 0x..`, and the log, which is English.

**The check** (`.github/captantan/check_translations.py`, the step "Check the translations",
before the build): for each shipped language, every translatable name of the three English files
with the same format arguments (number, positions, types, `%%`), arrays with as many items,
plurals with the language's classes; no name twice; no stored value translated; no name English
no longer has; no unescaped apostrophe or quote; the locale config exactly the shipped languages
and named in the manifest. The APK check then asserts the locale config in the merged manifest,
an `it` locale in the resources and the Italian About page.

**At an upstream merge:**
- Upstream adds a string: the check names it; translate it into
  `values-<lang>/captantan_upstream_strings.xml`.
- Upstream adds a translation the fork already has (a name in its `values-<lang>/strings.xml`
  that is also in `captantan_upstream_strings.xml`, for example a first `values-it/strings.xml`):
  the check fails with "defined 2 times". Delete the fork's entry and take upstream's. If
  upstream's file now covers everything, delete the fork's file.
- Upstream renames or drops a string: the check fails on the fork's now-unknown name; rename or
  delete it.
- Upstream changes `about_page/about.html`: carry the change into `it_about_page/` (prose
  translated, licence text copied).

**Device results** (2026-11-29, the test build of this package, SHA-256 `6be6157b...2b644`, on the
foldable phone and the tablet, both Android 17; the app set to Italian by the owner in the system's
per-app language setting, which offered English and Italian): the owner went through the app in
Italian and found nothing that truncates or reads wrong. One question, about "LoadBalanceInfo":
it is one word in English too (the name of the `.rdp` field), and stays as it is. No rewording or
layout change was needed. Not run: a device whose system language is Italian without the per-app
setting, Android 12 and earlier (no per-app setting there; the system language decides), and the
other upstream languages (none ships complete). Package 8.1 merged first; its eleven
strings (the new-tab page's tab and the close questions) were translated at the rebase, and the
button "Leave running", which 8.1 reuses in questions about several sessions, became "Lascia in
background" (was "Lascia attiva", singular). A second test build (SHA-256 `dd7f4589...fcd3dc`,
after the rebase) on the phone and the tablet: the owner read the close questions, the page's tab
and "Sposta nella finestra" in Italian, and they look good.

**Sweep of deferred items** (package 8.3)

The items packages 6.1 to 8.2 left open: the owner's decisions, clean-up that needed none, and one
device run for the checks that were never run. Nothing here is a new feature, except what the owner
decided to have built here (the camera cut-out setting).

- **The owner's decisions** (asked before anything was built, 2026-11-29):
  1. **Remote scale, Automatic on the tablet** (he found 175 % right where Automatic gave 125 %):
     weigh the screen's size. `RemoteScale.automatic(context, dpi)`: a display whose diagonal is
     10 inches or more (`LARGE_SCREEN_INCHES`; from its full size over its physical dpi, or over the
     density where the display reports no believable physical dpi) gets 1 x 100 / 160 per dpi
     (`AUTO_PERCENT_PER_DPI_LARGE`, one remote pixel at 100 % per dp); a smaller one keeps 3.3's
     0.75 x 100 / 160. The tablet (280 dpi, measured 14.6 in): 175 %. The phone (390 dpi, 8.0 in
     unfolded): 175 % as before. An external display at 160 dpi (18.4 in): 100 % as before. The
     stored value `auto` keeps its meaning (Automatic); only what it resolves to on a large screen
     changed, and a bookmark set to a fixed value is not touched. The editor's summary and the
     bar's menu show the result; the connect log says `... dpi, a 14.6 in display: large for
     Automatic`.
  2. **Safe area or true full screen**: a setting, default keep clear, built here. Settings, User
     interface, **Camera cut-out** (`captantan_cutout`: `keep_clear`, the default, or
     `whole_screen`; key and values permanent). Keep clear: upstream's insets code pads the
     session for `FullScreen.cutoutToKeepClear` (the window's display cut-out inset) exactly as it
     pads for rounded corners, so the viewport (3.2) leaves it out and the remote desktop is
     resized to the rest; the strip under the camera stays black. It applies wherever the cut-out
     reaches the window: the top in portrait full screen, a side in landscape, with or without the
     status bar. A docked bar kept in full screen (4.2) needs no cut-out of its own then: its strip
     formula gives its thickness alone, as 4.2 foresaw. A change in Settings applies at once to
     every session window (a preference listener asks for their insets again). `whole_screen` is
     the full screen as before.
  3. **The help pages**: rewrite them. Help (the page's menu) opens `captantan_help_page/help.html`
     or `<language>_captantan_help_page/help.html` (`ThemedPages.openHelp`, one marked line in
     `HelpActivity.populate`), one page for every screen size, with no pictures (screenshots would
     show connection and host names) and no colours of its own (`ThemedPages` styles it). It covers
     the connection list, Back, the session bar, desktop windows and tabs, the input modes and their
     gestures, the pen, mouse and keyboard, the remote scale and the cut-out setting. English and
     Italian, in the glossary's words; the compile check counts headings, list items and bold
     terms in both. Upstream's `help_page/` and `de_help_page/` stay in the assets, unedited and
     unreached.
  4. **Real touch to the host** (`freerdp_client_handle_touch` through the input channel: Windows'
     own touch gestures, and GNOME 49 and later through libei): wanted, as a package of its own.
     Nothing built here.
  5. **A closed desktop window's tabs** (8.1's runs: they went out of sight into a minimised
     window): a snackbar in the window that takes them, without bringing it forward:
     "<names> moved here from a closed window" (`captantan_close_moved_here`), from
     `ClosePrompts.afterClose`'s desktop-windowing branch through `SessionWindow.say`. A window that
     is not visible (minimised) shows it when it is next started. Tabs that go to no window (none on
     that display) are unchanged: the page's "Running" and the notification show them.
  6. **A tab dragged out to a new window** opens at the drop point when one is known: let go in its
     own window off the tab strip, the new window's top left corner is where the tab was let go
     (`WindowBounds.forLaunchAt`: the size of the connection's stored bounds for that display, else
     of the window it came from, kept on the display; desktop windowing only). Let go where no
     window of the app is, Android gives no position: its connection's bounds, as before.
- **Clean-up** (no decision needed; each checked in the source first):
  - `SessionResizeController.connectWhenSized`: a second connect in the same window within the
    wait already finished the waiting one first (6.1b, `another connect started in it`), also for a
    connect waiting for 8.1's insets: nothing to change. **The insets wait** now tells the page's
    insets apart: when the page closes and the session hides a system bar the page showed
    (`expectInsets(why, barsHide)`), a pass that still carries the page's insets is not taken for
    the session's (`insets ... are still the connection list's ... ms after ...; waiting for the
    session's`); the 300 ms limit stays. An expectation no connect takes up ends after 1 s
    (`INSETS_EXPECTED_MS`, the time `connectWhenSized` takes it up within), so a session shown from
    the page with no connect does not keep logging that line.
  - **Removed, unreached since 8.1:** `HomeSessions.attach` with its frame, "Running" card and
    search code, and its call in `HomeActivity.onCreate` (HomeActivity is back to upstream's lines
    there; only `HomeSessions.forward` stays); `SessionSwitcher.openFromList`;
    `Displays.watchList`; `SessionLauncher.EXTRA_NEW_CONNECTION`; `SessionWindow.Ports.failed` and
    `disconnected` with their implementations in `SessionActivity` (upstream's `onSessionFailed` and
    `onSessionDisconnected` stay, unreached: merge surface); the strings `captantan_back_message`,
    `captantan_back_other_tabs` and the plural `captantan_sessions_running`, in both languages. The
    compile check's assertions on them were changed to assert they stay gone.
  - **SessionDialogs' certificate, credentials and experimental-feature dialogs**: unreachable
    (only `SessionActivity`'s `OnAuthenticate`, `OnVerify*Certificate` and `OnExperimentalFeature`
    show them, and since 2.1 no session calls those: `SessionHost` is the listener). Their three
    builders are upstream's lines again (7.2b had restyled them); the code stays, as upstream's.
    `floating_toolbar.xml` is left as it is.
  - `NewWindowActivity.made` drops entries older than its 5 s freshness window (`FRESH_MS`) each
    time one is added: an older launch is not fresh whether it made a window or not.
  - **A launch that cannot be opened** (a shortcut or link to a deleted connection, a reference
    upstream does not know): upstream's `closeSessionActivity` finished the window, and with
    sessions running in the last window that raised "Close all sessions?". Now its first line asks
    `SessionWindow.launchNotOpened()`: the window stays, shows the page (or keeps the session it
    shows) and says "That connection no longer exists" (`captantan_launch_gone`) or "That
    connection could not be opened" (`captantan_launch_not_opened`). Only a window that closes
    anyway still finishes. The other callers of `closeSessionActivity` are unreached since 2.1.
  - **A tab dropped on a text field** of a window (the page's search): when a tab is picked up,
    `TabDrag` gives every text field of the session windows a drag listener that passes a tab's
    drag on to its window (the drop is taken as one on the window, at the same point); any other
    drag still reaches the field (`drag: let go on a text field of w<n>, taken as a drop on the
    window`). A tab's drag is told by `TabDrag.current` and the clip's type (`isTab`), never by
    `DragEvent.getLocalState()`: Android gives the local state only to the window that started the
    drag (null in all others), so it would miss the case this is for, a tab let go on another
    window's search field (the compile check fails if it comes back). At the drag's end there is no
    clip description, and the field's own handling ends it, which does nothing then.
  - **"Close all sessions?" timing**: the dialog's log says how long Android took (`"Close all
    sessions?" shown N ms after it was asked for`); `SHOWN_CHECK_MS` stays 2 s: the run measured
    34 ms where the dialog could open, and the one case past 2 s was a window swiped away in
    Recents, where Android lets no dialog open and the notification is the answer.
  - From the old list, both reported fixed by 7.1 and confirmed: the tab strip holds the bar's
    buttons only from API 30 (`SessionTabStrip.mayHold`), and `CAPTANTAN.md` no longer cites a
    commit for the stroke build.
  - Log lines added for the run: `switcher: s<n> chosen in w<n> (keyboard|touch, mouse or
    touchpad)`, `say: ...`, `cut-out ...: the remote desktop keeps clear of it|uses the whole
    screen`, `cut-out: setting now ...`, `help: ...` (`captantan.pages`), `window bounds at the drop
    point ...`, `launch: ... not opened in w<n> (...)`.
- **Upstream files edited or put back** (each edit marked `captantan fork`), and how to merge them:

  | File | Edit | At a merge |
  |---|---|---|
  | `presentation/SessionActivity.java` | `if (window.launchNotOpened()) return;` first in `closeSessionActivity`; in `onWindowInsetsChanged`, after the rounded corners, the safe-area values take `FullScreen.cutoutToKeepClear` (five lines); the `failed` and `disconnected` ports removed from the fork's `windowPorts` block | keep the hook first in `closeSessionActivity` (if upstream adds a caller that must close the window, give it its own path); keep the cut-out lines after upstream's corner block and before the paddings are applied |
  | `presentation/HelpActivity.java` | `ThemedPages.openHelp(this, mWebView)` first in `populate` | keep; upstream's own page choice below it is unreached |
  | `res/xml/settings_app_ui.xml` | the "Camera cut-out" `ListPreference` after "Hide Navigation Bar" | keep; the key and values are permanent |
  | `presentation/HomeActivity.java` | put back: 2.2's `HomeSessions.attach` line removed (upstream's lines) | nothing left there but 8.1's forward |
  | `presentation/SessionDialogs.java` | put back: three builders are `new AlertDialog.Builder(activity)` again (the import stays AppCompat's, so they build AppCompat dialogs; never shown) | nothing to do; a change upstream makes to them is not seen |

  Bypassed, not edited: upstream's `help_page/` and `de_help_page/` (Help opens the fork's page);
  `SessionActivity`'s `onSessionFailed`, `onSessionDisconnected` and its session listener
  callbacks (unreached since 2.1/8.1).
- **Device run** (2026-12-01, test build of `777edddd0`, both devices on API 37, both hosts; the
  `captantan.*` log saved during the run, `captantan.keys` left out at the owner's wish):

  | Row | Device | Result |
  |---|---|---|
  | Daily path: open, connect to each host, Back, back to a session from the list, disconnect from the bar | phone, tablet | pass, unchanged from `.14` |
  | Windows host: session bar docked, trackpad mode (move, tap, double tap) | phone | pass |
  | Session bar overlay mode; the statistics panel's rows | phone | not run (skipped by the owner) |
  | Remote scale Automatic (decision 1) | tablet, external display, phone | pass: 175 % at 280 dpi / 14.6 in, 100 % at 160 dpi / 18.4 in; the phone small (8.0 in), unchanged |
  | 5.2's system keys on the Windows host (Windows key, Alt+Tab, Ctrl+Esc, Alt+F4, Meta+L, Esc held) | tablet | pass (the owner's word; no log by choice) |
  | Touch scroll settings, both ways, direct touch and trackpad | phone | not run (skipped) |
  | Pen on the Windows host: pressure, side button, tilt | tablet | pass (tilt seen in a browser-based test); no eraser on the pen |
  | Pen on the GNOME host | tablet | as designed: the drag-scrolling pointer, so no tilt; the host's input channel says it takes pen events (open below) |
  | Switcher with a physical keyboard only | tablet | pass (the owner's word; the rows chosen were the connection-list item, which logs no input type) |
  | Reconnect after a network loss with the statistics panel open | phone | not run (skipped) |
  | Camera cut-out, keep clear (decision 2) | phone, tablet | pass: the phone 0/160/0/0, the tablet 0/29/0/0 kept clear in full screen; the "whole screen" choice not switched on a device |
  | "Close all sessions?" from the last window | tablet | pass: shown 34 ms after it was asked for; swiped away in Recents, the notification after 2 s, as designed |
  | A closed window's tabs say so in the window that takes them (decision 5) | tablet | the owner reports two windows working; the log has no window closed while another was open, so the message itself is unconfirmed |
  | Tab dragged out off its strip in its own window (decision 6) | tablet | pass: a new window from the drop point, moved inward to fit the display |
  | Tab dropped on another window's search field (after the review's fix, test build of `570397102`) | tablet | pass: `let go on a text field of w1, taken as a drop on the window`, the tab moved |
  | Help in English and Italian (decision 3) | tablet | pass: the Italian page opened with the app in Italian |
  | Launch of a deleted connection | phone | not run (skipped) |
  | 6.2's "this window" launch on a display with only a window of its own; 7.2b's "launch not handed to" | tablet + external display | not run (the external display was attached, the rows were not done) |
  | 8.1: an `.rdp` file and an `rdp:` link from another app; a theme change during a session; the vendor desktop mode | phone | not run (skipped) |
  | 8.2: a device whose system language is Italian, no per-app language | either | not run (not asked of the owner's devices) |
  | Folded phone screen | phone | not run (unfolded only) |

  One crash came out of the second round: a tab that could not be picked up (`drag: ... could
  not be picked up`) left its press ripple animating after the drag shadow had been drawn from
  it, and the tab's next draw threw `IllegalStateException: Target already set!` in
  `RippleForeground`. `TabDrag.start` now ends the press and its ripple
  (`jumpDrawablesToCurrentState`) before `startDragAndDrop` draws the shadow. Not seen again on a
  device (it needs a drag that Android refuses).
- **Open after 8.3:**
  - Real touch to the host (decision 4) and the pen as a pen on the GNOME host (asked by the owner
    after the run, "because I am curious and why hold back"): both through the input channel; the
    GNOME host answers `input protocol 3.0, features 0x1 (multipen), pen events yes, host system
    Unix`. Both became package 8.4: real touch, and the pen mode "always" (the GNOME host drops pen
    events, see "Real touch").
  - The rows marked not run above, for the next run that has the time.
- **Cannot be run here** (hardware the owner does not have; nothing built for them): an RD
  Gateway, an API 29 device, a mirrored or a second external display. Out of scope: the app-store
  listing icon (another repository) and further languages.

**Upstream 3.34.1 merged** (2026-12-01, the fork's first upstream merge; `3.33.1..3.34.1` is 905 commits,
567 files, 14 of them in `client/Android`)

- **What upstream brought to the Android client:**
  - A per-bookmark **"Redirect Clipboard"** (`bookmark.redirect_clipboard`, on by default) under the
    bookmark's Advanced settings, Redirection. Off: `-clipboard` instead of `/clipboard`, and
    `SessionActivity` neither reads nor writes the device's clipboard for that session
    (`isClipboardEnabled()`). Stored in the Room database (new column, below), in the editor's shared
    preferences and the parcel (`BookmarkBase`), and in `.rdp` files (`redirectclipboard:i:0` written
    only when off, read as on unless `0`). The fork's sessions use it without a change: the clipboard
    callbacks reach the window's `SessionActivity` through `SessionHost.toWindowUi`, and its `session`
    is the session the window shows. The restyled editor shows it (upstream's `CheckBoxPreference`,
    styled by 7.2b's preference theme). Italian: `settings_redirect_clipboard` = "Reindirizza gli
    appunti" in `values-it/captantan_upstream_strings.xml`.
  - **Clipboard fixes** (`android_cliprdr.c`, `android_event.c`, `ClipboardManagerProxy.java`): the
    native clipboard is locked around every use; a device clipboard change before the channel is up
    (or after it closed) is dropped instead of crashing, and is announced only once the server's
    Monitor Ready has come (`clipboardSync`); each proxy labels the clips it writes
    (`rdp-clipboard-<id>`) and ignores a clip with its own label, so text from the server is no longer
    sent straight back to it. Upstream also removed the `Log.v` lines that printed clipboard text
    (`OnRemoteClipboardChanged`, `onClipboardChanged`); the image line (a byte count) stays.
  - **Fork follow-up for the label:** a proxy belongs to a window, and a fork window shows one session
    after another. Without a change, text copied in session A and pasted after switching the same
    window to session B would not reach B (the clip has the window's own label). The fork's
    `windowPorts.setSession` in `SessionActivity` (`renewClipboard`) takes a new proxy when the window
    is given another session, and, if the window has focus and B's clipboard is on, sends the device's
    clipboard at once. Between two windows nothing changes (each has its own label).
  - **`ACCESS_LOCAL_NETWORK`** (upstream #14247): declared in `freeRDPCore/src/main/AndroidManifest.xml`
    and requested at run time in `SessionActivity.connect(BookmarkBase)` on Android 17 and later
    (`Build.VERSION_CODES.CINNAMON_BUN`), together with the microphone and camera permissions, before
    the connect. This is exactly the commit the fork had cherry-picked (`b1ced020d`); the merge kept one
    copy of each line. The fork's connect path goes through it: every bookmark launch and quick
    connect reaches `SessionActivity.connect(BookmarkBase)` (through `SessionLauncher` and
    `processIntent`), which asks before `SessionWindow.start` and `SessionHost.connect`. A launch from
    an `rdp:`/`freerdp:` URI or an `.rdp` file (`connect(Uri)`) does not ask, as upstream. The answer is
    not checked: a refusal still starts the connect. Measured on the phone (Android 17): Allow
    connects; Deny, to a host reached through a VPN, still connects (the VPN's tunnel is not the
    device's local network); Deny, to the same host by its address on the local network (VPN off), fails
    after the 15 s connect timeout (`ERRCONNECT_CONNECT_FAILED` in `get_next_addrinfo`) and the window
    says only that the connection failed. After the second Deny Android marks the permission "don't
    ask again" (`USER_FIXED`) and the question is not shown any more; it comes back only from the
    app's system settings. The compile check asserts the permission in the merged manifest and the
    request string in the dex.
  - **Room migration 18 to 19** (`AppDatabase.java`): `ALTER TABLE 'bookmarks' ADD 'redirect_clipboard'
    INTEGER NOT NULL DEFAULT true`, the same form as 17 to 18, which the fork already shipped. Existing
    bookmarks keep everything and get the clipboard on (what they had). The fork has no schema change of
    its own (rule 5: per-connection settings are in `ConnectionPrefs`), so nothing collides.
    **Downgrade:** a build from before this merge (database version 18) cannot open a version 19
    database: Room has no 19 to 18 migration and the bookmarks database has no destructive fallback, so
    it throws `IllegalStateException` when it opens the bookmarks. Android refuses a lower
    `versionCode` anyway, except over `adb install -d`; uninstalling deletes the bookmarks. A
    **rollback release** under "Package and version scheme" (a higher `versionCode` with older source)
    must therefore keep `DB_VERSION = 19`, `MIGRATION_18_19`, the `redirectClipboard` field in
    `BookmarkEntity` and its line in `BookmarkConverter`, or every updated device loses its bookmark
    list.
  - `LibFreeRDP.java`: upstream now adds `/cert:ignore` only if "Accept all certificates" is set
    (`ApplicationSettingsActivity.getAcceptAllCertificates`). The fork removed both (package 1.6), so
    the conflict was resolved to no `/cert:ignore`; the getter stays in upstream's file, unused. Also new
    and taken: a `/drive:` argument from a URI that points into the app's data directory is refused.
  - `android_freerdp.c`: `android_Pointer_SetPosition` no longer asserts on a null context.
  - Nothing changed in `build.gradle`, the `client/Android/cmake/External*.cmake` files, the NDK or
    dependency versions, or `cmake/DepVersions.cmake`, so `assets/captantan_notices.html` stays.
- **Conflicts and their resolution:** `LibFreeRDP.java` (above: no `/cert:ignore`);
  `ClipboardManagerProxy.java` (upstream's label, the fork's `ClipboardImageProvider.getContentUri`);
  `libfreerdp/codec/h264.h` (upstream's new `hevc`, `hevc444` and `yuv444` fields, then the fork's
  `captantanCodecName`, still last). Everything else merged without a conflict, including
  `SessionActivity.java`, `android_event.c` and `android_freerdp.c` with the fork's hooks.
- **Library changes the fork's native code leans on, read again:**
  - Statistics (7.1): `rdpgfx_stats_*` are unchanged (upstream dropped only its test,
    `TestRdpgfxStats.c`). `RDPGFX_CODECID_MAX` grows to `0x13` only with `WITH_GFX_AZURE` (HEVC), which
    the fork does not build; with it on, `CAPTANTAN_STATS_CODECS` (16) would no longer match and the
    graphics row would say "not reported" (by design) until `captantan_stats` learns the new IDs.
  - GFX capabilities: the client now offers H.264 only if `freerdp_codec_supported(...,
    FREERDP_CODEC_AVC420, FALSE)` (new in 3.34.0, `libfreerdp/codec/h264.c`). That probes once per
    process by creating and freeing a decoder context, so the log shows one extra "H.264 decoder
    subsystem" / "MediaCodec using" pair at the first GFX connect. If neither MediaCodec nor OpenH264
    can start, H.264 is no longer offered at all (before, it was offered and then failed). `/gfx`
    parsing (`client/common/cmdline.c`) gained AVC-mixed, AV2 and HEVC options, all of them off or not
    built on Android: `GraphicsMode`'s three arguments mean what they meant.
  - `h264_mediacodec.c`: `mediacodec_init` refuses HEVC contexts; the fork's `strncpy` of the codec
    name merged unchanged.
- **Native version string:** upstream's `cmake/GetProjectVersion.cmake` now has
  `USE_VERSION_FROM_GIT_TAG` off (it was on at 3.33.1), so `libfreerdp` reports the hard-coded
  `3.34.1`, not the git tag. The Java loader's check (`^(\d+)\.(\d+)\.(\d+).*`) still passes; the About
  page shows the fork's version name with `(3.34.1)` after it.
- **Device run** (2026-12-01, test build of `d6b2d83ed`, both devices on API 37; the log captured only
  during the run, filtered to the app and with clipboard text dropped, then deleted):

  | Row | Device | Result |
  |---|---|---|
  | Bookmarks after the update (migration 18 to 19) | phone, tablet | pass: the list and the bookmarks were there (the owner's word; bookmarks opened by ID in the log, no Room exception) |
  | Local-network question, Allow / Deny (see above) | phone | pass: asked before the connect (`REQUEST_PERMISSIONS` right after `connect from w1`); results as above |
  | Daily path: connect, Back to the list, back to the session, disconnect from the bar | phone, tablet | pass, one host (`detach ... (Back from s1)`, `attach ... (connected)`, `disconnect asked ... from the session bar`); the second host not run |
  | Clipboard both ways, "Redirect Clipboard" on then off | tablet | pass (the owner's word; nothing logs clipboard content, by design) |
  | Sound | tablet | pass (the owner's word; `Loaded aaudio backend for rdpsnd`) |
  | Physical keyboard and system-key capture | tablet | pass (`key capture on`, lock keys sent with the first key) |
  | Resize in a desktop window | tablet | pass: `request #3 ... SENT 2332x1364`, remote desktop `now 2332x1364 ... 255 ms after request #3` |
  | Statistics panel, graphics row | tablet | pass: `gfx counters: found by name (63 indices)`, decoder MediaCodec |
  | Copy in one session, paste after switching the same window to another (the `renewClipboard` follow-up) | either | not run |

  The H.264 probe of 3.34.0 shows in the log as expected: each GFX channel start logs "MediaCodec
  using ..." and "H.264 decoder subsystem: MediaCodec" twice (the probe's context, then the real one).
- **Open after this merge:** a refused local-network permission gives only "connection failed" after
  15 s (the fork could check `checkSelfPermission` when a connect fails to a local address and say
  so; the owner decides); a launch from a URI or an `.rdp` file does not ask for the permission
  (upstream's behaviour); the rows not run above.
- **How it is merged:** pull request 48 with a merge commit (`gh pr merge 48 --merge`), so that
  `3.34.1` is an ancestor of `captantan` (step 9 of the merge checklist).
- **Upstream workflows:** no new workflow file; five changed (`emscripten`, `freebsd`, `macos`,
  `mingw`, `issue-autoclose`). `issue-autoclose.yml` ("Close inactive issues", daily) now also marks
  pull requests stale after 30 days and closes them 30 days later. At this merge the upstream
  workflows were found **active** on this repository (rule 7 said disabled), and their scheduled runs
  had been running on `captantan`. On the owner's word all listed upstream workflows were disabled
  except CodeQL (rule 7); four never-run ones cannot be disabled until they appear.

**Real touch** (package 8.4)

A fourth input mode, **Touchscreen**: every finger goes to the host as a touch contact through the
input channel ([MS-RDPEI], the same channel "Pen input" sends a pen through), and the host does its
own gestures, as with a touchscreen of its own. Asked for in 8.3 (decision 4, "wanted"); first asked
as "the pen as a pen on the GNOME host", which cannot work from the client today (see "What the hosts
do"), so the owner chose this scope, with a third pen mode, "always as a pen", beside it.

- **The owner's decisions** (asked before anything was built, 2026-12-02):
  1. A fourth input mode beside direct touch, touch pointer and trackpad, named **Touchscreen** in the
     menu and the settings (stored `touchscreen`), per connection and in the session bar's input mode
     menu. Direct touch stays the default.
  2. Every finger goes to the host: the app's own pinch zoom and pan of the picture are not reached in
     this mode. A picture already zoomed stays zoomed; Reset zoom on the bar puts it back.
  3. A host with no input channel open (GNOME Remote Desktop before 49, or a channel that closed):
     fingers take the direct touch path for that session, and the window says so once.
  4. The pen is unchanged in this mode (its own setting decides).
  5. The third pen mode is "Always a pen: a host that ignores pens gets nothing" (stored `always`);
     the default stays `pen`.
- **What a finger does** (`captantan/TouchscreenInput.java`, new; its class comment is the
  reference): only fingers of a touch screen (tool type finger, source touchscreen) are sent; a
  touchpad's fingers come from a mouse source and keep their path, as do a mouse and the pen. Each
  pointer of a gesture is a contact: down, move (the latest position of every finger down, at each
  move event; the channel merges moves into 20 ms frames) and up, with the Android pointer id plus one
  as its id (FreeRDP treats 0 as no contact), in remote desktop pixels: view pixels over the session
  view's zoom, clamped to the desktop, as the pen and `SessionView.mapTouchEvent` map them, so a
  zoomed view and a desktop smaller than the window come out right. At most ten contacts at once. The
  gesture asks the scroll view not to take it, so no finger pans.
- **No contact stays down on the host.** All contacts of the gesture in progress are cancelled
  (UP | CANCELED) when Android cancels the gesture, when the window lets go of the session (Back, a
  switch to another tab, the connection list, the window closing: `SessionWindow.unbind`), when the
  window is hidden (`onStop`) and when the mode changes. When the input channel closes, the native side
  cancels its contacts too, but only in the channel's own state (below): the host cannot be told through
  a closed channel. The rest of a cancelled gesture does nothing; the next touch starts afresh. A session
  that has ended is not told (it is gone).
- **Fallback.** A gesture that begins while the host has no input channel open, or before the
  session is connected, is left to SessionView's own handlers, which treat the touchscreen mode as
  direct touch (`TouchModeSwitch.fingersAsDirectTouch`, so the one-finger drag scroll of `touch_drag`
  applies too). The window says "This session takes no touch input: fingers work as in direct touch"
  once per session, but not in the first 5 s after the connect (`SAY_AFTER_MS`): the channel opens a
  moment after the connection, and some hosts close and reopen it about a second in. A gesture whose
  channel closes half way is dropped, never turned into mouse buttons; the next touch takes the touch
  path again once the channel is back.
- **The native side** (`cpp/captantan_touch.c` and `.h`, new):
  - It calls the channel's own interface (`TouchRawEvent` for down and move, `TouchEnd`, `TouchCancel`),
    not FreeRDP's `freerdp_client_handle_touch`: without the channel that helper sends mouse events, and
    its cancel is UPDATE | CANCELED, the cancel of a hovering contact ([MS-RDPEI] 3.1.1.1), which frees
    neither its own slot nor the channel's (the channel frees a contact only once it has sent UP), so the
    channel would send the cancelled contact every 20 ms for good.
  - It shares `captantan_pen.c`'s note of the channel and its lock (`captantan_input_enter` /
    `captantan_input_leave`), and its event type: a touch event is an `EVENT_TYPE_CAPTANTAN_PEN` event
    whose action is `CAPTANTAN_INPUT_TOUCH`, which `captantan_pen_process_event` passes on. So
    `android_event.c` gets no case of its own.
  - **Timing.** The channel keeps one state per contact and sends every 20 ms, but, unlike the pen, it
    guards touch itself: a contact whose waiting state has other flags is sent as a frame of its own
    before the new state is stored (`rdpei_add_contact`). A tap (down, then up within milliseconds;
    `TouchEnd` sends UPDATE then UP) goes out as three frames and no press is lost; moves with the same
    flags merge; each finger has its own slot, so a quick change of fingers is one frame with several
    contacts; a finger that lifts and a new one with the same Android id at once find the old slot, which
    is sent as up before the new down. So touch needs nothing like the pen's `PEN_FLUSH_MS`.
  - **A channel that closes.** The channel keeps contacts that are down across a close and would send
    them again on the next channel the host opens. `captantan_pen.c`'s close handler (which runs before
    FreeRDP's common one clears the interface) has `captantan_touch_channel_closing` cancel them through
    the interface, and contacts of an older channel are then forgotten. That frees the channel's own
    slots, so nothing is sent on the next channel. The host is not told: drdynvc
    (`dvcman_channel_close`) runs the channel's `OnClose` before the `ChannelDisconnected` event, and
    `rdpei_on_close` has already dropped the callback, so `rdpei_send_frame` drops the cancel's frame. The
    host drops the contacts of a channel it closed itself (what each host does with them was not looked
    at).
  - **The host pausing touch input** ([MS-RDPEI] `SUSPEND_INPUT` / `RESUME_INPUT`). The channel hands
    these to its interface's `SuspendTouch` and `ResumeTouch`, which FreeRDP's client code leaves unset.
    `captantan_touch_channel_opened` (from `captantan_pen.c`'s open handler) sets them, and the
    interface's `custom` pointer (unused for this channel elsewhere) to the session, to log them and
    return `CHANNEL_RC_OK`; contacts are still sent during a pause. Added after the device run, for the
    open item below; not run on a device.
  - While the connection is not active (a reactivation), new contacts and moves are not sent; a lift or
    a cancel of a contact that is down still is.
- **The channel is asked for on every connection** (`PenInput.wantsChannel` returns true; was: only
  with `pen_mode` = `pen`). It cannot be loaded into a running session, and the touchscreen mode can be
  chosen from the bar at any time; with the channel loaded and nothing sent through it, fingers, a
  mouse and a touchpad behave as without it (the pen package's run on the Windows host), and `pen`, the
  default, already loaded it for nearly every connection. Rather that than a mode that works only after
  a reconnect.
- **The pen mode "always"** (`PenInput.Mode.ALWAYS`): the pen is a pen on every host that opened the
  channel and whose protocol has pen events, whatever system it names: `PenInput.asPen` leaves out its
  "says it is Windows" test. The native side needed no change (it only reports
  `CAPTANTAN_PEN_STATE_WINDOWS`). For a host that starts injecting pens; on the GNOME host today the pen
  then does nothing at all.
- **Where events come from.** `PenInput` sets the session view's touch listener; it offers each event
  to the pen first and then to `TouchscreenInput` (`onTouch(ev) || touchscreen.onTouch(ev)`), so a pen
  stroke is never a touch, and SessionView is not edited. What neither takes goes on to SessionView's
  `onTouchEvent`, as before.
- **Settings** (`ConnectionPrefs`, "RDP options", "Touch input"; stored names permanent):

  | Key | Values (stored names) | Default | Notes |
  |---|---|---|---|
  | `touch_mode` | `direct`, `touch_pointer`, `trackpad`, `touchscreen` | `direct` | `touchscreen` new in 8.4; also from the bar's input mode menu |
  | `pen_mode` | `pen`, `scroll`, `always` | `pen` | `always` new in 8.4 |

  The editor's note under the category (`captantan_touch_note`) and the help page (both languages)
  describe the mode and "always a pen".
- **Log** (tag `captantan.touch`, INFO; windows and sessions by number, no titles):
  - `path: w<n> s<n>: fingers as touch (input channel)` or `fingers as in direct touch (not connected |
    the host has no input channel open)`, whenever a session's path changes;
  - one line per gesture sent as touch: `gesture: w<n> s<n>, <n> contact(s) (<n> at once), <ms> ms,
    <n> moves, lifted | cancelled (Android cancelled the gesture | the input mode changed | the window
    let go of the session | the window was hidden | the window shows another session) | dropped (the
    input channel closed) | ended (the session ended)`. No line per move;
  - native: `channel: the input channel closed with <n> contact(s) down, cancelled, session 0x...`
    (cancelled in the channel's state; the host is not told);
  - native, since after the device run (not run on a device): `channel: the host paused touch input,
    session 0x...` and `channel: the host resumed touch input, session 0x...`;
  - the fallback's message: `say: w<n> shows a message (touchscreen: w<n> s<n> <why>)` (`captantan.session`);
  - `captantan.pen`'s connect line names both modes: `connect: bookmark <id>, pen mode <m>, touch mode
    <m>: the input channel is asked for (/multitouch)`; the pen's path line adds `; pen mode always, the
    host does not say it is Windows and may ignore pen events`; `captantan.trackpad`'s mode line for
    `touchscreen` adds `fingers to the host as touch where it has the input channel, else direct touch`.
- **Upstream files edited** (each marked `captantan fork`): `cpp/CMakeLists.txt` (the two new files),
  `services/LibFreeRDP.java` (the comment of the `/multitouch` line; the line itself is the pen's). At a
  merge: see the checklist under "Merging a new upstream release" (Pen input, Real touch).
- Ours, changed: `PenInput.java` (`Mode.ALWAYS`, `asPen`, `wantsChannel`, the listener, `nativeState`
  package-private), `captantan_pen.c` and `.h` (the shared event head, the lock for touch, the close
  hook), `TouchMode.java` (`TOUCHSCREEN`), `TouchModeSwitch.java` (the fourth mode,
  `fingersAsDirectTouch`), `TrackpadInput.java` (the fallback's direct touch path), `SessionWindow.java`
  (owns the `TouchscreenInput`; `bind`, `unbind`, `onStop`), `captantan_strings.xml` in both
  languages, the help pages, the new icon `captantan_ic_touchscreen`.
- **What the hosts do** (from their source, before the run):
  - **Windows** takes touch contacts as a touchscreen (Windows App's own path). With the channel's
    default ready flags (`CS_READY` all on) it shows touch feedback.
  - **GNOME Remote Desktop 49 or later** opens the channel and injects touch contacts through libei,
    without their pressure, orientation or rectangle. Its pen callback drops every pen event ("Missing
    libei-API to submit (multi-)pen events"); its "pen events yes" is only the flag
    `SC_READY_MULTIPEN_INJECTION_SUPPORTED`, which it sets for every client. libei's main branch has
    gained an `ei_stylus` interface that the host does not use yet.
  - Before 49 GNOME has no input channel: the fallback.
- **Device run** (2026-12-03, the owner's phone and tablet, both hosts, the build of run 46825466654 with
  its SHA-256 checked on each device before and after; only the app's `captantan.*` log lines captured):

  | Row | Device | Result |
  |---|---|---|
  | Windows, touchscreen: tap, double tap, long press (right click), one-finger scroll with inertia (browser, editor), pinch in an app that zooms, two-finger tap, drag a window by its title bar, select text, touch keyboard on a text field | phone, tablet | passed. The touch keyboard appears on a text field once Windows' "Show the touch keyboard" is set to Always (Windows counts the session's keyboard as attached); the help page says so. Once, in the first session, Windows ignored every touch for about 40 s after the mode was switched on from the bar (about 30 gestures, all handed to the channel, none refused) and took them after the mode was switched off and on; it did not come back in the same steps, in a session started in the mode, or for the rest of the run (see open items) |
  | Windows, touchscreen: a mouse, the touchpad and the pen as before | tablet | passed (owner's report; mouse and touchpad clicks are not logged) |
  | GNOME, touchscreen: tap, scroll in a GTK app and a browser, the overview's touch gestures, drag a window | phone, tablet | passed: two- and three-finger gestures reach the host. GNOME closed and reopened the input channel with its other channels as the session moved to a new connection after the login; touch carried on |
  | Leaving mid-gesture (Back, the tab strip, the switcher): no finger left down | phone | passed on both hosts (the log: "cancelled (Android cancelled the gesture)", nothing left down on the host) |
  | Mode switched from the bar in a running session | phone, tablet | passed |
  | Desktop window and full screen; view zoomed or desktop smaller than the window before entering the mode | tablet | passed: desktop window and a window covering the display (the remote desktop resized to it and touch landed); the zoomed case on the owner's report |
  | Fallback (a host without the channel) | none at hand | not run |
  | Pen "always" on the GNOME host (expected: nothing); on Windows unchanged; back to the default | tablet | passed: on GNOME the strokes went as a pen (path "pen mode always, the host does not say it is Windows") and the host did nothing with them; back on the default the pen scrolls; on Windows unchanged (owner's report) |
  | Daily path in direct touch | phone, tablet | passed |

- **Open after the run:** the one time Windows ignored touch after the mode was switched on (above). The
  build of the run did not log the host pausing touch input; since then the client logs each pause and
  resume (`channel: the host paused touch input` / `resumed touch input`, `captantan.touch`). If it comes
  back, those lines tell a pause by the host from touch that the host took and did nothing with. This
  logging was added after the device run and has not been run on a device.

- **Not in this package:** pressure, orientation and contact size of a finger (Android reports them;
  GNOME drops them, Windows' use of them was not looked at); the `CS_READY` flags (touch visuals) are
  FreeRDP's defaults; a pen as touch on a host without pens (the owner kept the pen unchanged); a way to
  zoom or pan the local picture in this mode other than Reset zoom.

**Upstream 3.34.2 merged** (2026-12-08; `3.34.1..3.34.2` is 264 files, +14876 / -1637, 8 of them in
`client/Android`, all from "[client,android] copy HTML through the clipboard", upstream #14384)

- **What upstream brought to the Android client: formatted text through the clipboard.**
  - Server to device: when the server offers "HTML Format" beside text, `android_cliprdr.c` asks for the
    HTML first, then the text, and calls the new `OnRemoteClipboardHtmlChanged(text, html)`;
    `SessionActivity` writes one clip with both (`ClipboardManagerProxy.setClipboardHtml`,
    `ClipData.newHtmlText`). Without HTML, text and images go as before.
  - Device to server: a clip with an HTML part, or styled text without one (`coerceToHtmlText`), goes
    through the new `onClipboardHtmlChanged(text, html)` and the native
    `freerdp_send_clipboard_html_data`; the native side keeps the HTML beside the text
    (`localHtml` in the context, the clipboard itself holds one format) and offers "HTML Format" in the
    format list. A text or image clip clears it.
  - `android_cliprdr_uninit` frees the HTML and now also sets `afc->clipboard` to null, which the
    event loop's clipboard case already checks.
- **What the fork added after the merge commit:** `SessionHost.OnRemoteClipboardHtmlChanged` (the new
  `LibFreeRDP.UIEventListener` method; without it `SessionHost` does not compile) passes the call on with
  `toWindowUi`, as `OnRemoteClipboardChanged` does. `SessionHost` is the only implementer of the
  interface besides `SessionActivity`, and `SessionActivity` the only implementer of the proxy's
  `OnClipboardChangedListener`.
- **The fork's clipboard rules hold for HTML, decided after reading the fork's diff of each of the eight
  files against `3.34.1`** (none of them has a fork edit in the clipboard path except the provider
  authority in the proxy and `renewClipboard` in `SessionActivity`), so nothing else was changed:
  - "Redirect Clipboard" off: both new `SessionActivity` methods check `isClipboardEnabled()`, as the
    text ones do, and the session is started with `-clipboard`, so the channel is not loaded at all.
  - No echo: the proxy writes the HTML clip with its own label `mLabel`, and the label test in
    `onPrimaryClipChanged` runs before the item is read, so it covers HTML, text and images alike.
  - `renewClipboard` (a window switched to another session): the new proxy has a new label and its
    `getPrimaryClipManually` takes the same path, so a formatted clip copied in session A reaches
    session B in the same window, as text does. Between two windows each proxy has its own label.
  - A session no window shows: `toWindowUi` drops the server's HTML as it drops text (not replayed on
    attach); on attach the device's clipboard, formatted or not, is sent as on every focus gain.
  - Logging: the only new log line in the clipboard path is `WLog_WARN "SetEvent failed"` in
    `android_cliprdr.c`; the new Java and native code prints no clipboard content. Unchanged and
    older than the fork: `send_clipboard_data: (%s)` in `android_freerdp.c` prints plain text at
    WLog's DEBUG level, which the app does not enable (WLog's default is WARN; nothing in
    `client/Android` sets `WLOG_LEVEL`). The new HTML native has no such line.
- **Non-Android changes that reach the client, read:**
  - Transport (#14360): a blocking write that makes no progress for `TcpAckTimeout` (9 s by default,
    the app does not change it) now fails and tears the connection down through the normal error
    path, instead of holding the session thread for good on a half-dead connection (the peer's
    receive window stuck at zero, no reset). On the phone that is a network change that the TCP
    stack does not notice; the session now drops and reconnects. The fork's IO callbacks (7.1 wraps
    `TCPConnect` and `TransportDisconnect`) are not on this path.
  - OpenH264 (#14416): the version check moved to cover the decoder too, but it is compiled only with
    `WITH_OPENH264_LOADING` (off by default; the fork links `libopenh264.so`, which the compile check
    asserts), so nothing changes here. MediaCodec is still tried first.
  - Channel lock (#14444, #14466): `freerdp_channels_data` now holds `channelsLock` while a static
    channel's receive callback runs (and #14466 releases it on a channel without open data). Without
    `WITH_RDPEUDP` (off in the fork) that lock is taken only there and when a channel is loaded, both
    on the session thread, and not on the write path. The fork's locks in `captantan_pen.c`,
    `captantan_disp.c` and `captantan_stats.c` (`captantan_touch.c` has none) guard their own state;
    the pen's is also held around its sends on the input channel, and the write path takes no
    `channelsLock`. The other way round, no fork callback runs under `channelsLock`: the input and
    display channels are dynamic, and `drdynvc` hands static channel data to its own thread before
    any of their callbacks run. So there is no lock order between them. For the record,
    upstream's `channel_clear_bridge` takes `dataLock` then `channelsLock`, the reverse of the data path,
    but both are under `WITH_RDPEUDP` only.
  - Sound: `rdpsnd_main.c` marks the device closed before a format change tears it down (a failed
    reopen no longer leaves a stale "open" state) and closes the device on `CHANNEL_EVENT_DETACHED`
    (a session taken over by another instance; the Android client does not detach). The ALSA, Pulse
    and WinMM fixes are not built for Android. Microphone (`audin_main.c`): the device is tried with
    the negotiated channel count, then stereo, then mono, and the frames per read are capped at one
    second (10 ms before the server gave a size), which shortens a blocking AAudio/OpenSL ES read at a
    close; a failure to find a format is now logged. The FFmpeg DSP fix (16-bit PCM is signed) does not
    apply (FFmpeg off).
  - Also read where the fork's code leans on it: `connection.c`'s `rdp_client_reconnect` now reconnects
    the channels also when `freerdp_connect` retried a lost connection before `PostConnect` (display
    control sees an ordinary channel close and open); `h264.h` gained two encoder fields in the middle
    of `S_H264_CONTEXT`, the fork's `captantanCodecName` is still last; `drdynvc` caps the version it
    answers at 3; `gfx.c` passes the surface size to the planar decoder; the persistent GFX cache's
    slots are one-based (only with a persistent cache, which Android does not turn on); `tcp.c`'s
    change is in the multi-address connect (remote assistance), not a bookmark's connect.
    `rdpgfx_stats_*`, `timer.c`, `disp_main.c`, `rdpei_main.c`, `capabilities.c`, `autodetect.c`,
    `transport_io.h`, `h264_mediacodec.c` and `keycode.c` are unchanged.
  - `cmake/`, `client/Android/cmake/` and `.github/workflows/`: only `GetProjectVersion.cmake`
    (`3.34.2`); no dependency version changed, so `assets/captantan_notices.html` stays. No new or
    changed upstream workflow; `gh workflow list -a` shows the upstream workflows still disabled
    except CodeQL.
- **Security advisories:** the 100 newest in upstream's list were read on 2026-12-08; none has a patched
  version newer than `3.34.0`, so 3.34.2 fixes no published advisory.
- **Conflicts:** none. The merge commit holds only the merge; the `captantan fork` marks and the set of
  files that differ from upstream are the same before and after (step 6). No database migration.
- **Native version string:** `3.34.2` (hard-coded upstream, as since 3.34.0).
- **Version:** `3.34.2-captantan.1` / `3340201`.
- **Device run** (2026-12-16, the check's `rdp-preview-apk` of `71166283a`, phone; its SHA-256 on the
  device checked against the artifact before and after; nothing captured, no log taken):

  | Row | Windows host | GNOME Remote Desktop host |
  |---|---|---|
  | Plain text, phone to session and session to phone | pass | pass |
  | Formatted text both ways, formatting kept | pass | pass |
  | Copy in one session, paste in another (the `renewClipboard` path) | pass | pass |
  | "Redirect Clipboard" off: nothing passes | pass | pass (met first by accident: a paste "failed" on a connection that had it off) |
  | Connect | pass | pass |
  | Touchscreen mode: tap, drag, scroll | pass | pass |

  All results are the owner's word ("it all worked").

**Upstream 3.35.0 merged** (2026-12-19; a feature release: `3.34.2..3.35.0` is 428 files, +39389 / -4861,
19 of them in `client/Android`)

- **A merge from a side line.** `3.34.2` is not an ancestor of `3.35.0` (`3.34.1` is): the two share
  `ef7ef2b4e`, 3.34.2 has 236 commits of its own and 3.35.0 has 756. All but three of the 236 have a
  twin with the same patch in 3.35.0, and those three are there with other context (`8cb6d5157`,
  `bd6e2efb0`, `ecf5a2be9`). Git's own merge stopped on 42 files, 36 of which the fork never touched, and
  would have kept 3.34.2's lines silently in two more: `libfreerdp/utils/channel_pdu_tracker.c` (the
  "fragmented PDU checks", which 3.35.0 has **reverted**, `ad1dbac0a`) and
  `libfreerdp/codec/test/TestFreeRDPCodecH264.c` (a test called twice). So the tree was built by the rule
  now in step 3 of "Merging a new upstream release". For each of the 236 commits, the lines missing
  from 3.35.0 were looked up: each was reworked by a later commit, none is lost.
- **Proof, on the merge commit:** the files that differ from `3.35.0` are the same 227 that differed from
  `3.34.2`; the `captantan fork` marks are the same; the fork's diff of each upstream file it edits is
  the same but for two places: the core manifest (below) and the two lines of `SessionActivity` the
  fork takes out (upstream put a null check around `GlobalApp.freeSession`, which the fork does not
  call). Five hunks needed a hand: the core manifest's `configChanges`, an import in
  `ApplicationSettingsActivity`, that `freeSession`, the image clip in `ClipboardManagerProxy` (the
  fork's authority, upstream's new `setPrimaryClip` wrapper) and `h264.h` (the fork's field stays last).
- **New: an encrypted backup of the connections** (Settings, "Backup & Restore"; upstream #14491,
  #14541). It writes every field of every saved connection, passwords included, to one file through
  the system's file picker, encrypted with a password the user types (AES-256-GCM, the key from
  PBKDF2-HMAC-SHA256 with 600000 rounds). An import adds the connections the list does not have
  (label, host, port and user name all equal means it has it) as new rows; a file of a newer
  database version is refused. The file can be read by upstream's app, and its texts say aFreeRDP.
  - **What a backup does not have:** everything the fork keeps by bookmark ID in
    `captantan_connection_prefs` (rule 5): graphics mode, remote scale, key capture, the session bar's
    mode, edge, opacity and full-screen switch, touch mode, pointer speed, scroll and drag, pen mode,
    and the last window bounds. An imported connection has a new ID, so it starts with the
    defaults. Also not in it: the app's settings, accepted certificates (by host, not by ID), the quick
    connect history and the launcher's pinned shortcuts (they hold the old ID; one whose connection is
    gone opens the connection list). Whether a later package adds the fork's settings is the owner's decision.
    Both help pages say what the file holds.
  - **No setting reaches the wrong connection.** IDs are `AUTOINCREMENT` and never used again within a
    database; but `AppDatabase` deletes a file it cannot open and starts a new one at 1, while the
    fork's preferences stay, and the time after that is when a backup is imported. Hence
    `ConnectionPrefs.keepOnly` before the insert. The preferences are the only store of the fork on the
    device keyed by bookmark ID; tabs, the switcher and the window registry hold IDs only while the
    process lives.
  - **The password dialog is the fork's** (`captantan/BackupPasswordDialog.java`,
    `layout/captantan_backup_password_dialog.xml`): Material 3 fields as in `CredentialsDialog`,
    mistakes said at the field, and it comes back after a rotation or an unfolding, with empty fields
    (they are out of the saved state). Upstream's is lost then and leaves the picker's empty file. The
    screen itself needs nothing: `SettingsStyle` and the theme's `alertDialogTheme` cover it.
  - **Logs.** Upstream logged the exception of a failed check or import. A `JSONException` quotes what
    it could not parse: the file the user picked, or the decrypted bookmarks. The fork logs its class.
    The other new lines (export failed, the empty file not deleted) have the provider's error and the
    document's URI, no content.
- **Session window, `configChanges`:** upstream adds `uiMode`, `fontScale`, `layoutDirection` (the fork had
  them since 3.2) and `locale`. The fork leaves `locale` out: its window builds its texts once, and
  recreating it for a new language costs nothing but the on-screen keyboard and the zoom, since
  sessions outlive their window. Light, dark and font size change without a recreation as before.
- **Other Android changes, taken as they are:** `.rdp` links with `http` and `https` are no longer offered
  to the app (no feature of the fork used them); gateway user, domain and password are escaped and
  `/app:` values quoted in `LibFreeRDP` (the fork adds no argument with text a user typed); a clip too
  large for Android is logged and dropped instead of a crash, in a wrapper that all three writes use,
  with the proxy's label; Java strings are made with `NewStringUTF` (emoji from the host; the fork's
  native code already did); an `.rdp` file that cannot be read says so and closes the editor.
- **New channels that the Android client loads: keyboard, mouse and the cursor may leave the main
  channel.** `rdpeci` (Core Input, [MS-RDPECI]) and `rdpemsc` (Mouse Cursor, [MS-RDPEMSC]) are built by
  default and loaded when `SupportMultitransportUdp` is set, which is its default, also in a build
  without UDP like this one. A host that opens them (upstream: Windows 11 and Server 2022 23H2 and
  later) then gets keyboard and mouse events on a dynamic channel over the same TCP connection;
  before it opens, after it closes and when a send fails they go on the main channel as before.
  The events are made by the same code (`fastpath.c` hands them over at the end), so
  `captantan_keyboard.c`, the trackpad and direct touch need nothing. Cursor updates are handed to the
  session thread (`rdp_defer`), where the Java callbacks have always run. Touch and pen stay on
  `rdpei`, which is unchanged, as are `disp_main.c`, `timer.c`, `autodetect.c`, `capabilities.c` and
  `freerdp_client_handle_pen`/`_touch`. Log: `keyboard and mouse input now go on a dynamic channel`,
  `pointer updates now come on a dynamic channel`. `/multitransport:tcp-only` would turn both off.
- **H.264:** the decoder's picture is read in place. `h264_mediacodec.c` still asks for planar output;
  a decoder that answers with NV12 (older OMX ones) is converted directly instead of being split into
  I420 first, some vendor formats are known by name, a tiled one is refused with an error. More than
  1080 region rectangles in a frame are accepted up to a bound (Windows Server sends them). The SPS
  rewriting is for encoders (camera redirection). MediaCodec is still before OpenH264, and the fork's
  two log lines and the codec name are where they were.
- **Statistics panel:** upstream's channel counts decoded, failed and empty pictures and decode times per
  codec, after the counters the panel reads, whose order is unchanged (`captantan_stats.c` checks it by
  name). Upstream's new `rdpgfx_stats_decoder_backend` says "MediaCodec", not which codec, so the fork's
  addition stays. Decode times are there for a later package.
- **Graphics channel:** graphics commands before the server's Caps Confirm are ignored, and a confirm of a
  version that was not offered is an error. The 11.x capability sets need `WITH_GFX_AZURE` (off).
- **RD Gateway:** 3.35.0 keeps the gateway connection when a broker redirects the session, but only while
  the transport's disconnect callback is upstream's own. The statistics wrap it (7.1), so the fork
  connects to the gateway again, as every version before did. Not changed: there is no gateway here to
  test with.
- **PubSub** calls handlers through a typed invoker; their order, which pen, touch, display and statistics
  rely on, is the order of subscription as before.
- **Options and versions:** no new CMake option concerns this build (`WITH_RDPEAR_INPROC_FALLBACK`,
  `WITH_CLIPRDR_FILE_WIN32`, `WITH_LSA4POSIX`; libsmb2 is optional and not there), no dependency
  version changed and nothing new is packaged, so `assets/captantan_notices.html` stays. The two new
  MPL-2.0 files (`BackupViewModel.java`, `BackupCrypto.java`) are under its line about the client's own
  sources. The new channel `rdaccess` (speech and braille relay) is off by default and not built.
- **Workflows:** no new file; `abi-checker` and `emscripten` changed, both disabled here. Active on
  2026-12-19: `captantan-android` and CodeQL.
- **Security advisories:** the 100 newest were read on 2026-12-19; none has a patched version newer than
  `3.34.0`.
- **No database migration** (`DB_VERSION` stays 19). **Version:** `3.35.0-captantan.1` / `3350001`; the
  native library says `3.35.0`.
- **Device run** (2026-12-22, the tablet, test build of `a11cea008`; the table is in PR #52), Windows and
  GNOME hosts: connect and work, the decoder in the statistics, keyboard, mouse and the server's cursor
  shapes (text, fields, window borders), rotate and resize, plain and formatted copy both ways, touchscreen
  mode, pen and sound: all pass. Not run: light/dark, font-size and language change during a session, the
  backup (export, import, wrong password, a file that is no backup) and unfolding the phone (the fork's
  resize code is unchanged; upstream's graphics changes under it pass with rotation).

**Upstream 3.35.1 merged** (2026-12-29; a bugfix release: `3.35.0..3.35.1` is 170 commits, 254 files,
+8270 / -2228, 7 of them in `client/Android`)

- **An ordinary merge.** `3.35.0` is an ancestor of `3.35.1`. Git stopped on one file,
  `BookmarkActivity.java`, in `MainFragment.onCreatePreferences`: upstream's
  `loadPreferences(R.xml.bookmark_settings, rootKey)` replaces the three lines that named the "TEMP"
  file, and the fork's `ConnectionOptions.addTo(this)` stays after it. `aFreeRDP/build.gradle`,
  `freeRDPCore/build.gradle` (upstream adds JUnit for unit tests, which the compile check does not
  run), `GlobalApp.java` and `libfreerdp/codec/h264.c` merged by themselves.
- **Proof, on the merge commit:** the files that differ from `3.35.1` are the same 230 that differed
  from `3.35.0`, the fork's added and removed lines in each of them are the same, and the
  fork's marks are the same 389.
- **The bookmark editor's draft is in memory now** (upstream #14695). Upstream's editor kept the
  bookmark being edited, passwords included, in a preferences file "TEMP" until the next edit. It is
  now `domain/BookmarkEditStore`, a `PreferenceDataStore` owned by `BookmarkViewModel`; Save reads a
  copy of it, `GlobalApp` deletes the old file (and its device-protected twin) at every start, and
  `setSettingsChanged` is gone: "save?" on Back is asked when the store changed. Two fork files
  leaned on the old way and were changed to follow:
  - `captantan/ConnectionOptions.java` called `setSettingsChanged(true)` (a compile error after the
    merge). A change of the fork's options now counts up a key of its own in the store
    (`captantan.connection_options.changed`; `BookmarkBase.readFromEditStore` reads only its own
    keys, so it never reaches the bookmark), and again after the bookmark has loaded if the options
    were changed before (the load clears the store). The preferences call the store only for a
    changed value, so nothing changed still asks nothing.
  - `captantan/CredentialsDialog.java` read and wrote the file named by the main screen's preference
    manager. That still compiled, but after the merge it would have written a file the editor no
    longer reads: the credentials would not have been saved, and the password would have been on
    disk again. It now reads and writes the three keys in the store (only a value that differs is
    written). What is typed over a rotation was kept by the fields' own saved state, so the password
    went into the activity's saved state, which leaves the process; it is now kept in a ViewModel of
    the dialog (`CredentialsDialog.Typed`), with the fields' state saving off. A dialog that the
    system brings back after the process was restarted has nothing typed to show (and the editor has
    lost its draft too): it closes at once, so OK cannot write empty fields over the loaded ones.
  - No other fork code touched the old storage (`"TEMP"`, `getSharedPreferencesName`,
    `setSharedPreferencesName`, `setSettingsChanged`, `writeToSharedPreferences`,
    `readFromSharedPreferences` and `SharedPreferences` in the editor's files: none left but
    upstream's deletion). `BookmarkEditor`'s two marked lines in the activity (install, Save on an
    incomplete bookmark) do not use it.
- **Password fields.** Upstream's fragments now set a bind listener on the two password preferences
  (`configurePasswordPreference`): password input, single line, state saving off, `setFreezesText`
  off (which does nothing for an `EditText`, whose `getFreezesText` is always true), no autofill, no
  keyboard learning. The fork's `BookmarkEditor.maskPasswords` sets its own listener later, which
  replaces upstream's; it now does the same except `setSingleLine(true)`: called after the password
  input type, that puts a single-line transformation in place of the password one, so upstream's
  gateway password would show in clear (upstream's credentials screen too, which the fork does not
  reach). The fork's layout has `maxLines="1"`. Found in the review of this merge: the fork's hooks
  (`maskPasswords`, `CredentialsDialog.hook`) ran when a screen was created, which a screen the
  system restores after a rotation or a resize never is after `install` (see "Bookmark editor:
  masked passwords"): there the password fields had upstream's listener, `setSingleLine` and all,
  and "Credentials" opened upstream's screen. Before 3.35.1 they had no listener, so the password
  showed in clear too: a fault of the earlier package, fixed now by hooking when the view is made. Still in the saved state, as in upstream:
  `EditTextPreferenceDialogFragmentCompat` keeps the value the dialog opened with (the stored gateway
  password, not what is typed) in its own state. Not changed.
- **Upstream's editor after a process restart** shows the screens' values as they were before the
  draft was loaded (the restored fragments bind to the store before the load has filled it); Save
  still stores the loaded values for every field not edited. This was so with the file too (the load
  overwrote it). Not changed.
- **H.264.** `gfx.c` passed the opposite of what was meant for `H264_CONTEXT_OPTION_HW_ACCEL`
  (`2ed78e539`): with the client's `/gdi:sw` it is now 0, which equals the new context's value, so
  `h264_context_set_option` returns before the `Uninit`/`Init` it did before. MediaCodec does not read
  `hwAccel`: one decoder start fewer per surface, the same decoder. The connection's own codec set no
  longer opens an H.264 decoder that never decoded (`33d22e67c`): one MediaCodec decoder fewer for the
  whole session. The statistics read the name from the surface's context, so they are not affected;
  logcat shows "MediaCodec using ... codec" once per surface now instead of once more at connect and
  twice per surface. AVC444 after a reset to the same size works again (`0c98b6e97`; the fork's
  resizes reset surfaces). The fork's lines in `h264.c`, `h264.h` and `h264_mediacodec.c` are as
  they were.
- **Graphics mode AVC420.** The 10.x capability sets cannot allow AVC420 without AVC444. 3.33.1 left
  them out in that case; 3.34.0 to 3.35.0 sent them with AVC on (so a server could choose AVC444 in
  the fork's AVC420 mode); 3.35.1 sends them with AVC disabled (`e4ee554c8`), so a server that prefers
  10.x would send no H.264 at all. The mode's argument is now `/gfx:AVC420,RFX,progressive,mask:0x7fc`
  (the 10.x sets filtered out), as 3.33.1 did by itself; the compile check compares upstream's list
  the mask counts in.
- **Display control.** Upstream fixed a close racing a layout send in the other clients
  (`95c2b9632`: read the channel pointer once). `captantan_disp.c` has no such race: `captantan_disp_run`
  reads `st->disp` once under the state's lock, which `captantan_disp_channel_closed` takes to clear
  it; the context stays allocated until the channels are torn down on the session thread, and the
  channel serialises a send against its close under its own lock (`disp_on_close`). Not changed.
- **Other changes that reach this client, taken as they are:** every queued channel message is sent
  per wake of the main loop, not one (`f14b40c8f`: a burst on one channel no longer holds the others
  back); the input functions hold the input lock around the active-state check and the send, which
  the disconnect takes (`5da4f9a72`; a recursive critical section, and the fork sends input from the
  session thread only); a connection that the UDP tunnel ended reconnects over TCP (no UDP in this
  build); at most 128 dynamic channels; the gateway's OUT_R1/A2 PDUs are parsed correctly and its
  receive checks the time-out (no gateway here to test with); `freerdp_http_request` verifies the
  host name (Entra ID, not used here); smart card NDR, serial, ClearCodec glyph cache and xcrush
  fixes.
- **Options and versions:** no new CMake option, `cmake/DepVersions.cmake` and `client/Android/cmake`
  unchanged, nothing new is packaged (`assets/captantan_notices.html` stays). The new MPL-2.0 file
  `BookmarkEditStore.java` is under its line about the client's own sources. No new string, no
  database migration (`DB_VERSION` stays 19), no new identifier. **Version:** `3.35.1-captantan.1` /
  `3350101`; the native library says `3.35.1`.
- **Workflows:** no upstream workflow file changed. `fuzzing` (Fuzzing testing) is listed now, active,
  after its first scheduled run on 2026-12-21 was skipped by its `FreeRDP/FreeRDP` guard; disabling
  it is the owner's decision (rule 7).
- **Security advisories:** the release names `GHSA-j42h-58pj-5pfj`, which was still unpublished on
  2026-12-29 (the API answers 404); of the 100 newest published ones, none has a patched version
  newer than `3.34.0`.
- **Device run** (2026-12-29, the phone, the compile check's test build of `3da3b6eaa` from run
  52660786624, SHA-256 `d50f0418…cb041c` before and after installing it over the 3.34.2 test build; the
  table is in PR #53): a new connection's user name and password, set in the Credentials dialog, saved
  and reopened, are there; a changed RDP option makes Back ask to save; Advanced → Gateway shows the
  password masked; after the editor is rotated (or the phone folded and unfolded), "Credentials" opens
  the fork's dialog and the password stays masked; one connection shows the picture: all pass. Not
  run: the AVC420 mode showing H.264, the decoder in the statistics, sound, resize and rotate in a
  session, and the tablet. No unit test was run (the compile check runs none).

## Package and version scheme

- `versionName = <upstream release>-captantan.<R>`, for example `3.33.1-captantan.1`.
- **Tag = `v` + versionName**, for example `v3.33.1-captantan.1`. The leading `v` and a three-number core are
  required by the release build, which asserts the tag. (Until 3.33.1 the native library's version string
  came from the git tag and the Java loader refuses to start unless it matches `^(\d+)\.(\d+)\.(\d+).*`
  (`LibFreeRDP.java`); since 3.34.0 upstream's `USE_VERSION_FROM_GIT_TAG` is off and the native version is
  the hard-coded upstream release.)
- `versionCode = MAJOR x 1,000,000 + MINOR x 10,000 + PATCH x 100 + R`. `3.33.1-captantan.1` is `3330101`.
- `R` starts at 1 after each upstream merge and goes up by one for every tag (a fix of ours, a rebuild, a
  rollback), 99 at most. Every tag needs a higher `versionCode` than everything already published.
- Both values live in `client/Android/Studio/release.properties`, a file that does not exist upstream, so
  bumping them never conflicts with a merge. The compile check asserts that the APK's `versionName` and
  `versionCode` equal them.
- **Rollback:** keep the upstream part at the newest release ever shipped and take the next `R`, even if the
  source is older. Example: 3.34.0 shipped as `3340001`; rolling back to the 3.33.1 code gives
  `3.34.0-captantan.2` / `3340002`. The bookmark database's version must never go down in a rollback:
  keep upstream's newest migration (from 3.34.1: `DB_VERSION = 19` and the `redirect_clipboard` column,
  see "Upstream 3.34.1 merged"), or updated devices cannot open their bookmarks.

## Releasing a tag

Everything goes through a pull request into `captantan` first, so the compile check has run.

1. In a pull request, set `VERSION_NAME` and `VERSION_CODE` in `client/Android/Studio/release.properties`
   (and nothing else), and merge it once the check is green.
2. Tag and release from `captantan`:

```bash
git checkout captantan && git pull --ff-only origin captantan
git tag -a v3.33.1-captantan.1 -m "3.33.1-captantan.1"
git push origin v3.33.1-captantan.1
gh release create v3.33.1-captantan.1 -R captantan/FreeRDP --title "3.33.1-captantan.1" \
  --notes "Upstream 3.33.1 with the captantan changes (see CAPTANTAN.md)." --latest
```

3. The release is built and signed outside this repository from the tag of the **latest GitHub release**. It
   clones the tag, runs `./gradlew :aFreeRDP:assembleRelease` from `client/Android/Studio` and asserts on the
   result, among other things that `applicationId` is `dev.captantan.freerdp` and that the tag equals `v` +
   `VERSION_NAME` in `release.properties`. Creating the release is what makes it build; pushing a tag alone
   does nothing.
4. If the build fails because of our code, fix it on `captantan` and release the next `R`. Do not reuse a tag
   name.

## Merging a new upstream release

Do this when upstream releases (say `3.34.0`). Work on `captantan`, in a branch and a pull request, so the
compile check runs on the merge.

1. `git fetch upstream --tags`. Check that the tag is a stable release
   (`gh release view 3.34.0 -R FreeRDP/FreeRDP`: not a draft or pre-release) and read its release notes and
   security advisories. Upstream tags have no `v` prefix. The advisories with the release that fixed them
   (look for those whose patched version is newer than the fork's base and that touch the Android
   client, its channels or the libraries it builds):

   ```bash
   gh api 'repos/FreeRDP/FreeRDP/security-advisories?per_page=100&sort=published' --jq '.[] | [.ghsa_id, .severity, ([.vulnerabilities[]?.patched_versions] | join(",")), .summary] | @tsv'
   ```

   Before merging, read upstream's Android diff (`git diff <old tag> <new tag> -- client/Android`) and,
   for each file in it, the fork's own diff (`git diff <old tag> captantan -- <file>`). Also
   `git diff <old tag> <new tag> --stat -- .github/workflows cmake client/Android/cmake`, and compare
   upstream's new CMake options with `CMAKE_ARGUMENTS` in `release.properties` (an upstream change
   may sit behind an option the fork does not set, as 3.34.2's OpenH264 version check does behind
   `WITH_OPENH264_LOADING`).
2. `git checkout captantan && git pull --ff-only origin captantan`, then a branch for the merge.
3. `git merge --no-ff 3.34.0` (the tag, never `upstream/master`). Check first whether the new tag contains
   the previous one:

   ```bash
   git merge-base --is-ancestor <old tag> <new tag> && echo "ordinary merge"
   ```

   If it does, this is an ordinary merge. **If it does not** (a point release can come from its own
   branch: `3.35.0` does not contain `3.34.2`, both carry the same fixes as different commits), git
   merges from an older base: it stops on files the fork never touched, and where it does not stop it
   can keep lines of the old release that the new one changed or took back, without a word. Then do not
   resolve by hand file by file, but build the result from the rule "the new tag plus the fork's edits":
   - `git merge --no-ff --no-commit <new tag>`.
   - Every path the fork does not change (not in `git diff --name-only <old tag> captantan`): the new
     tag's version whole (`git checkout <new tag> -- <path>`, or `git rm` if the tag has no such file),
     also for the files git merged without a conflict.
   - Every upstream file the fork changes: a three-way merge with the **old tag** as the base
     (`git merge-file <captantan's> <old tag's> <new tag's>`). Only real conflicts are left.
   - Before that, look at what the old release's own line has and the new tag lacks:
     `git cherry -v <new tag> <old tag>` (the `+` lines have no twin in the new tag), and find each one's
     code in the new tag or the commit that replaced or reverted it.

   In every merge, prove the result on the merge commit, and say so in the pull request: `git diff
   --name-only <new tag> <merge>` lists the same files as `git diff --name-only <old tag> <old head>`,
   and for each of them the fork's diff against the new tag is its diff against the old one (compare the
   added and removed lines), each difference explained.
   An upstream commit the fork cherry-picked merges cleanly
   once its original arrives; check that its lines are there once (3.34.1 did this for `b1ced020d`).
   Commit the merge with only the conflict resolutions in it; every other fix goes in commits after it,
   so the review can tell them apart.
4. Resolve conflicts keeping our edits and taking upstream's everywhere else. The usual places:
   - `client/Android/Studio/aFreeRDP/build.gradle`: keep our `applicationId`, the commented-out signing
     config on `release`, and the `apply from: 'captantan.gradle'` line; take everything else.
   - `client/Android/cmake/External{OpenSSL,OpenH264,FFmpeg}.cmake`: keep `CAPTANTAN_MAKE_JOBS` in the `make`
     command lines.
   - `freeRDPCore/src/main/AndroidManifest.xml`, `ClipboardImageProvider.java`, `ClipboardManagerProxy.java`:
     keep the authority following the application ID. Keep `renewClipboard` in `SessionActivity`'s
     `windowPorts.setSession` while the proxy ignores clips by a per-instance label (3.34.1); if upstream
     ties the label to the session instead, drop it. A new clipboard path upstream adds (3.34.2: HTML)
     must keep the fork's rules: `SessionActivity` reads and writes the device's clipboard only if
     `isClipboardEnabled()`, every clip the proxy writes carries `mLabel` (so it is not sent back), a
     server-side change reaches the window through `SessionHost.toWindowUi` (dropped while no window
     shows the session), and no log line prints clipboard content (grep the new lines of the
     clipboard files for `Log.`, `WLog_` and `printf`).
   - A new JNI native or Java callback in upstream's Android client (3.34.2:
     `freerdp_send_clipboard_html_data`, `OnRemoteClipboardHtmlChanged`) is found by name at run
     time, so a mismatch compiles and fails only on a device: add the export and the callback's name
     and signature to the compile check's assertions.
   - `data/AppDatabase.java` (upstream's Room schema): a new migration merges cleanly. Read it: it must
     keep existing rows (the owner's devices hold real bookmarks), and the fork has no column of its own
     (rule 5). Write in this file what a downgrade does, and keep the newest migration in a rollback
     (see "Package and version scheme"). A new bookmark setting also needs its Italian string and, if it
     changes what a session does, a look at whether `SessionHost` or `SessionWindow` must follow it.
   - The bookmark backup (upstream's since 3.35.0; see "Upstream 3.35.0 merged"):
     `ApplicationSettingsActivity.java` keeps the two calls of `captantan/BackupPasswordDialog` in place of
     `showPasswordDialog` (upstream's method stays, unused: carry a change to it into the fork's dialog);
     `BackupViewModel.java` keeps its two log lines without the exception and `ConnectionPrefs.keepOnly`
     before `insertAll`. Read every new log line there: no password, bookmark or file content. If
     upstream adds another way to create bookmarks, call `keepOnly` there too.
   - A new runtime permission request in upstream's `SessionActivity.connect`: the fork's connect path
     goes through that method (bookmark launches and quick connect, not `connect(Uri)`); one in
     `connectWithTitle` or later would be bypassed and belongs in `SessionWindow.start`. Add the
     permission to the compile check's manifest assertions.
   - `SessionActivity.java`, `LibFreeRDP.java`, `KeyboardMapper.java`: upstream edits these often. Re-apply
     our hooks (find them with `git grep -n "captantan fork"`). If upstream has landed the same feature,
     prefer upstream's and drop ours, and update this file.
   - `SessionActivity.java` (package 2.1) needs more than re-applying. Read upstream's change to the file
     first (with `P=client/Android/Studio/freeRDPCore/src/main/java/com/freerdp/freerdpcore/presentation`,
     `git diff <old tag> <new tag> -- $P/SessionActivity.java`). Then:
     - Keep the hooks listed under "Sessions outlive their window". After the merge the activity must
       not contain any of: `setUIEventListener(this)`, `sessionViewModel.register(`,
       `new ConnectThread(`, `GlobalApp.freeSession(`, `LibFreeRDP.setForeground(`, `activeSession`,
       or a `LibFreeRDP.disconnect(` in `onDestroy`. Each of those would give the session back to the
       window. In the output of this, only comments may match:

       ```bash
       git grep -n -E 'setUIEventListener\(this\)|sessionViewModel\.register\(|new ConnectThread\(' -- $P
       ```

       ```bash
       git grep -n -E 'GlobalApp\.freeSession\(|LibFreeRDP\.setForeground\(|activeSession' -- $P
       ```

     - A change inside one of the eight unused listener methods (`OnSettingsChanged`, `OnGraphicsUpdate`,
       `OnGraphicsResize`, `OnAuthenticate`, `OnGatewayAuthenticate`, `OnVerifiyCertificateEx`,
       `OnVerifyChangedCertificateEx`, `OnExperimentalFeature`) merges without a conflict and does
       nothing. Take the merge, then carry the change into the method of the same name in
       `captantan/SessionHost.java` (the prompts stay ours).
     - A new method in `LibFreeRDP.UIEventListener` stops `SessionHost` from compiling. Implement it
       there: pass it on with `toWindowUi(...)` if upstream's activity handles it on the window's side,
       handle it in the host if it is about the session.
     - A change in `connectWithTitle` conflicts with our one-line body. Whatever upstream now does there
       before connecting belongs in `SessionWindow.start` or `SessionHost.connect`.
     - A change in `onSessionConnected`, `onSessionFailed`, `onSessionDisconnected` or `bindSession`
       merges cleanly and is live: `SessionWindow` calls them through `windowPorts`. They must stay safe
       to call for a session that connected earlier in another window (`onSessionConnected` is called on
       every attach), and `bindSession` must not register the activity as the session's listener.
     - New state that the activity keeps per session must be reset in `windowPorts.setSession`, and new
       code that uses `session` after a post or a callback must allow it to be null.
     - If upstream separates the session from the activity itself, prefer upstream's and move what is
       left of ours onto it.
   - Translations (package 8.2): upstream's `values-<lang>/strings.xml` merge as they are (never
     edited). If the step "Check the translations" then fails, follow "At an upstream merge" under
     "Translations": translate a new upstream string into `captantan_upstream_strings.xml`, delete
     a fork entry that upstream now translates itself, rename or delete one upstream dropped. Keep
     `android:localeConfig` on `<application>` in `aFreeRDP/src/main/AndroidManifest.xml`.
   - `freeRDPCore/src/main/AndroidManifest.xml` (session activity): keep `launchMode="singleTop"` and
     no `documentLaunchMode`. The compile check fails if `documentLaunchMode` comes back.
   - `ExternalDisplayManager.java` and `SessionRequestHandlerActivity.java`: keep
     `SessionLauncher.launch(...)` as the session launch (package 2.2; it adds `SessionWindow.LAUNCH_FLAGS` or
     the new-window flags itself, so no flags on the intent, no `FLAG_ACTIVITY_MULTIPLE_TASK`, no launch for a
     result). A new place in upstream that starts `SessionActivity` from inside the app goes through
     `SessionLauncher.launch` too.
   - Package 6.2 in upstream files: `ExternalDisplayManager.java` calls `SessionLauncher.launchFromList`
     first in `launchSessionWithDisplayPicker` (in desktop windowing it launches and no question is asked;
     a pick in upstream's question reaches `SessionLauncher.launch` as the options' launch display);
     `BookmarkListAdapter.java` calls `OpenOnMenu.addTo` right after the bookmark menu is inflated (it
     needs the ids `bookmark_connect`, `bookmark_edit`, `bookmark_delete`, `bookmark_export` and the
     string `display_main_screen`); `SessionActivity.java`'s `windowPorts.relaunch` calls `onNewIntent`;
     the session activity's `configChanges` keep `density`, `fontScale`, `touchscreen` and `colorMode`
     (a move between displays is then a configuration change, not a recreation); `android_freerdp.c`
     calls `captantan_stats_gfx_ready` after upstream's handler in the RDPGFX branch.
   - Package 2.2 in upstream files: `SessionActivity.java` keeps `savedInstanceState` in the
     `SessionWindow` constructor and the `onSaveInstanceState` override (if upstream adds its own
     `onSaveInstanceState`, call `window.onSaveInstanceState` from it); `HomeActivity.java` has no
     2.2 line any more (8.3 removed `HomeSessions.attach`), and `BookmarkListAdapter.java` keeps `HomeSessions.mark`
     at the end of `onBindViewHolder`. `HomeSessions` relies on the ids `recyclerViewBookmarks`,
     `bookmark_icon1`, `bookmark_text2` and `action_search`, on the list root being a `RelativeLayout`
     (home.xml), on upstream setting the row's icon and second line on every bind, and on the search field
     being the `action_search` item's action view: if upstream renames or restyles these (7.2b may too), fix
     `HomeSessions`. `floating_toolbar.xml`: keep the sessions button inside `floating_toolbar_buttons`;
     if upstream rewrites the toolbar, put it back where its buttons are (it needs only its id).
     `settings_app_ui.xml`: keep the `captantan_new_connection_window` preference. `processIntent` keeps
     the marked line that takes missing extras as `Bundle.EMPTY` (drop it if upstream adds its own null
     check).
   - `KeyboardAccessibilityService.java`: keep `SessionRegistry.getFocusedActivity()` in both places.
     Any new reader of "the active session" must ask the registry.
   - `GlobalApp.java`: keep `SessionRegistry.init(this)` and, after it, `SessionKeeper.init(this)`
     (package 2.3) in `onCreate`, and `SessionRegistry.disconnectAll` in `DisconnectTask`. Upstream's
     `registerSessionListener` / `dispatch` (connection events posted to the UI thread, one listener per instance) is what `SessionHost` listens with: if upstream changes
     it, fix `SessionHost.connect`.
   - `SessionInputManager.java` (package 2.1): keep `releasePhysicalKeys`, which `SessionWindow` calls
     before it cuts a session's input off. `SessionWindow` also relies on `cancelPendingEvents` making
     `PhysicalKeyboard` forget its keys (5.1's `forget()` there): together they are why no key event can
     reach an instance after its window let go of it. See the keyboard files below.
   - `SessionInputManager.java`, `SessionView.java`, `SessionDialogs.java`, `TouchPointerView.java`:
     `SessionWindow` uses their public methods (`attachSession(0, null)` to cut the input off,
     `setBitmap`, `cancelPendingEvents`, `hideKeyboards`, `onSurfaceChange`, `addInvalidRegion`,
     `invalidateRegion`, `setDefaultCursor`, `setRemoteCursor`, `showProgress`, `dismissProgress`). The
     compile check catches a changed signature; a changed meaning needs a look.
   - The keyboard files (package 5.1; upstream changed them twice in early November 2026):
     - `SessionInputManager.java`: keep the `physicalKeyboard` field, its construction after
       `keyboardMapper.init`, the hook at the top of `onAndroidKeyEvent` (after the `instance == 0` check,
       before the mapper) and `physicalKeyboard.forget()` in `cancelPendingEvents`. If upstream adds another
       way for a key event to reach the mapper, the hook has to be in front of that too.
     - `KeyboardMapper.java` is not edited, but `PhysicalKeyboard` leans on it: `getModifierState`,
       `processCustomKeyEvent`, `KEYSTATE_ON`, `KEYSTATE_LOCKED`, the four `R.integer.keycode_toggle_*`,
       and `ApplicationSettingsActivity.getPhysicalKeyboardDeviceLayout`. If upstream changes the sticky
       modifiers or the setting, fix `PhysicalKeyboard`. If upstream sends real key down and key up for
       physical keyboards itself (`processAndroidKeyEvent` acting on `ACTION_UP` for more than Meta is
       the sign), prefer upstream's, drop `PhysicalKeyboard` and its hooks, and update this file.
     - `KeyboardAccessibilityService.java`: keep the ten-argument `KeyEvent` in the Escape rewrite. Its
       repeat code must keep handing over `ACTION_DOWN` events with a repeat count and the original
       device and scan code (`KeyEvent.changeTimeRepeat`); if upstream changes that, check that a held
       key still repeats once.
     - `android_event.c`: keep the include of `captantan_keyboard.h`, the case in
       `android_process_event` and the case in `android_event_free`. `captantan_keyboard.c` relies on
       `android_push_event`, on `type` being the first field of an event, and on the queue being
       emptied on the session thread. `cpp/CMakeLists.txt`: keep the two source lines.
     - `winpr/libwinpr/input/keycode.c` (`KEYCODE_TO_VKCODE_EVDEV`) is where the positions come from. If
       upstream fills one of the twelve gaps, the entry in `captantan_keyboard_override` only repeats it.
       `GetVirtualKeyCodeFromKeycode` asserts that an entry is not 0: the table has none at 3.33.1 or 3.34.1.
   - The display control files (package 3.1):
     - `android_disp.c`: keep the call to `captantan_disp_channel_opened` in `android_disp_init` (after
       `disp->custom = afc`, which `captantan_disp.c` reads), the call to `captantan_disp_channel_closed`
       in `android_disp_uninit`, and our body of `android_disp_send_monitor_layout`, which queues. A
       conflict in that function means upstream changed how it builds or sends the layout: keep ours and
       carry what upstream now puts into the layout into `captantan_disp_run` if it still applies. If
       upstream adds a caps handler, a timer, a duplicate check or its own queueing here (it sets
       `disp->DisplayControlCaps`, or the JNI function stops calling `SendMonitorLayout` on the caller's
       thread), compare it with the rules under "Live resizing"; where it covers them, prefer upstream's
       and drop ours, and update this file. Nothing but `captantan_disp.c` may call
       `SendMonitorLayout`:

       ```bash
       git grep -n 'SendMonitorLayout' -- client/Android
       ```

     - `android_freerdp.c`: keep `captantan_disp_new(instance)` as the last thing `android_client_new`
       does (it sets `instance->Redirect`, and wraps one that is already set), and
       `captantan_disp_free(instance)` in `android_client_free` before the event queue goes. If upstream
       sets `instance->Redirect` itself, set it before our call so that ours wraps it. `android_freerdp.h`: keep the `captantanDisp` pointer in `androidContext`.
     - `android_event.c`: keep the include of `captantan_disp.h` and the two cases, beside the
       keyboard's. `cpp/CMakeLists.txt`: keep the two source lines.
     - Library code it leans on, to read again if a merge touches it: `channels/disp/client/disp_main.c`
       (the caps callback and `SendMonitorLayout`, and that the channel's context outlives a channel the
       server closes), `libfreerdp/core/timer.c` (`freerdp_timer_add` with `mainloop`, which runs the
       callback on the session thread), `libfreerdp/core/connection.c` (`rdp_client_reconnect`,
       `rdp_client_reconnect_via_broker` and `rdp_client_redirect`: where the settings are reset and
       where `Redirect` is called; `rdp_client_connect_confirm_active`: whether a reconnect calls
       `DesktopResize` for the server's size, which today it does not), and the desktop clients'
       `RESIZE_MIN_DELAY` if they change it.
   - The resize controller (package 3.2):
     - `SessionActivity.java`, `onConfigurationChanged`: keep `window.onConfigurationChanged(newConfig)`
       and nothing that sends a monitor layout (`LibFreeRDP.sendMonitorLayout`) from the activity. If
       upstream changes its own resize there (a new condition, a new size source), do not take it back
       in: carry what it means into `SessionResizeController` (which sessions follow, what the size is).
       In the output of this, only comments may match:

       ```bash
       git grep -n 'LibFreeRDP\.sendMonitorLayout' -- client/Android/Studio
       ```

       (The bare name also matches the method's own definition in `LibFreeRDP.java`, which is fine.)

     - `SessionActivity.java`, `onWindowInsetsChanged`: keep the caption-bar lines after `insetsTop` and
       the `setSystemInsets` call after `scrollView.setPadding`. The four values passed must stay what
       the scroll view is padded by when the key bar is hidden: if upstream changes how the session is
       padded (a new inset type, rounded corners, a new overlay that reserves space), change the call to
       match, and say in "the viewport" above what it is now. Never pass the IME inset.
     - `SessionActivity.java`, `connect`: keep `prepareConnect(session.getBookmark())` after upstream's
       last write of the size into `screenSettings`. If upstream moves the size code, the hook moves with
       it. It also sets the remote scale (3.3), so it must stay after any upstream code that sets the
       scale of the screen settings.
   - The remote scale (package 3.3):
     - `res/xml/screen_settings.xml`: keep `app:isPreferenceVisible="false"` on the "Scale" category. If
       upstream changes its scale choices, `/scale` arguments or `ScreenSettings.setScale`, check that
       `RemoteScale.prepareConnect` still reaches `/scale-desktop` and `/scale-device` (search
       `setConnectionInfo` for `scale`).
     - The session root must stay the view whose size is the window's (id `session_root_view`,
       `match_parent`, no `fitsSystemWindows` resizing): the controller measures it.
     - `freeRDPCore/src/main/AndroidManifest.xml`: keep the six added `configChanges` values, and leave out
       `locale`, which upstream has since 3.35.0 (a new language recreates the window, which rebuilds its
       texts). Another new value that upstream adds needs the same question: does the fork's UI follow
       that change without being recreated? A value upstream removes from the original eight would make window
       size changes recreate the window again: keep it.
     - `SessionInputManager.java`: keep the first line of `PinchZoomListener.onScaleBegin`.
     - `ScrollView2D.java`: keep `recenter()` and the line after `top = lastCenterTop`. If upstream changes how `onLayout` centres the content
       (`lastCenterContentH`, `lastCenterTop`), `recenter` must still make the next layout centre it
       afresh.
     - `ExtendedKeyboardView.java`, `TouchPointerView.java`: keep `rebuild()`. If upstream adds state to
       either view (a field set after it is built) or builds it differently, `rebuild` must restore that
       state too; if upstream reads its colours from the theme at draw time, `rebuild` can go.
     - `res/values/strings.xml`: keep the two strings' texts and the two `@string` items in
       `resolutions_array`. If upstream changes the resolution choices, check what each means for
       `SessionResizeController.follows`.
     - `domain/BookmarkBase.java` is upstream's again: no edit to keep. If upstream changes
       `ScreenSettings` (`isAutomatic`, `isFitScreen`, the values), fix `follows` and `prepareConnect`.
   - `LibFreeRDP.java`: besides the removed `/cert:ignore`, keep the `NativeSessionThreads` calls in
     `connect`, `freeInstance`, `OnConnectionFailure` and `OnDisconnected` together; one missing makes
     `freeInstance` free a running session or never free one. If upstream starts waiting for connecting
     sessions itself, drop ours.
   - The session bar (package 4.1):
     - `res/layout/session.xml`: keep `android:visibility="gone"` on the `floating_toolbar` include and
       `captantan_session_bar_container` as the last child of the root (so on top of everything,
       `match_parent`). If upstream adds a view on top of the session (a new overlay), put it before the
       layer, or the bar is drawn under it. If upstream rewrites or replaces the floating toolbar, check
       that whatever it adds is either hidden the same way or reachable from the bar: a new action in
       `FloatingToolbar.Listener` gets a button in the bar (see "For later packages" above).
     - `SessionActivity.java`: keep `hideSystemBars()` public, and the `window.getBar().onWindowInsets`
       line in `onWindowInsetsChanged` (before `return WindowInsetsCompat.CONSUMED`, with the unconsumed
       `windowInsets`). If upstream starts using `Window.setCallback` or overrides `dispatchTouchEvent` /
       `dispatchGenericMotionEvent` in the activity, check that `SessionBarGestures` still sees events
       first (it wraps whatever callback is set when the window is built). In `hideSystemBars`, keep the
       icon appearance from `window.getBar().lightSystemBars()` (status bar) and `lightNavigationBar()`
       (navigation bar, package 4.2) and `BEHAVIOR_DEFAULT` from Android 12.
       In `onWindowInsetsChanged`, keep adding the reserved strip (`getReservedInsets()`) to the scroll
       view's padding: without it the docked bar covers the top of the picture. If upstream gives the
       root view or the scroll view a background of its own, check the docked colours
       (`SessionBar.styleSystemBars` sets both).
     - If upstream changes the meaning of "Hide Status Bar" / "Hide Navigation Bar" or their keys, check
       the full screen button and Back in `SessionBar.setFullScreen` / `leaveFullScreen`.
   - Trackpad mode (package 4.3):
     - `SessionView.java`: keep `TrackpadInput.onTouchEvent` in `onTouchEvent` after the mouse branch and
       before upstream's detectors, `TrackpadInput.draw` in `onDraw` inside the scaled canvas after the
       picture, and the `invert` lines in `handleTouchpadScroll` (see "Trackpad mode" above for why).
     - `SessionInputManager.getPinchZoomListener()` and `toggleTouchPointer()` are used as they are: if
       upstream changes pinch zoom or the touch pointer's toggle, check the trackpad's pinch and the input
       mode menu on a device.
   - Pen input:
     - `LibFreeRDP.java` (`setConnectionInfo`): keep the `PenInput.wantsChannel` line that adds
       `/multitouch` (since 8.4 for every connection). If upstream starts passing `/multitouch` itself,
       or sends Android touch through the input channel, drop the line and read "Pen input" and "Real
       touch" above again: a host would then get touch and pen events from two places.
     - `android_freerdp.c`: keep `captantan_pen_new(instance)` in `android_client_new` (anywhere after
       the context exists; it must run before the connection starts, since it subscribes to the channel
       events and has to come before the handlers `android_pre_connect` subscribes) and
       `captantan_pen_free(instance)` in `android_client_free`. `android_freerdp.h`: keep the
       `captantanPen` pointer. `android_event.c`: keep the include and the two cases, beside the
       keyboard's and the display's. `cpp/CMakeLists.txt`: keep the two source lines, and 8.4's two
       (`captantan_touch.c` and `.h`).
     - `SessionView.java`: if upstream starts using `setOnTouchListener` or `setOnHoverListener` on the
       session view, or handles a stylus itself (tool type, button state, pressure), `PenInput` has to
       give way or be dropped: check what a pen does on a device.
     - Library code it leans on, to read again if a merge touches it: `client/common/client.c`
       (`freerdp_client_handle_pen`: the order of its variable arguments, the assert on the channel, that
       it does nothing while the connection is not active, how it latches the barrel button;
       `freerdp_client_pen_cancel_all`; the `pens` array in `rdpClientContext`, which `captantan_pen.c`
       resets), `channels/rdpei/client/rdpei_main.c` (one state per pen, sent every 20 ms: if upstream
       gives pens the flush that touch contacts have, `PEN_FLUSH_MS` can go), `client/X11/xf_input.c` (the
       reference caller), and `libfreerdp/core/capabilities.c` (that the host's capability sets are kept
       in `FreeRDP_ReceivedCapabilityData`).
   - Real touch (package 8.4): no upstream line of its own beyond `cpp/CMakeLists.txt` and the comment of
     the `/multitouch` line. Library code it leans on, to read again if a merge touches it:
     `channels/rdpei/client/rdpei_main.c` (`TouchRawEvent`, `TouchEnd` sending UPDATE then UP,
     `TouchCancel` sending UP | CANCELED; `rdpei_add_contact` flushing a frame when a contact's flags
     change, which is why touch needs no pacing of its own; `rdpei_add_frame` freeing a contact only
     after UP; `rdpei_on_close` keeping contacts, which is why `captantan_touch.c` cancels them at the
     close; `rdpei_recv_suspend_touch_pdu` / `rdpei_recv_resume_touch_pdu` calling the interface's
  `SuspendTouch` / `ResumeTouch`, and nothing upstream setting those or the interface's `custom`, which
  `captantan_touch.c` sets to log them), `channels/drdynvc/client/drdynvc_main.c` (`dvcman_channel_close`
  running `OnClose` before `ChannelDisconnected`, why the host is not told of the cancel at a close), and
  `client/common/client.c` (`freerdp_client_handle_touch`: if upstream fixes its cancel to
     UP | CANCELED and stops falling back to a mouse mid-gesture, `captantan_touch.c` could use it). If
     upstream's Android client starts handling fingers in the session view's touch listener or in
     `dispatchTouchEvent`, check the touchscreen mode on a device.
   - Connection statistics (package 7.1):
     - `libfreerdp/codec/h264.h` (the `captantanCodecName` field at the end of `S_H264_CONTEXT`),
       `libfreerdp/codec/h264_mediacodec.c` (the `strncpy` after the "MediaCodec using" line, beside
       1.3's edit) and `libfreerdp/core/CMakeLists.txt` (the `captantan.c` source line): keep them. The
       fork's own `include/freerdp/captantan.h` and `libfreerdp/core/captantan.c` read
       `H264_CONTEXT`'s `subsystem` and the transport's `rdpTls` (`transport_get_tls`, `tls->ssl`): if
       a merge renames or moves those, fix `captantan.c` (the compile check fails if it no longer
       builds or exports its two functions). If `mediacodec_init` stops calling `AMediaCodec_getName`,
       move the copy to where the name is known. If upstream adds an API that says a context's decoder
       or a connection's TLS version, use it and drop the addition.
     - `android_freerdp.c`: keep `captantan_stats_new(instance)` in `android_client_new` and
       `captantan_stats_free(instance)` in `android_client_free` (it puts the transport's original
       IO callbacks back, which the transport calls when it is freed after the client's free).
       `android_freerdp.h`: keep the `captantanStats` pointer. `android_event.c`: keep the include and
       the two cases. `cpp/CMakeLists.txt`: keep the two source lines.
     - Library code it leans on, to read again if a merge touches it: the GFX stats API and its order
       (`channels/rdpgfx/client/rdpgfx_main.c`, `rdpgfx_stats_name_for_index`: `captantan_stats.c`
       checks the order by name and reports nothing if it changed), `libfreerdp/core/autodetect.c`
       (that `RequestReceived` and `NetworkCharacteristicsResult` are still called for a client and
       nothing else sets them), the IO callbacks (`freerdp_set_io_callbacks`, `TCPConnect`,
       `TransportDisconnect`; if anything in the client starts setting them too, chain them; since
       3.35.0 `transport_take_gateway_for_redirect` reuses an RD Gateway connection on a redirect only
       while `TransportDisconnect` is upstream's own, so never with the fork's wrapper), and
       the GFX surface's `h264` and the context's `mux` (`libfreerdp/gdi/gfx.c`).
   - `ApplicationSettingsActivity.java` (`clearCertificateCache`) and `settings_app_security.xml`: keep the
     call to `CertificateStore.clear` and the removed "Accept all certificates". `LibFreeRDP.java`: since
     3.34.0 upstream adds `/cert:ignore` when `getAcceptAllCertificates` is set; that line stays out. If upstream moves its
     certificate store again, update `CertificateStore`.
   - `LibFreeRDP.java` (`setConnectionInfo`): keep `GraphicsMode.gfxArgument` in place of the hard-coded
     `/gfx:AVC444,AVC420,RFX,progressive`. If upstream changes that string or the GFX/H.264 branch, carry
     its change into `GraphicsMode` (Best must stay what upstream sends) and re-check the argument table
     against `parse_gfx_options` and `rdpgfx_send_supported_caps`.
   - `BookmarkActivity.java` (`MainFragment.onCreatePreferences`): keep `ConnectionOptions.addTo(this)`
     after `setPreferencesFromResource`. If upstream renames the `category.settings` category, the entry
     moves to the end of the screen. `ConnectionOptions` also relies on `BookmarkViewModel`'s
     `getBookmarkLiveData`, `getSaveCompleteEvent` (posted after insert or update) and, since
     3.35.1, `getEditStore` and `isSettingsChanged` being the store's `isChanged` (a change of the
     options counts up `ConnectionOptions.CHANGED_KEY` in the store): if upstream changes those,
     fix `ConnectionOptions.Draft`. `captantan/CredentialsDialog` reads and writes
     `bookmark.username`, `bookmark.password` and `bookmark.domain` in that store. If upstream moves
     the editor's draft again, both must follow it, and no fork code may put the draft or a password
     in a file or in the saved state (the compile check greps for a named preferences file).
   - The editor's password preferences (`BookmarkEditor.maskPasswords`): the fork's
     `setOnBindEditTextListener` runs after upstream's fragments set theirs
     (`EditorFragment.configurePasswordPreference`, 3.35.1) and replaces it. Carry what upstream's
     listener adds into the fork's, except `setSingleLine(true)`, which replaces the password
     transformation and shows the password.
   - `GraphicsMode.java` (the AVC420 mode's `mask:0x7fc`): the mask counts the places of the 10.x sets
     in `capList` of `rdpgfx_is_capability_filtered` (`channels/rdpgfx/client/rdpgfx_main.c`). If
     upstream adds or moves a set there, or the build turns on `WITH_GFX_AV1`/`WITH_GFX_AV2`
     (which put sets in front), recompute it; the compile check compares the list.
   - `HomeViewModel.java` (`deleteBookmark`): keep `ConnectionPrefs.forget`. If upstream adds another way
     to delete bookmarks, add the call there too.
   - Package 8.1 in upstream files: `HomeActivity.java` keeps `HomeSessions.forward` right after
     `super.onCreate` (the connection list is the session window's page, `ConnectionPage`, which inflates
     `home.xml` and does upstream's list callbacks itself: follow a change upstream makes to the list's
     behaviour there; a new start reason for HomeActivity needs a case in `forward`).
     `aFreeRDP/src/main/AndroidManifest.xml`: HomeActivity keeps `taskAffinity="com.freerdp.session"`
     (SessionActivity's; the compile check asserts both) and `Theme.Captantan.Forward`, and the
     activities `captantan.NewWindowActivity` and `captantan.ClosePromptActivity` stay.
   - Package 8.3 in upstream files: see the table in "Sweep (package 8.3)" (`SessionActivity.java`'s
     `closeSessionActivity` and insets hooks, `HelpActivity.java`'s `openHelp`, `settings_app_ui.xml`'s
     cut-out preference, and the lines put back to upstream's in `HomeActivity.java`,
     `SessionDialogs.java` and `SessionActivity.java`).
   - `aFreeRDP/src/main/AndroidManifest.xml` (package 2.3): keep the four `FOREGROUND_SERVICE*`
     permissions, the `SessionKeepAliveService` service with its types and subtype property, and
     `SessionOpenActivity`, and (package 5.2) `CAPTURE_KEYBOARD`. The compile check fails if the
     service, a type or a permission goes missing. If upstream adds a foreground service of its own, check that its types and ours do not
     need permissions the other lacks. If upstream ever requests a permission in `SessionActivity` with
     the request code 2301, change `SessionKeeper.REQUEST_NOTIFICATIONS`: `SessionActivity` must keep
     ignoring that code in `onRequestPermissionsResult`.
   - `settings_app_power.xml` (package 2.3): keep `bounds_default="0"` on the disconnect timeout. If
     upstream gives the setting a stored default, check that it is still off.
   - `freeRDPCore/build.gradle`: keep the Material line. If upstream adds Material itself, keep the newer
     version and drop ours (and its mention here).
   - `freeRDPCore/src/main/res/values*/theme.xml` never conflicts (not edited), but read upstream's change:
     an item upstream adds to `Theme.Main` is not used (the app module's `Theme.Main` replaces it), so
     carry what is still needed into `aFreeRDP/src/main/res/values/captantan_theme.xml`, and an item added
     to `Theme.Main.Session` applies on top of ours. If upstream defines `Theme.Main` in a new
     configuration (say `values-v35/theme.xml`), add `Theme.Main` with parent `Theme.Captantan` to the app
     module in that configuration too; the compile check fails until then (it wants `Theme.Captantan` as
     the parent of `Theme.Main` in every configuration).
   - The launcher icon (package 1.7) never conflicts (the app module's files are ours). If upstream
     renames its icon resources or the manifest's `android:icon`, or adds an icon for a new
     configuration (say PNG mipmaps or `android:roundIcon`), give the app module a file of the same name
     and configuration, or upstream's icon comes back there.
   - `release.properties` and everything else that is ours only: never conflicts.
5. **Repeat the identifier search**; look at anything new that must follow the application ID:
   `git grep -n -E 'authorities|sharedUserId|accountType|<permission|targetPackage|taskAffinity|"com\.freerdp\.[a-z.]*"' -- client/Android`
   (content provider authorities, permissions, shortcut targets, literals compared with the package name).
6. Check the result: `git grep -n "captantan fork"` still lists every edit above (compare the marks
   before and after: `diff <(git grep -h "captantan fork" <old head> | sed 's/^[ \t]*//' | sort) <(git grep
   -h "captantan fork" HEAD | sed 's/^[ \t]*//' | sort)`); the files that differ from upstream are the
   same set as before the merge (`diff <(git diff <old tag> <old head> --name-only) <(git diff <new tag>
   HEAD --name-only)`, plus any file added on purpose); check upstream's `cmake/DepVersions.cmake` and
   `client/Android/cmake/` for changed dependency versions and update `assets/captantan_notices.html` if
   a packaged library changed or was added. Re-read the library code listed above for each package
   (statistics, display control, pen input) where the merge touched it.
7. Set `VERSION_NAME=<new tag>-captantan.1` and `VERSION_CODE` (for example `3.34.1-captantan.1` /
   `3340101`) in `release.properties`.
8. `gh workflow list -a -R captantan/FreeRDP` and `git diff <old tag> <new tag> --stat -- .github/workflows`:
   tell the owner what a new or changed upstream workflow would do here (scheduled ones run on
   `captantan`, the default branch) and disable one only on the owner's word (repository settings are
   the owner's). At 3.34.1 the upstream workflows were found active, not disabled (see "Upstream 3.34.1
   merged"): check the state column of every row, not only for new names.
9. Open the pull request and wait for the compile check, then a short device run with its test build.
   Merge it **with a merge commit**, never squash or rebase (every other pull request here is
   squashed): a squash or rebase drops the upstream tag as a parent, and the next upstream merge would
   start again from the old base with every change conflicting.

   ```bash
   gh pr merge <n> --merge -R captantan/FreeRDP
   ```

   Afterwards this must succeed: `git fetch origin && git merge-base --is-ancestor <new tag>
   origin/captantan`. Then release as above.

## The compile check and the test build

The workflow `.github/workflows/captantan-android.yml` runs on pull requests into `captantan`, on pushes to
`captantan` and on demand. It builds, from `client/Android/Studio`, what the release build runs
(`./gradlew :aFreeRDP:assembleRelease`, unsigned, arm64-v8a only, FFmpeg off) and then the test build
(`assemblePreview`), and asserts on both with `aapt`:

- release APK: package `dev.captantan.freerdp`, label `RDP`, `versionName` and `versionCode` equal to
  `release.properties`, arm64-v8a only, no FFmpeg libraries, no debug info in the native libraries, both
  provider authorities under the package name, the APK is unsigned, `libfreerdp3.so` links
  `libmediandk.so` and `libopenh264.so` and contains the two H.264 log lines of package 1.3, and the dex
  has the package 1.4 classes (`ConnectionPrefs`, `GraphicsMode`, `ConnectionOptions`, its `Draft`,
  `ConnectionOptionsFragment`) and the 3.3 class `RemoteScale` and the three `/gfx` arguments, and the resources have
  `xml/captantan_connection_options` and the launcher icon's `drawable/ic_launcher_background` (1.7: only
  the app module has it as a drawable); every configuration of `Theme.Main` has the parent
  `Theme.Captantan`, and the dex has Material's `MaterialAlertDialogBuilder`; the dex has
  `captantan/PhysicalKeyboard` with its four native methods and `libfreerdp-android.so` exports a function
  for each (package 5.1: they are found by name at run time, so a misnamed one would compile and fail at
  the first key); the dex has `captantan/DisplayControl` with its two native methods and `onNativeEvent`,
  and `libfreerdp-android.so` exports the two natives and looks the callback up with the expected
  signature (package 3.1); the dex has the package 2.1 classes (`SessionHost`, `SessionRegistry`,
  `SessionWindow`), and no activity in the manifest has `documentLaunchMode`; the package 2.2 classes
  (`SessionSwitcher`, `SessionLauncher`, `HomeSessions`), the toolbar button's id and the switcher's
  layouts; the dex has the package 2.3 classes (`SessionKeeper`, `SessionKeepAliveService`,
  `SessionNotifications`, `SessionOpenActivity`), and the merged manifest has the service, not exported,
  with the types `specialUse`, `microphone` and `camera` and its subtype property, the permissions
  `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `FOREGROUND_SERVICE_MICROPHONE`,
  `FOREGROUND_SERVICE_CAMERA`, `POST_NOTIFICATIONS`, `RECORD_AUDIO` and `CAMERA`, and
  `SessionOpenActivity`; the package 4.1 classes (`SessionBar`, `SessionBarGestures`, `SessionBarSettings`
  and its `Mode` and `Edge`), the bar's layer id in the session layout, its two layouts and new icons, and
  the strings `bar_mode`, `bar_edge`, `bar_opacity` and `captantan.bar` in the dex; package 4.2's
  `RemoteScaleSwitch` and `ConnectionPrefs$BoolField`, the scale button's and the settings switch's ids,
  the scale icon, its strings and the scale values, and the strings `bar_in_fullscreen`, `askAgain`,
  `ask again`, `remote scale: ` and `in full screen ` in the dex; pen input's rdpei channel in
  `libfreerdp-client3.so` (two of its strings), `captantan/PenInput`, its `Mode` and `PenProbe`, the three
  native methods of `PenInput` in the dex and exported from `libfreerdp-android.so`, the strings
  `/multitouch`, `captantan.pen` and `pen_mode`, and the pen mode's values array; package 5.2's
  `captantan/KeyCaptureController`, the `CAPTURE_KEYBOARD` permission in the merged manifest, the capture
  button's and the settings switch's ids, the two capture icons, the scale chip layout, reset zoom's id
  (back on the bar), and the strings `setKeyboardCaptureEnabled`, `hasKeyboardCapture`, `key_capture`,
  `key capture ` and ` mechanism ` in the dex (4.2's scale button and icon are no longer asserted: the
  settings sheet's chip row `captantan_bar_settings_scale` is);
- package 8.4 (real touch): `captantan/TouchscreenInput` and its native `nativeTouch` (in the dex and
  exported), `captantan_touch.c` in the build, the touch listener's hook and the fallback's, the stored
  values of `touch_mode` and `pen_mode` (whole arrays, permanent), `wantsChannel` asking on every
  connection, the log strings of the device run (Java and native) and of the host pausing and resuming
  touch input, and the resources;
- upstream 3.34.x: `ACCESS_LOCAL_NETWORK` in the merged manifest and its request in the dex, the
  per-bookmark clipboard setting's key `bookmark.redirect_clipboard`, its `.rdp` key `redirectclipboard`
  and its string `settings_redirect_clipboard`;
- upstream 3.34.2 (HTML through the clipboard): the native `freerdp_send_clipboard_html_data` exported
  from `libfreerdp-android.so` and named in the dex, the callback `OnRemoteClipboardHtmlChanged` and its
  signature in the native library and the dex, `SessionHost` passing it on with `toWindowUi`, both of
  `SessionActivity`'s HTML methods behind `isClipboardEnabled()`, and the proxy writing HTML clips
  with its label (source lines, not comments);
- upstream 3.35.0: the bookmark backup's classes and screen, the fork's `BackupPasswordDialog` in use and
  without a log line, `BackupViewModel` not logging the exception of a failed check or import and calling
  `ConnectionPrefs.keepOnly` before it inserts; and what that merge's conflicts could undo: no
  `GlobalApp.freeSession(` in `SessionActivity`'s code, the session activity's `configChanges` with the
  fork's values and without `locale`, the image clip's authority (source lines, not comments);
- before the build, the step "Check the translations" (package 8.2,
  `.github/captantan/check_translations.py`): every shipped language complete, format arguments
  equal, no name twice, the locale config exactly the shipped languages; in the release APK the
  locale config in the merged manifest, Italian resources and the Italian About page;
- test build: package `dev.captantan.freerdp.debug`, label `RDP debug`, the same version, signed with the
  committed public key, and byte-identical native libraries to the release APK.

It takes about 5 minutes. A green check means the Java compiles, the native code compiles and links, and the
APK has the expected identity. It does not run the app: anything that needs a device is checked by hand.

**The test build.** The `preview` build type has the same optimised native code and the same Java as
`release`, `applicationIdSuffix ".debug"`, the label "RDP debug", and is signed with a public throwaway key
(`aFreeRDP/preview-key/`, which protects nothing). It installs beside the real app and beside upstream's
aFreeRDP, and a newer test build installs over an older one and keeps its bookmarks. The workflow keeps it as
the artifact `rdp-preview-apk` for 7 days.

Find the latest green run for a branch:

```bash
RUN=$(gh run list -R captantan/FreeRDP -w captantan-android -b <branch> -s success -L 1 --json databaseId --jq '.[0].databaseId')
```

Download it:

```bash
gh run download "$RUN" -R captantan/FreeRDP -n rdp-preview-apk -D /tmp/rdp-preview
```

Install it on a device with wireless debugging or USB debugging on:

```bash
adb install -r /tmp/rdp-preview/aFreeRDP-preview.apk
```

A test build made before the identity package (package `com.freerdp.afreerdp.debug`) is a different app:
uninstall it once.

## Licences

The repository's `LICENSE` is Apache-2.0. Most of the Android client's own files (69 under `client/Android`
at 3.35.0, including `SessionActivity`, `LibFreeRDP`, `GlobalApp` and `KeyboardMapper`) are MPL-2.0, the
JNI glue's CMake files and `android_disp.*` are Apache-2.0. Keep each file's header. The About page names the
source repository; the third-party notices page lists what else is in the APK (OpenSSL, OpenH264, Opus,
libwebp, libpng, libjpeg-turbo, uriparser, cJSON, SQLCipher, Material Components, AndroidX, Kotlin).
FFmpeg is not packaged, which removes the only LGPL component; if it is turned back on (`-DWITH_FFMPEG=ON`
in `release.properties`), its notice and LGPL obligations come back with it.
