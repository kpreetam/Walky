# Walkie Talkie (WiFi, 2-phone)

A minimal push-to-talk app. No server, no internet — just raw audio over UDP
between two phones on the same WiFi network.

## How to build the APK (GitHub Actions, no local Android SDK needed)

1. Unzip this project and push it to a new GitHub repo (same way you did for
   Cuckoo), including the `.github/workflows/build.yml` file.
2. Go to the repo's **Actions** tab. The "Build APK" workflow runs
   automatically on push to `main` (or trigger it manually with
   "Run workflow").
3. When it finishes (green check), open the workflow run → scroll to
   **Artifacts** → download `walkie-talkie-debug-apk` (a zip containing
   `app-debug.apk`).
4. Unzip that, transfer `app-debug.apk` to both phones (email to yourself,
   Google Drive, USB — whatever's easiest), and install it (allow "install
   from unknown sources" if prompted).

## How to use it

1. Connect both phones to the **same WiFi network** (same router — a home
   router, a phone hotspot, whatever, as long as both are on it).
2. On each phone, find its WiFi IP address:
   Settings → About phone → Status → IP address (or Settings → WiFi → tap the
   connected network).
3. On Phone A, type Phone B's IP address into the box at the top.
   On Phone B, type Phone A's IP address.
4. Grant the microphone permission when prompted.
5. Hold the big green button to talk. Release to listen.
6. Both phones are always listening in the background (while the app is open),
   so whoever holds their button gets heard on the other phone.

## Known limitations (this is a basic MVP, not Zello)

- Works only while the app is open in the foreground (no background service yet).
- Only works between two phones on the same local network — no internet
  relay, no NAT traversal.
- Raw uncompressed PCM audio (~256 kbps) — fine on WiFi, would be wasteful on
  mobile data (which it can't use anyway, by design).
- No encryption — anyone on the same WiFi network with the right IP:port
  could technically listen in.
- One-to-one only, no group channels.
- If you want it to survive screen-lock/backgrounding, the next step is
  moving the audio threads into a Foreground Service — happy to add that if
  this MVP works for you.
