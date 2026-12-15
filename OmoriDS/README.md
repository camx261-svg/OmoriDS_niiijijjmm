<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/art/banner-dark.png">
    <img src="docs/art/banner-light.png" alt="OmoriDS: OMORI, on two screens" width="100%">
  </picture>
</p>

<p align="center">
  <a href="../../releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/Plus-Cloud/OmoriDS?label=release&style=for-the-badge&color=3a3a3a&labelColor=000000"></a>
  <img alt="AYN Thor, dual screen" src="https://img.shields.io/badge/AYN_Thor-dual_screen-3a3a3a?style=for-the-badge&color=3a3a3a&labelColor=000000">
  <img alt="Android 10+" src="https://img.shields.io/badge/Android-10%2B-3a3a3a?style=for-the-badge&color=3a3a3a&labelColor=000000">
  <img alt="Requires OMORI on Steam" src="https://img.shields.io/badge/requires-OMORI_on_Steam-3a3a3a?style=for-the-badge&color=3a3a3a&labelColor=000000">
  <img alt="Steam sign-in optional" src="https://img.shields.io/badge/Steam_sign--in-optional-3a3a3a?style=for-the-badge&color=3a3a3a&labelColor=000000">
</p>

<p align="center"><i>Welcome to White Space. It has two screens now.</i></p>

**OMORI running natively on Android, made for the AYN Thor's two screens.**
The game plays on the top screen. The bottom screen is a live menu with your party's stats, the map, skills and bag, which you can use with touch while you play.

> Fan-made, not affiliated with OMOCAT. **Requires owning OMORI** on Steam. No game files are included in this app.

<p align="center">
  <img src="docs/screenshots/title.jpg" width="19%" alt="Title screen on top, OMORI logo on the bottom screen">
  <img src="docs/screenshots/overworld-map.jpg" width="19%" alt="Exploring, with the room map on the bottom screen">
  <img src="docs/screenshots/menu-map.jpg" width="19%" alt="Map tab and party stats on the bottom screen">
  <img src="docs/screenshots/menu-snacks.jpg" width="19%" alt="Snacks in the bottom-screen bag">
  <img src="docs/screenshots/battle.jpg" width="19%" alt="Battle commands on the bottom screen">
</p>

<p align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/art/divider-dark.png"><img src="docs/art/divider-light.png" width="60%" alt=""></picture></p>

## Features

**Native, not emulated.** OMORI runs directly on Android. There's no Windows layer or container, so it starts fast and runs smooth. It plays with the Thor's built-in controller, just like on PC.

### Top screen: the game
- **Pixel-perfect scaling.** At 1080p every game pixel is exactly 2×2 screen pixels, so the image is sharp with no blur or uneven pixels.
- **Camera zoom.** Press **R2** to zoom in closer while you explore, and **L2** to zoom back out (1×, 1.25× or 1.5×). It follows you, never shows past the edge of the map, and text boxes and menus stay normal size. Cutscenes take over the camera when they need to.
- **Touch controls.** The top screen is a touchscreen too:
  - Tap somewhere to walk there, and tap next to something to interact with it.
  - Tap to move text along and to pick things in menus.
  - In battle, tap an enemy to target it, then tap again to confirm.
- **Widescreen built in.** The whole game plays in 16:9 (960×540, exactly 2× on the Thor's screen), with menus, battles and cutscenes adjusted to fit. Switch back to the original 4:3 any time from the bottom-screen settings.

### Bottom screen: a live menu
- **Party.** Everyone's portrait, level, HEART and JUICE, updating as you play.
- **Map.** The room you're in, with you and your friends on it, live.
  - Pinch to zoom, drag to look around, and **LOCK ON** to snap back to you.
  - Tap it to make it full-screen.
- **Bag.** Snacks, toys and key items. Tap something to read about it, then tap a friend to use it on them.
- **Skills and equipment.** Swap skills and gear by touch, any time. Healing skills work outside of battle too.
- **Battles.** The battle menu moves to the bottom screen: ATTACK, SKILL, SNACK, TOY and targets.
  - Tap once to see what something does, tap again to use it.
  - The energy bar shows there too.
- **Settings** (hold the gear): sounds, bigger text, party at the top or bottom, battle menu on the top or bottom screen, widescreen/4:3, and **QUIT TO LAUNCHER**.

### The app
- **Bring your own game.** Copy in your OMORI folder from your PC, or download OMORI with Steam inside the app.
- **Steam achievements (optional).** Sign in to Steam and your achievements unlock on your Steam account, with a Steam-style pop-up when you get one. The ones you earned before signing in sync too. Browse all of them, with icons, in the launcher or on the bottom screen.
- **In-app updates.** The app tells you when a new version is out and installs it for you.
- **Mods.** Turn plugin-based OneLoader mods on or off from the launcher.

## What you need

- An **AYN Thor** (other Android 10+ dual-screen devices may work, but aren't tested)
- **OMORI on Steam** (the PC version)
- About **2.5 GB** of free space
- An **internet connection once**, the first time you set it up. After that you can play offline.

## Install

1. Download the latest `OmoriDS-x.y.z.apk` from **[Releases](../../releases/latest)**.
2. Open it on your Thor and allow installing from your browser or file manager if Android asks.
3. Open **OmoriDS**.

> The app updates itself: when a new version is out, it tells you on launch. If it ever can't update itself, just download the latest APK from [Releases](../../releases/latest) and install it over the old one. Your game files and saves stay.

<p align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/art/divider-dark.png"><img src="docs/art/divider-light.png" width="60%" alt=""></picture></p>

## First-time setup

When you first open the app, it asks where to get OMORI from:

### Option A: Use your OMORI folder
1. On your PC, find OMORI in Steam: **right-click OMORI → Manage → Browse local files**.
2. Copy that whole folder (the one with `OMORI.exe` and `www` in it) onto your Thor, for example into `Download`.
3. In the app, choose **USE MY OMORI FOLDER → CHOOSE FOLDER** and pick it.

### Option B: Download with Steam (inside the app)

You don't need a PC for this. You need **Wi-Fi**, the **Steam account that owns OMORI**, and about **2.5 GB of free space**. Plug your Thor in if the battery is low.

**1. Start the download**
- Open **OmoriDS**.
- On the **WELCOME** screen, pick **DOWNLOAD WITH STEAM**.

**2. Sign in to Steam.** Pick **one** of these:

- **SCAN QR CODE** (easiest if you have the Steam app on your phone)
  1. A QR code shows up on the Thor.
  2. On your phone, open the **Steam** app.
  3. Tap the **Steam Guard** shield at the bottom, then **Scan a QR code**.
  4. Point your phone at the Thor's screen, then tap **Approve** on your phone.
  - If the code expires, press **NEW CODE** and scan again.

- **USERNAME & PASSWORD**
  1. Type your Steam **account name** (the one you log in with, not your profile name) and your **password**.
  2. Press **SIGN IN**.
  3. If Steam asks for a **Steam Guard** code, type the code from your Steam app or your email and press **OK**. If it says to approve the sign-in, approve it in the Steam app on your phone.

**3. Download OMORI**
- The app checks that your account owns OMORI and that there's enough space, then shows the download size.
- Press **DOWNLOAD**. It's about **1.75 GB**, so it takes a few minutes on good Wi-Fi.
- You can leave the app or turn the screen off; it keeps going in the background.
- To stop for now, press **PAUSE**. Press **CONTINUE** later and it picks up where it left off.

**4. Wait for "Checking every file..."**
- When the download finishes, the app checks every file against Steam's file list. Any bad file gets downloaded again automatically.

**5. Play**
- You'll see **OMORI is downloaded!**, then **ALMOST READY** while it unlocks the game files.
- Back on the main menu, it says **Ready. Press PLAY!**

**If something goes wrong**

*Don't worry. Nothing is lost, and you can always try again.*

| You see | Do this |
| --- | --- |
| **"This Steam account doesn't own OMORI"** | Sign out (**STEAM → SIGN OUT**) and sign in with the account that bought it. |
| **"Not enough space"** | It tells you how much it needs and how much you have. Delete some stuff, then press **TRY AGAIN**. |
| **"No internet connection"** / **"Lost the internet connection"** | Get back on Wi-Fi, then press **DOWNLOAD** (or **TRY AGAIN**). Nothing is lost. |
| **"Wrong username or password"** | Use your Steam *account name*, not your profile name. Check caps lock. |
| **"Too many tries"** | Steam is cooling you down. Wait a few minutes, or use **SCAN QR CODE** instead. |
| **The download seems stuck** | Press **PAUSE**, then **CONTINUE**. |

Either way, the app finishes by connecting to Steam once to unlock the game files. You don't need a Steam account for that, just internet. Then press **PLAY**.

<p align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/art/divider-dark.png"><img src="docs/art/divider-light.png" width="60%" alt=""></picture></p>

## Steam sign-in and your privacy

Signing in to Steam is **completely optional**. You only need it to download the game or to get achievements on Steam.

- **Your password is never saved.** It goes straight to Steam.
- Only Steam's sign-in token is kept, **encrypted with a hardware-backed key** in the app's private storage.
- It **never leaves your device**. App data is excluded from cloud backups and phone-to-phone transfers.
- **Sign out** from the launcher's STEAM menu deletes the sign-in and its encryption key from your device. To also cut off access on Steam's side, remove the device under *Authorized devices* in your Steam account settings.
- There are no analytics, no tracking, and no servers of ours. The app only talks to Steam (for setup, sign-in, downloads and achievements) and GitHub (to check for updates).

While you play signed in, your Steam profile shows you as playing OMORI. Steam needs that to accept achievements. If OMORI is already running on another device, achievements wait and sync later.

## Troubleshooting

| Problem | What to do |
| --- | --- |
| **"No internet connection"** during setup | Setup needs internet once to unlock the game files. Connect to Wi-Fi and press **TRY AGAIN**. |
| **"These game files didn't open"** | Make sure it's the **Steam** version of OMORI and that the *whole* folder was copied, then copy it again. |
| **"Not enough space"** | The message says how much is needed and how much you have. Free some up and try again. |
| **QR code expired** | Press **NEW CODE** and scan again. |
| **Download stopped** | Press **DOWNLOAD** again. It continues where it left off and re-checks the files. |

## Building from source

Requirements: JDK 17 and the Android SDK.

```sh
cd android
./gradlew assembleDebug        # debug build
./gradlew assembleRelease      # release build (see below)
```

Release builds are signed with the key described in `android/keystore.properties` (not included):

```properties
storeFile=../keys/your-release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Without that file, the release build falls back to the debug key, which is fine for testing but not for publishing.

<p align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/art/divider-dark.png"><img src="docs/art/divider-light.png" width="60%" alt=""></picture></p>

## Credits

*Waiting for something to happen?* Go support the real thing.


- **OMORI** © OMOCAT, LLC. Please support the game: [OMORI on Steam](https://store.steampowered.com/app/1150690/OMORI/).
- [JavaSteam](https://github.com/Longi94/JavaSteam) handles Steam sign-in, downloads and achievements.
- [ZXing](https://github.com/zxing/zxing) generates the QR codes.

<p align="center">
  <img src="docs/art/bunny.png" width="120" alt="A little hand-drawn bunny, hopping">
</p>
