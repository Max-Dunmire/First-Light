# First Light

An independent Android app for the [Tsrarey Sunset Lamp Projection](https://www.amazon.com/dp/B0BDRSG2BT) (ASIN B0BDRSG2BT). Replace the MeRGBW routine with a gradual morning sunrise, or control power, brightness and color directly over Bluetooth Low Energy.

## Compatibility

Android 8 or newer with Bluetooth LE. First Light targets the lamp sold under the ASIN above. Hardware revisions may differ. The brightness sequence was tested on one physical lamp using a desktop prototype. Android scheduling and the RGB presets still need on-device validation. This project is unaffiliated with Tsrarey or MeRGBW.

## Getting started

1. Install a signed APK built from this repository. Turn on Bluetooth, power the lamp and close other lamp apps.
2. Tap **Find lamp**, grant Nearby devices access and choose **Scan**. Android 8–11 requires location permission and may require Location to be on for discovery. Alternatively enter a known Bluetooth address.
3. Pick your lamp from the list. The scanner matches names containing “Sunset” or “MeRGBW”. If multiple lamps appear, unplug the others. The app checks for a writable FFF3 characteristic under FFF0 before saving a selection. This check sends no lamp commands and cannot guarantee protocol compatibility.
4. Choose **Sunrise** or **Sunset**. Tap the start and end times and set the brightness under each. Times can cross midnight. Zero means off. Each routine has its own color, or can leave the lamp color unchanged.
5. **Preview 1 min** runs the actual selected brightness range in one minute. Check the end level first. **Stop** holds the current level. In **Lamp**, use On or Off directly. Moving the brightness slider sends live adjustments and can turn the lamp on.
6. Enable each daily routine separately. Allow exact alarms when prompted. Times are local and independent of Clock alarms. The two routines cannot overlap. Editing a routine affects future runs. The next run begins at the next start time.
7. Test a short routine with the phone locked before relying on it. Keep the phone nearby with Bluetooth on, unlock after restarting, and keep a regular alarm. Battery restrictions or another Bluetooth connection may interrupt fades.

## Color

Tap or drag on the wheel, or enter a six-digit RGB hex code. Save color adds a reusable swatch. Tap a swatch to select it and long-press to remove it. Use color assigns it to the selected routine. Apply to lamp sends a manual color. Brightness is separate.

## Lamp timer (experimental)

The optional hardware timer is separate from both phone routines. Sync clock and upload sends the phone's local time and one daily on/off pair, replacing existing lamp timers. Sync clock only updates time after drift, time-zone changes or daylight saving. Clear lamp timer sends both enable flags off. Displayed times are local drafts. Bluetooth writes do not verify that the lamp stored the settings.

Test on and off a few minutes apart with phone Bluetooth disabled after sending. Avoid overlapping phone schedules. Hardware support varies. The [MeRGBW protocol notes](https://github.com/launxy/MeRGBW-Linux/blob/main/mergbw-linux/PROTOCOL.md) describe clock and switch commands, with no custom fade duration in the timer. This implementation uses the checksum from the sunset lamp brightness frames. Confirm both timer behavior and clearing on your device.

The app retains a manual connection for 45 seconds after the last adjustment. It sends only the most recent queued adjustment. Fades are linear in commanded percentage and use integer brightness steps. Status reports writes, without physical readback.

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
