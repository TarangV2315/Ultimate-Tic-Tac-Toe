# Privacy Policy for Ultimate Tic-Tac-Toe

**Effective Date:** December 3, 2026  
**App Package:** `com.aistudio.ultimatettt.kxmpzq`  
**Developer Contact:** `tarang.vadalikar@tigeranalytics.com`

---

## 1. Overview
**Ultimate Tic-Tac-Toe** ("the App") is designed as an offline-first strategy board game. Your privacy is respected by design: the App **does not collect, store on external servers, sell, or share any personal information**.

## 2. Information We Do Not Collect
Ultimate Tic-Tac-Toe operates without user accounts, sign-in walls, or telemetry. We do **not** collect:
- Personal identifiers (name, email address, phone number, or user IDs)
- Advertising IDs, device fingerprints, or cross-app tracking identifiers
- Gameplay analytics, session logs, or behavioral tracking
- Location, camera, microphone, contacts, photos, or broad device storage data

## 3. Local On-Device Storage
To provide game persistence and customization, the App stores the following data **strictly locally on your device** using Android Jetpack DataStore (`ultimate_tic_tac_toe_prefs.preferences_pb`):
- **In-Progress Auto-Save:** The current board state so you can resume your match if you close the App.
- **Manual Local Save Slots:** Named or timestamped match snapshots you choose to save locally.
- **Match Statistics:** Win, loss, draw, and streak counters for CPU difficulties and local 2-player matches.
- **User Preferences:** Theme selection, Material You dynamic color preference, background music choice (Soft Piano / Slow Jazz), sound effects toggle, haptic feedback toggle, and preferred symbol/mode/difficulty.

All AI calculations, OpenGL ES 2.0 board graphics, and background music / chalk sound effects are generated locally on your device with no network calls.

## 4. Android System Backups
The App supports standard Android Auto Backup (`android:allowBackup="true"`). If you have device backup enabled in your Android system settings, Android may encrypt and back up your local DataStore preferences file to your personal Google account backup or transfer it directly during a device-to-device upgrade. You can disable Android backups at any time in your device's system settings.

## 5. Device Permissions
Ultimate Tic-Tac-Toe requests **zero dangerous runtime permissions** (no access to Camera, Microphone, Location, Contacts, Storage, or Notifications).

## 6. Third-Party Services & Google Play In-App Updates
- **No Ads or Trackers:** The App contains no third-party advertising networks, analytics SDKs, or social tracking plugins.
- **Google Play In-App Updates:** If you install the App through Google Play, the App uses the official Google Play In-App Updates library to check with the Google Play Store app on your device whether a newer version is available. That check is handled directly by Google Play under [Google's Privacy Policy](https://policies.google.com/privacy). The App itself receives only update availability status and never receives personal or Google account information.

## 7. Children's Privacy
Because Ultimate Tic-Tac-Toe does not collect any personal information from any user, the App is safe for players of all ages and complies with children's privacy standards, including COPPA and GDPR-K.

## 8. Managing & Deleting Your Data
You remain in complete control of all locally saved data:
- **Delete Individual Saves:** Remove individual saved game slots or tap **Clear All** in the Local Saved Games card on the Home screen.
- **Delete All Local Data:** Open **Settings & Stats → Delete All Local Data** and confirm to permanently erase all active matches, saved game slots, match statistics, and preferences, resetting the App to its initial state.
- **Uninstall:** Uninstalling the App removes its private local storage directory from your device.

## 9. Changes to This Privacy Policy
If future versions introduce any new features that affect data handling, this Privacy Policy will be updated with a revised effective date prior to release.

## 10. Contact Us
If you have questions about this Privacy Policy or the App's privacy practices, please contact:  
**Email:** `tarang.vadalikar@tigeranalytics.com`
