# TV Launcher

A clean, minimal home screen for Android TV and Google TV. No ads, no "recommended for you" rows, no sponsored apps, no tracking.

- **Big clock, date and weather.** Weather comes from [Open-Meteo](https://open-meteo.com), which is free and needs no account or tracking.
- **Favorites row** that shows each app's real logo, loaded straight from the TV.
- **All apps** grid. Hold **OK** or press **Menu** on any app to add it to Favorites, move it, hide it, or open its app info.
- **Inputs row** for HDMI ports, which you can turn off in settings.
- **Settings** (the pencil button): weather city, °F/°C, show/hide inputs, unhide apps.

The only permission it uses is internet, for the weather.

---

## 1. Get the app

Open the [latest release](../../releases/latest) and download **tv-launcher.apk** to your PC.

Each time the code changes, GitHub builds a new version automatically and tests it on a virtual Android TV.

## 2. Turn on developer mode on the TV (one time)

1. On the TV, go to **Settings → System → About**.
2. Scroll to **Android TV OS build** and press **OK** on it **7 times**. You'll see "You are now a developer."
3. Go back to **Settings → System → Developer options** and turn on **USB debugging**.
4. Find the TV's IP address under **Settings → Network & Internet →** (your Wi-Fi) **→ Status**, e.g. `192.168.1.141`.

## 3. Set up ADB on your Windows PC (one time)

1. Download **SDK Platform-Tools for Windows** from Google: <https://developer.android.com/tools/releases/platform-tools>
2. Unzip it, for example to `C:\platform-tools`.
3. Open that folder, click the address bar, type `cmd`, and press Enter. A Command Prompt opens in that folder.

## 4. Install and switch the home screen

In the Command Prompt (use your TV's IP address and your download location):

```
adb connect 192.168.1.141:5555
```

A box pops up on the TV. Choose **Always allow from this computer** and press **OK**. Then:

```
adb install -r "%USERPROFILE%\Downloads\tv-launcher.apk"
```

**Test it first:** on the TV, open the app called **Home** from your apps list and make sure it works.

Then turn off the Google TV home screen so the Home button opens yours:

```
adb shell pm disable-user --user 0 com.google.android.apps.tv.launcherx
adb shell pm disable-user --user 0 com.google.android.tungsten.setupwraith
```

Press **Home** on the remote. If the TV asks which app to use, pick **Home** and choose **Always**.

## Undo (get the Google TV home screen back)

```
adb connect 192.168.1.141:5555
adb shell pm enable com.google.android.apps.tv.launcherx
adb shell pm enable com.google.android.tungsten.setupwraith
```

Then restart the TV. Nothing is deleted, so it comes back exactly as before.

## Updating

Download the newest **tv-launcher.apk** from Releases and run the `adb install -r ...` command again. Your favorites and settings are kept.

---

### Notes

- Some system updates from Google can turn the stock home screen back on. If the old home screen comes back after an update, run the two `disable-user` commands again.
- Built with Kotlin, Jetpack Compose and Compose for TV. All libraries come from Google (AndroidX) and JetBrains; there are no third-party SDKs, analytics or ad libraries.
- The test signing key in `app/signing.keystore` is only for this personal app, so new builds install over old ones.
