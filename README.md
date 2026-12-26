# First Light

An independent Android app for the [Tsrarey Sunset Lamp Projection](https://www.amazon.com/dp/B0BDRSG2BT) (ASIN B0BDRSG2BT). Replace the MeRGBW routine with a gradual morning sunrise, or control power, brightness and color directly over Bluetooth Low Energy.

## Compatibility

Android 8 or newer with Bluetooth LE. First Light targets the lamp sold under the ASIN above. Hardware revisions may differ. The brightness sequence was tested on one physical lamp using a desktop prototype. Android scheduling and the RGB presets still need on-device validation. This project is unaffiliated with Tsrarey or MeRGBW.

## Getting started

1. Install a signed APK built from this repository. Turn on Bluetooth, power the lamp and close other lamp apps.
2. Tap **Find lamp**, grant Nearby devices access and choose **Scan**. Android 8–11 requires location permission and may require Location to be on for discovery. Alternatively enter a known Bluetooth address.
3. Pick your lamp from the list. The scanner matches names containing “Sunset” or “MeRGBW”. If multiple lamps appear, unplug the others. The app checks for a writable FFF3 characteristic under FFF0 before saving a selection. This check sends no lamp commands and cannot guarantee protocol compatibility.
4. Tap **Preview 1 min**. Watch for a smooth ramp from 1% to 25%. **Stop** holds the current brightness. **Off** sends a power-off command. Status shows commands sent, not measured brightness.
5. Tap the wake time to set when the sunrise ends. Choose a duration of 5–60 minutes and a final brightness. Enable **Daily sunrise** and allow exact alarms if prompted. The app uses local time independently of Clock alarms.
6. For a quick scheduling test, choose five minutes and set the wake time seven minutes ahead. Switch the lamp off in the app and lock the phone. The ramp should start in about two minutes. Restore your preferred times afterward.

Keep Bluetooth on, the phone within range and the lamp powered. Unlock the phone after reboot. Force-stopping the app, battery restrictions or another Bluetooth connection can prevent a sunrise. Keep your normal alarm.

The header button lets you change or forget the lamp. A new selection disables scheduling. One lamp is saved at a time. The app stores its address and settings on the phone and requests no internet permission. When reporting issues, omit Bluetooth addresses and personal information.

## Build and test

Use Bash, JDK 21, OpenSSL, Android SDK platform 35 and build-tools 35.0.0. Set ANDROID_HOME to your SDK directory.

    ./build.sh
    javac -d out/tests src/Plan.java tests/Check.java
    java -ea -cp out/tests org.firstlight.sunrise.Check

The build produces FirstLight.apk and verifies its signature. The first run creates signing.p12 and signing.pass. Keep both private and back them up securely. Android updates must use the same signing key. Distribute only the signed APK in releases.

The [sunset lamp controller](https://github.com/King1704G/custom_components-sunset_light_cheapass_amazon_light/blob/main/custom_components/sunset_light/control.py) documents the BLE command format.

## License

MIT. See [LICENSE](LICENSE).
