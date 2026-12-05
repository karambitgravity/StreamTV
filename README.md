# StreamTV: one-tap live stream app for Android TV

Open the app and the YouTube live stream plays full screen. No menus, no search, no chat.

## 1. Add your stream link (one line)

Open `app/src/main/java/com/family/streamtv/MainActivity.kt` and replace
`PASTE_YOUTUBE_LINK_HERE` with the stream link. Supported:

- `https://www.youtube.com/watch?v=XXXXXXXXXXX`
- `https://www.youtube.com/live/XXXXXXXXXXX`
- `https://youtu.be/XXXXXXXXXXX`
- `https://www.youtube.com/channel/UCxxxxxxxxxxxxxxxxxxxxxx`
  (follows whatever the channel is streaming live, so it survives stream restarts)

## 2. Build the app (on a laptop)

1. Install Android Studio (free): https://developer.android.com/studio
2. File > Open, choose this `StreamTV` folder, and let Gradle sync finish.
3. Build > Build Bundle(s) / APK(s) > Build APK(s).
4. Click "locate" in the popup. The file is `app-debug.apk`.

## 3. Install it on the TV

On the TV:
1. Settings > Device Preferences > About, tap "Build" 7 times to enable Developer options.
2. Settings > Device Preferences > Developer options > turn on USB debugging / Network debugging
   (note the IP address shown at Settings > Network).

From the laptop (same Wi-Fi), with Android Studio's platform-tools:

    adb connect TV_IP_ADDRESS
    adb install app-debug.apk

Accept the prompt on the TV. No laptop tools? Copy `app-debug.apk` to a USB drive, plug it into
the TV, and open it with a file manager app (allow "Install unknown apps" when asked).

## 4. Make it easy for your parents

The app shows up as "Live TV" with a red play icon. Move it to the first spot on the TV's home
screen so it is the first thing they see.

## Troubleshooting

- Black screen or "video unavailable": the channel may have disabled embedding. Tell me and I will
  switch the app to hand the stream to the YouTube app instead.
- Nothing plays after a Wi-Fi drop: the app retries every 10 seconds on its own.
