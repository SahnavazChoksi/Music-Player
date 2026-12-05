<p align="center">
  <img src="icons/icon-192.png" width="96" alt="JustJhoom logo">
</p>

<h1 align="center">JustJhoom</h1>

<p align="center">A free music player for Android and the web. All the music on your phone, with real covers, in a clean look you can change.</p>

<p align="center">
  <a href="https://github.com/SahnavazChoksi/Music-Player/releases/latest/download/JustJhoom.apk"><img src="https://img.shields.io/badge/Download%20for%20Android-APK-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Download for Android"></a>
  &nbsp;
  <a href="https://sahnavazchoksi.github.io/Music-Player/"><img src="https://img.shields.io/badge/Open%20in%20browser-Web%20app-ff4f8b?style=for-the-badge" alt="Open the web app"></a>
</p>

<p align="center">
  <img src="docs/home.png" width="230" alt="Home screen">
  &nbsp;
  <img src="docs/player.png" width="230" alt="Now playing">
  &nbsp;
  <img src="docs/share-card.png" width="230" alt="Share card for Instagram Stories">
</p>

## Install on Android

1. On your phone, tap **[Download for Android](https://github.com/SahnavazChoksi/Music-Player/releases/latest/download/JustJhoom.apk)** to get `JustJhoom.apk`.
2. Open the downloaded file. If Android asks, tap **Settings**, turn on **Allow from this source**, go back, and tap **Install**.
3. Open JustJhoom and tap **Allow** when it asks for music and notifications.

New versions use the same link. Install them over the old one and your playlists, likes and edits stay. Every version is listed on the [Releases page](https://github.com/SahnavazChoksi/Music-Player/releases).

## What it does

- **All your music, by itself**: every song and audio file on the phone shows up in Your music, no adding needed
- **Real covers**: uses the picture inside the file, or finds the right one online by song name and singer
- **Edit info**: fix a song's name, singer or cover; the change is saved into the file too, and Undo puts it back
- **Share cards**: a tall card with the cover and song name for Instagram Stories, WhatsApp and more
- **Plays with the screen off**, with controls in the notification and on the lock screen
- **Looks**: Simple, Light, Ocean, Sunset and Neon, plus a visualizer you can switch off
- Playlists, liked songs, search, queue, shuffle, repeat, sleep timer, daily mix, mood mixes, streaks and badges
- 24 free public-domain songs built in

## Web app

The same player runs in any browser at **[sahnavazchoksi.github.io/Music-Player](https://sahnavazchoksi.github.io/Music-Player/)** and can be installed to the home screen. It works offline. In the browser you add songs by picking files or linking a music folder.

## For developers

- Web app: one static site (`index.html`, `sw.js`, `manifest.webmanifest`, `icons/`, `audio/`). Run it with any static server, for example `python3 -m http.server 8000`.
- Android app: a Capacitor wrapper in `android-app/` with a small native plugin for the music library, covers, file edits and the playback notification. GitHub Actions (`.github/workflows/android.yml`) builds the APK and publishes a release on every push to `main`.

## Music credits

Every bundled song is dedicated to the public domain under [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/). Gathered from the [SoundSafari CC0-1.0-Music](https://github.com/SoundSafari/CC0-1.0-Music) dataset and re-encoded to 96 kbps MP3 with loudness normalization.

| Song | Artist | Source | Licence |
|---|---|---|---|
| A Little Shade | HoliznaCC0 | Free Music Archive | CC0 1.0 |
| April Showers | HoliznaCC0 | Free Music Archive | CC0 1.0 |
| A Cloud Dog Named Sky | HoliznaCC0 | Free Music Archive | CC0 1.0 |
| Chillin' With a Drink at the Club | Loyalty Freak Music | Free Music Archive | CC0 1.0 |
| Ice Cream With You | Loyalty Freak Music | Free Music Archive | CC0 1.0 |
| Can't Stop My Feet! | Loyalty Freak Music | Free Music Archive | CC0 1.0 |
| Roller Fever | Loyalty Freak Music | Free Music Archive | CC0 1.0 |
| D D D Dancing | Soft and Furious | Free Music Archive | CC0 1.0 |
| Game On | Soft and Furious | Free Music Archive | CC0 1.0 |
| Beach | Komiku | Free Music Archive | CC0 1.0 |
| Midnight Cruiser | Zane Little | Free Music Archive | CC0 1.0 |
| Starlight City | Zane Little | Free Music Archive | CC0 1.0 |
| Euphoric Slideway | Patrick Davies | Free Music Archive | CC0 1.0 |
| Aria (Goldberg Variations) | Kimiko Ishizaka | Free Music Archive | CC0 1.0 |
| Above the Earth | TRG Banks | Free Music Archive | CC0 1.0 |
| Into Dreamland | TRG Banks | Free Music Archive | CC0 1.0 |
| Lovely Piano Song | FreePD Library | FreePD.com | CC0 1.0 |
| Study and Relax | FreePD Library | FreePD.com | CC0 1.0 |
| Funkeriffic | FreePD Library | FreePD.com | CC0 1.0 |
| Sunny Rasta | FreePD Library | FreePD.com | CC0 1.0 |
| Martini Sunset | FreePD Library | FreePD.com | CC0 1.0 |
| Happy Whistling Ukulele | FreePD Library | FreePD.com | CC0 1.0 |
| Bollywood Groove | FreePD Library | FreePD.com | CC0 1.0 |
| Shenzhen Nightlife | FreePD Library | FreePD.com | CC0 1.0 |
