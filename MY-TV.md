# My TV: Hisense SmartTV 4K (Google TV, Android 11)

This repository is a copy of [CleanYourTV](https://github.com/Gathin23/cleanyourtv) (MIT licence, by Gathin),
set up for one TV. This page is the short version for that TV; the full guide is [PROMPT.md](PROMPT.md).

## The TV

| | |
|---|---|
| Model string | SmartTV 4K |
| System | Google TV, Android TV OS 11 |
| Build | RTT2.220118.001 |
| Stock Home | `com.google.android.apps.tv.launcherx` |

This is the same firmware as the tested list in
[examples/hisense-smarttv-4k-ffm-android11](examples/hisense-smarttv-4k-ffm-android11/debloat.txt)
(Hisense 50A6H4, 65A6H, 65U6G, 43A7K and others): ten owners ran it on this build with normal boots.
Before applying anything, check that `ro.product.device` reads `songshan`, as on those units:

```
tools\venv\Scripts\python.exe -I tools\tv.py "getprop ro.product.device"
```

## Rules for this TV (from the tested list)

- **Never disable** `com.hisense.tv.smartsense`, `com.vt.tv.smartsense.ui` or `com.vt.tv.aiot`.
  On this Hisense family that sent a TV into Android Recovery. They are not in the list.
- **Keep** `com.mediatek.*` (Live TV and HDMI), `com.hisense.tv.hitvinput`, `com.vt.tv.input` (the input menu)
  and the firmware updaters.
- **Before setupwraith goes:** turn off Settings > Privacy > Usage & diagnostics, and check who owns the Wi-Fi
  with `dumpsys wifi | grep -o 'cname=[^ ]*'`. The scripts refuse if it is unsafe.
- **Remote buttons:** with the stock home off, Home, Back, Input and volume keep working. The gear and the
  YouTube / Prime Video / Disney+ buttons work on some units and not others; the list header explains
  how to map them if needed.

## Steps (Windows, about 20 minutes)

1. **On the TV:** Settings > System > About > press OK on *Android TV OS build* 7 times. Then
   Settings > System > Developer options > turn on **USB debugging**. Note the TV's IP address
   (Settings > Network & Internet > your Wi-Fi > Status).
2. **On the PC:** install [Python](https://www.python.org/downloads/) (tick "Add python.exe to PATH").
3. Download this repository: green **Code** button > **Download ZIP**, and unzip it.
4. Download `cleanyourtv-launcher.apk` from the [latest release](https://github.com/MELVINONYT/tv-launcher/releases/latest). It is built from this
   repository's `launcher/` folder by GitHub and tested on a virtual Android TV 11 before it is published.
   Save it as `launcher\app\build\outputs\apk\release\app-release.apk` inside the unzipped folder
   (create the folders).
5. Open PowerShell in the unzipped folder and run (use your TV's IP):

   ```
   python -m venv tools\venv
   tools\venv\Scripts\pip install -r tools\requirements.txt
   $env:TV_HOST = "<tv ip>"
   tools\venv\Scripts\python.exe -I tools\tv.py --probe
   ```

   Accept the "Allow USB debugging?" box on the TV (tick *Always allow*).
6. **Debloat** (only disables, never uninstalls; read the list first and add `#` in front of anything you use):

   ```
   tools\disable.ps1 -TvHost $env:TV_HOST examples\hisense-smarttv-4k-ffm-android11\debloat.txt
   ```

7. **Install the new home screen** with the APK from step 4:

   ```
   cd launcher
   $env:SKIP_BUILD = "1"
   .\build-and-install.ps1
   ```

   It starts the new launcher, checks it really is Home, and only then turns off the Google TV home.
8. Reboot the TV twice and check Home and the inputs still work.
9. When done, turn **USB debugging off** in Developer options.

## Undo

```
tools\restore.ps1 -TvHost <tv ip> examples\hisense-smarttv-4k-ffm-android11\debloat.txt -Stock com.google.android.apps.tv.launcherx
```

That turns every disabled package and the Google TV home back on. See [docs/restore.md](docs/restore.md).

## Testing

`.github/workflows/tv-test.yml` builds the launcher, then on a virtual Android TV 11 runs the project's own
tools the way they run on the TV: `tools/tv.py`, a `tools/disable.sh` and `tools/restore.sh` round trip,
`launcher/build-and-install.sh` with `SKIP_BUILD=1`, Home from another app, a reboot, and a crash check.
`.github/workflows/ci.yml` is the project's own test suite. The previous home-screen app made for this TV
is kept on the `my-launcher` branch.
