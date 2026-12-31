# RescueLink V3.1 — Android upgrade

Upgrade for the working RescueLink V2 or V3 Kotlin/Jetpack Compose project (package
`com.rescuelink.app`). This is source code plus an installer, not a standalone
APK. No Firebase account or login is required. Keep your existing Android
Studio project, Gradle wrapper and settings.

## Install on Windows

Extract this entire ZIP into Downloads. If V3 has not been installed, this cumulative installer can upgrade V2 directly. Open Android Studio's PowerShell terminal
in your RescueLink project. Run:

```powershell
& "$env:USERPROFILE\Downloads\RescueLink-V31\Install-RescueLink-V31.ps1" -EnableHealthConnect
```

If PowerShell blocks the installer, use a new PowerShell process with an execution
policy scoped to that process:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File "$env:USERPROFILE\Downloads\RescueLink-V31\Install-RescueLink-V31.ps1" -EnableHealthConnect
```

Health Connect requires compileSdk 36 or newer. If the optional dependency does
not resolve, install without that flag on a clean V2 backup. The standard BLE
screen works without Health Connect. You may use `-NoBuild` or `-NoInstall`.
The script backs up replaced source files and manifests, keeps app preferences,
assembles a debug APK, and installs when exactly one device is connected.
The backup directory is ignored by Git. If a Kotlin build fails, paste the exact
first error rather than the Gradle summary. Do not delete your original project.

## Included features

- Original monochrome Compose interface, red SOS, animated card, cross logo
  adapted from your reference, profile avatar shortcut, and theme in settings.
- Contacts, explicit opt-in for automatic SMS to all trusted contacts after SOS
  confirmation, manual retries and call shortcuts. SMS submission is not delivery
  confirmation. It needs a real compatible phone, SIM/carrier, permissions and
  cellular service; the emulator cannot demonstrate real delivery.
- Profile photo, name, DOB, calculated age, address, email, phone and notes.
  Medical ID front/back animation, blood group, allergy information and optional
  import of your own existing ABHA or health-card photographs. The in-app card is
  personal information, not an official or verified identity document.
- Private local GPS trail via an opt-in foreground service and visible
  notification. Stop it when no longer wanted. No remote live family tracking.
- Offline Natural Earth world overview and offline search of 7,342 populated
  places. Save detailed local 500–1500 m regions with streets and points of
  interest (OpenStreetMap/Overpass) while online. Browse downloaded places later
  without internet. No complete offline world road, address, or routing database.
  Full worldwide detailed OSM data needs many tens of GB before map processing;
  the small packaged overview/index is approximately 0.56 MB.
- Activity now contains the Bluetooth device scan and live heart rate/SpO₂ panel, optional Health Connect steps and synced health metrics, emergency history and safety status.
- Profile disability categories, disability notes and accessibility assistance needs. Medical ID has known medical conditions, e.g. hypertension, type 1/2 diabetes, asthma, epilepsy, heart/kidney/thyroid conditions, current medicines, allergies and care preferences.
- In-app health summary preview and private A4 PDF export (English, Urdu, Hindi, Telugu). Standard field labels and selected condition/disability categories are translated; user-entered names and other free text stay as entered. Export does not include ABHA images, address, email, sensor data or location. Emergency contacts are optional. This is a user-entered health summary, never a certificate.
- RescueAI: offline first-aid guides, symptom keyword matching and a red-flag
  emergency checklist. General adult medicine education (not individualized
  medication selection or dosing). The optional image models suggest a guide
  category only; they cannot diagnose, prescribe, or judge injury severity.
- Wearables: scan nearby BLE devices, connect, subscribe to standard GATT heart
  rate and pulse oximeter readings. Compatible devices only. Readings are
  informational, never trigger an automatic SOS. Connection closes on leaving
  the screen. Old measurements are marked stale.
- Optional Health Connect: read synced steps, latest heart rate and oxygen
  saturation from a compatible companion app after permission. Values are not
  guaranteed live; device support varies. Proprietary watches may require their
  manufacturer's app. No developer credentials or health data are bundled.

## Demonstrate on a physical Android phone

Enable Developer options (tap Build number seven times) and USB debugging on
your phone, then connect it with a data cable. Accept the debugging prompt on
the phone. Close the emulator, and run from the Android Studio terminal:

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb devices
.\gradlew.bat :app:installDebug
& $adb shell am start -n com.rescuelink.app/.MainActivity
```

If multiple devices appear, select your phone in Android Studio and click Run.
Test with fictional health records and keep automatic SMS disabled during demos.

## Demonstrate the web version on your phone

### Option A: offline USB demonstration (works without public website hosting)

Keep the phone connected to your laptop and open a second terminal:

```powershell
py -3 dashboard\dashboard.py
```

In another terminal run:

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb -d reverse tcp:8765 tcp:8765
```

Open Chrome on the phone at **http://127.0.0.1:8765/showcase** for the
responsive visual demo. It uses clearly labeled sample readings, simulated SOS,
and editable fictitious health details; it does not send messages or synchronize
medical data. Print / Save as PDF works through the browser print dialog if
the browser supports it.

For an actual locally synchronized incident demo, open
http://127.0.0.1:8765/ and enter the terminal's temporary dashboard token.
In RescueLink > Profile > App settings, check "Physical phone via USB", enter
the same token, and connect. With automatic SMS OFF, activate a demo SOS from
the Android app, leave it open for the update, and then check the dashboard.
The server runs on your own laptop loopback interface, retains incidents only
in memory, and requires the token. No health or wearable data is synchronized.
Stop the server and disable the toggle afterward.

### Option B: public web showcase through GitHub Pages

Repository: https://github.com/syedaarishmehdii-ui/RescueLink
Once the showcase is committed to docs/index.html, open Settings > Pages,
choose Deploy from a branch, select main and /docs, and Save. Once GitHub
publishes the site, use the address displayed there on your phone. Do not
upload any personal data, credentials, health documents or real medical records
to the public repository. The public site is a standalone browser demo, not a
health dashboard receiving real data.

## Optional offline vision model

The built-in text guides work offline immediately. For real on-device image
classification, use `-EnableLocalAi` in addition to the Health Connect flag:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File "$env:USERPROFILE\Downloads\RescueLink-V31\Install-RescueLink-V31.ps1" -EnableHealthConnect -EnableLocalAi
```

The optional engine uses Google LiteRT-LM (0.21.0) and expects a compatible
Gemma 3n E2B multimodal .litertlm model, roughly 3.66 GB. Get the model from the
official Google AI Edge model distribution, accept its license if required, and
copy it onto your phone. Open RescueAI > Offline AI > Import model. A physical
device with adequate RAM, storage and GPU/CPU support is required. Model weights
are not included. AI only suggests cut/burn/bite/unknown first-aid topics.

Documentation: https://ai.google.dev/edge/litert/lm
Model listing: https://huggingface.co/collections/litert-community/gemma-3n

## Optional online vision demo

From the Android Studio terminal:

```powershell
py -3 dashboard\ai_server.py
```

Enter your Google Gemini API key at the hidden prompt. Copy the generated
temporary server token into RescueAI > Online AI. The service listens locally.
For an Android emulator, the default host is 10.0.2.2; on a USB-connected device,
run adb reverse and select the USB option in the app:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" reverse tcp:8766 tcp:8766
```

This is a development-only service. It sends the explicitly selected photo to
Google after consent and returns a category only; never share sensitive photos,
API keys or the generated token. For production, use a verified HTTPS backend
with authentication, privacy/legal review and appropriate safeguards.

## Verification and limitations

Kotlin source parsed for syntax, XML and JSON assets validated, Python services syntax checked. The browser source JavaScript syntax is checked. Browser UI not run in this environment because the browser binary is unavailable. The actual Android SDK/Gradle build,
physical GPS, BLE/watch compatibility, SMS delivery, and AI inference could not
be tested in the authoring workspace. Test on your phone before relying on it.
Never rely on RescueLink as a substitute for emergency services or a clinician.
The logo resembles the supplied custom logo; it does not imply affiliation.

Data and guidance:
- Natural Earth public domain: https://www.naturalearthdata.com/
- OpenStreetMap contributors (ODbL): https://www.openstreetmap.org/copyright
- NHS: https://www.nhs.uk/conditions/dizziness/
- NHS: https://www.nhs.uk/conditions/headaches/
- NHS: https://www.nhs.uk/conditions/fever-in-adults/
- NHS: https://www.nhs.uk/conditions/feeling-sick-nausea/
- NHS: https://www.nhs.uk/medicines/paracetamol-for-adults/
- NHS: https://www.nhs.uk/conditions/cuts-and-grazes/
- NHS: https://www.nhs.uk/conditions/burns-and-scalds/
- NHS: https://www.nhs.uk/conditions/animal-and-human-bites/
- NHS: https://www.nhs.uk/conditions/poisoning/
- India emergency number: https://112.gov.in/
- Health Connect: https://developer.android.com/health-and-fitness/guides/health-connect
- BLE: https://developer.android.com/develop/connectivity/bluetooth/ble/overview
