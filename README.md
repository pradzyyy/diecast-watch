# Garage

Android app that watches quick-delivery stores in India for Hot Wheels, Majorette and Matchbox, and sends an alert with a photo when something new is in stock. It has a home screen widget and runs entirely on the phone, only reads pages, and never buys anything.

- `src/`, `assets/`, `res/`: the app. `build.sh` builds it with Ubuntu's `aapt`, `dalvik-exchange`, `zipalign`, `apksigner` and `libandroid-23-java`.
- `release/`: what phones download. `update.json` is signed with the app's own key, and the app ignores anything that isn't.
- `release.sh`: signs a release.

Not affiliated with any store or toy brand.

Text is set in Archivo, licensed under the SIL Open Font License 1.1.
