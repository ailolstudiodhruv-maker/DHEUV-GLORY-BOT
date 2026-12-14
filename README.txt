DHRUV GLORY BOT - Android app project (Chaquopy + Python)

Build via GitHub Actions: push this folder to a PRIVATE repo, open the Actions tab,
run "Build APK", download the artifact "DhruvGloryBot-APK" (app-debug.apk) and install it.

Or build locally: open in Android Studio (Hedgehog or newer) and run assembleDebug.

In the app:
  IMPORT JSON  - copy your accounts.json / devices.json / token_cache.json etc. into the app
  START        - same menu as in Termux (type the choice, press SEND)
  AUTOLOAD     - starts straight from the imported accounts.json (python main.py --autoload)
  STOP         - stops the bot and closes the app
