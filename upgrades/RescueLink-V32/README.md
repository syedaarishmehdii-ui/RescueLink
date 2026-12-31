# RescueLink V3.2 — Android upgrade

Upgrade for the working RescueLink V2, V3 or V3.1 Kotlin/Jetpack Compose project (package
`com.rescuelink.app`). This is source code plus an installer, not a standalone
APK. No Firebase account or login is required. Keep your existing Android
Studio project, Gradle wrapper and settings.

## Install on Windows

Extract this entire ZIP into Downloads. If V3 has not been installed, this cumulative installer can upgrade V2 directly. Open Android Studio's PowerShell terminal
in your RescueLink project. Run:

```powershell
& "$env:USERPROFILE\Downloads\RescueLink-V32\Install-RescueLink-V32.ps1" -EnableHealthConnect
```

If PowerShell blocks the installer, use a new PowerShell process with an execution
policy scoped to that process:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File "$env:USERPROFILE\Downloads\RescueLink-V32\Install-RescueLink-V32.ps1" -EnableHealthConnect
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
  adapted from your reference, profile avatar shortcut, and a compact theme toggle in the top bar.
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
- Activity shows emergency history and safety status; a dedicated Wearables tab contains the Bluetooth live heart rate/SpO₂ panel and optional Health Connect data.
- Profile disability categories, disability notes and accessibility assistance needs. Medical ID has known medical conditions, e.g. hypertension, type 1/2 diabetes, asthma, epilepsy, heart/kidney/thyroid conditions, current medicines, allergies and care preferences.
- In-app health summary preview and private A4 PDF export (English, Urdu, Hindi, Telugu). Standard field labels and selected condition/disability categories are translated; user-entered names and other free text stay as entered. Export does not include ABHA images, address, email, sensor data or location. Emergency contacts are optional. This is a user-entered health summary, never a certificate.
- Help AI: offline first-aid guides, symptom keyword matching and a red-flag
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

## Explore: full map interface

Explore opens directly to the interactive map, not the download form. Drag,
pinch, search and tap to drop a pin. When online, the worldwide detailed
OpenStreetMap map loads inside the native Android screen. For a worldwide place
search, type a query and tap Search worldwide online, then confirm. Walking
directions try a route from downloaded OSM road nodes first; if none is found,
the optional online FOSSGIS service can return a route after consent. It is a
small college demonstration, not a guaranteed emergency-navigation service.

- The entire Earth overview and 7,342 populated places are preloaded (~0.56 MB).
- Download streets/places for local 500–1500 m areas; nearby search and approximate
  routes work offline within connected downloaded road nodes.
- Import a licensed raster .mbtiles map through Downloads for detailed offline
  viewing (PNG/JPEG/WebP tile databases only). This does not add road routing or
  addresses. Full worldwide street-level data is not bundled; the raw compressed
  OSM planet dataset alone is around 89 GB in late 2026, before navigation indexes.
- Online street tiles are requested only for the visible viewport, respecting
  HTTP caching; downloading those public tiles in bulk is not supported.
  Online mode shares viewed areas with the map provider. Search and route
  requests require explicit confirmation.
- Map data: Natural Earth (public domain); OpenStreetMap contributors (ODbL).
  See https://operations.osmfoundation.org/policies/tiles/ and
  https://operations.osmfoundation.org/policies/nominatim/ .
  Online pedestrian routing: https://routing.openstreetmap.de/about.html .
  Map issues: https://www.openstreetmap.org/fixthemap .

## Updated interface and privacy

The navigation is Home, Explore, Safety, Activity, Wearables, Help AI.
The profile is opened by the upper-right avatar; a small sun/moon control
switches the theme there. Home shows online status first, GPS second, battery,
SOS, live GPS, then the premium personal health card. Nearby facilities are
in Explore only. The old journey guardian and visible app dashboard/settings
have been removed. First-launch setup requests location access and offers
selected contacts, shake SOS and opt-in real SMS. Never enable real SMS during
a simulated demonstration.

The personal card contains optional Aadhaar (12 digits) and ABHA (14 digits)
numbers, displayed masked by default, and private original front/back photo
imports for both documents. New numbers/images are encrypted using Android
Keystore AES-GCM. Old ABHA images migrate after successful encryption.
The private Medical ID screen blocks normal screenshots; IDs are never included
in the PDF, SOS, AI or public browser demo. No government document is issued,
generated or verified. Only import your own existing documents.

## Demonstrate the web version on your phone

Open the hosted showcase via GitHub Pages once enabled (main /docs).
To demonstrate without public hosting, keep the phone USB-connected and run:

```powershell
py -3 -m http.server 8765 --bind 127.0.0.1 --directory dashboard
```

Prefer serving the extracted web showcase directory if you do not want to
serve other files: `py -3 -m http.server 8765 --bind 127.0.0.1 --directory "$env:USERPROFILE\Downloads\RescueLink-V32\web"`.
In another terminal run:

```powershell
$adb="$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb -d reverse tcp:8765 tcp:8765
```

Open http://127.0.0.1:8765/showcase.html (or / if serving the extracted web
directory). The browser version is a showcase with sample health readings,
local city search and a map preview. The app no longer exposes laptop-dashboard
sync settings. Actual identifying and medical data stay on the Android device.

## Optional offline vision model

The built-in text guides work offline immediately. For real on-device image
classification, use `-EnableLocalAi` in addition to the Health Connect flag:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File "$env:USERPROFILE\Downloads\RescueLink-V32\Install-RescueLink-V32.ps1" -EnableHealthConnect -EnableLocalAi
```

The optional engine uses Google LiteRT-LM (0.21.0) and expects a compatible
Gemma 3n E2B multimodal .litertlm model, roughly 3.66 GB. Get the model from the
official Google AI Edge model distribution, accept its license if required, and
copy it onto your phone. Open Help AI > Offline AI > Import model. A physical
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
temporary server token into Help AI > Online AI. The service listens locally.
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

Kotlin source parsed for syntax, XML and JSON assets validated, Python services syntax checked. The browser source JavaScript syntax is checked. Browser UI and Android compilation have not been run in this environment. The actual Android SDK/Gradle build,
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
