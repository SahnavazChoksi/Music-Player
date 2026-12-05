# JustJhoom

A free, installable music player for the web. Neon look, mood mixes, playlists, streaks and badges, a beat-reactive visualizer, and your own music from your device.

## Features

- 24 built-in public-domain (CC0) songs, volume-matched
- Library, liked songs, playlists, search, queue, shuffle and repeat, sleep timer
- Daily mix, five mood mixes, recently played, top songs
- Daily streak, 20-minute goal ring and 10 badges
- **Your music**: add songs from your device or link a music folder. Stored in the browser (IndexedDB), playable offline, usable in playlists
- Installable (PWA): home-screen icon, works offline, lock-screen controls and background playback
- Everything is one static site: `index.html`, `sw.js`, `manifest.webmanifest`, `icons/`, `audio/`

## Run locally

Any static server works, for example:

```
python3 -m http.server 8000
```

Then open http://localhost:8000. The service worker needs `localhost` or HTTPS.

## Host it

GitHub Pages: Settings, Pages, deploy from the `main` branch, root folder. Netlify, Vercel or Cloudflare Pages also work with no build step.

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
