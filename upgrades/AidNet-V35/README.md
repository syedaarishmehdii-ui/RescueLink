# AidNet V3.5 — Native Android upgrade

Upgrade for the working RescueLink V2, V3, V3.1, V3.2, V3.3 or AidNet V3.4 Kotlin/Jetpack Compose project (package
`com.rescuelink.app`). This is source code plus an installer, not a standalone
APK. No Firebase account or login is required. The new setup wizard is entirely local. Keep your existing Android
Studio project, Gradle wrapper and settings.

## Install on Windows

Extract this entire ZIP into Downloads. If V3 has not been installed, this cumulative installer can upgrade V2 directly. Open Android Studio's PowerShell terminal
in your RescueLink project. Run:

```powershell
& "$env:USERPROFILE\Downloads\AidNet-V35\Install-AidNet-V35.ps1" -EnableHealthConnect
```

If PowerShell blocks the installer, use a new PowerShell process with an execution
policy scoped to that process:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File "$env:USERPROFILE\Downloads\AidNet-V35\Install-AidNet-V35.ps1" -EnableHealthConnect
```

Health Connect requires compileSdk 36 or newer. If the optional dependency does
not resolve, install without that flag on a clean V2 backup. The standard BLE
screen works without Health Connect. You may use `-NoBuild` or `-NoInstall`.
The script backs up replaced source files and manifests, keeps app preferences,
assembles a debug APK, and installs when exactly one device is connected.
The backup directory is ignored by Git. If a Kotlin build fails, paste the exact
first error rather than the Gradle summary. Do not delete your original project.

## New in AidNet V3.5

- The app remains **account-free**. A one-time, six-step setup opens on the first V3.5 launch: profile, health details (including disability/accessibility), Aadhaar/ABHA, insurance, contacts, and optional permissions. Existing information is prefilled; all steps can be skipped and reopened in Profile → Setup guide. Save the individual forms to persist entries. Emergency dialing remains available throughout setup.
- The Safety tab is a compact overview, with one red emergency call button, three essential rows, and separate emergency options for shake/SMS. The Medical ID opens a white card with separate Health details, Identity documents and Health insurance pages. Profile editing is separate from the overview.
- Health insurance stores one optional policy (provider, policyholder, member/policy number, plan/scheme, expiry and helpline) and one genuine existing PDF or photo certificate (maximum 10 MB). The policy number is masked by default; the insurer can appear on the private reverse of the health card. Replace or remove the saved policy/certificate separately.
- Certificates are stored using Android Keystore AES-GCM with an authenticated per-record ID. PDF pages are rendered locally with Android PdfRenderer, never uploaded. A private temporary file is unlinked as soon as its seekable descriptor opens; image imports are re-encoded. Password-protected, corrupt or unsupported files may fail and are not saved as valid certificates. The app does not invent or verify insurance, official identity documents, or active coverage.
- Aadhaar/ABHA and insurance numbers/documents use encryption at rest; other profile and health values are in app-private storage. Backups are disabled. Private record screens block ordinary screenshots. No records are sent to SOS or the assistant, and no cloud account is required. Removing a record only removes the AidNet copy.
- Test the setup with fictional health data and non-sensitive example documents. Use a real phone to verify the permissions, GPS, maps, wearable and SMS features. The source package was not compiled on an Android SDK in this environment.

## Previous improvements in AidNet V3.4

- New AidNet name, red-outlined white cross with black launcher background. The package remains `com.rescuelink.app`, and the installer still targets your existing RescueLink project folder. Existing app data is retained when installing with the same signing key.
- The profile, medical card, and trusted contacts use the first initial when no portrait is saved. The profile photo is optional and is not required for the green completion ring.
- Help AI now opens a scrollable chat with a composer, basic offline first-aid answers, simple follow-ups, app help, and an always-accessible emergency dialer. Select Guides & photo for existing detailed guides and optional online/offline image categorization. Text chat is rule-based, not a generative medical AI; it does not diagnose or prescribe and can miss dangerous symptoms. Chat is not sent to any service and is cleared when leaving the chat screen.
- The Directions action prompts for current GPS or a manual starting pin, tries downloaded connected walking paths, then offers consent-based online walking routes. If a provider is unavailable or a fix can't be acquired, Google Maps can open the destination with an explicit confirmation. The fallback uses Google's documented Maps URLs, not a paid API.
- The Safety page has red 112 dialer, hospital and police search shortcuts. Active SOS shows per-contact call and SMS buttons. Duplicate contact numbers are prevented. Calling opens the native dialer; messaging opens the native SMS composer unless automatic SMS was explicitly enabled.
- Keep demo SMS disabled. Test all phone, location, route and wearable functions on a physical device before real use.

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
- Activity combines emergency history with Bluetooth device name, connected status, battery when supported, live heart rate/SpO₂ and optional Health Connect steps. Connection remains active while the app stays in the foreground, including across tabs; it disconnects on backgrounding.
- Health details include disability categories, disability notes and accessibility assistance needs. Medical ID has known medical conditions, e.g. hypertension, type 1/2 diabetes, asthma, epilepsy, heart/kidney/thyroid conditions, current medicines, allergies and care preferences.
- The white, front/back personal health card automatically reads the saved profile portrait, name, date of birth, age, email and phone. Its rear shows emergency health information. The certificate/PDF export feature has been removed. Profile avatar ring stays orange until a valid saved name, DOB, email, phone and address are present, then turns green.
- Help AI: offline first-aid guides, symptom keyword matching and a red-flag
  emergency checklist. General adult medicine education (not individualized
  medication selection or dosing). The optional image models suggest a guide
  category only; they cannot diagnose, prescribe, or judge injury severity.
- Wearables: scan nearby BLE devices, connect, subscribe to standard GATT heart
  rate and pulse oximeter readings. Compatible devices only. Readings are
  informational, never trigger an automatic SOS. Connection closes when the app is backgrounded or closed. Old measurements are marked stale.
- Optional Health Connect: read synced steps, latest heart rate and oxygen
  saturation from a compatible companion app after permission. Values are not
  guaranteed live; device support varies. Proprietary watches may require their
  manufacturer's app. No developer credentials or health data are bundled.

## Test after upgrading

1. Open Explore with internet. Type an actual place and press Search; approve the first-use prompt. Choose a result to pan to it. Try offline switch and a saved city.
2. In Activity, scan a physical compatible BLE sensor and connect. Verify its real device name, connection indicator and optional readings. Emulator Bluetooth support and proprietary watches vary.
3. In Profile, save fictional valid name, DOB, email, phone and address, without a portrait. Verify the ring becomes green and the first-name initial appears on Home and the white card. Add a photo if desired.
4. In Medical ID, import fictional sample document images, tap Open card and switch sides. Confirm the original images remain private.
5. Test map gestures and search on physical hardware. Select a place, tap Directions with GPS disabled, choose a start point or enable GPS, then calculate an offline/online route. If unavailable, tap Google Maps and confirm.
6. Open Help AI and send "hello", "I feel dizzy", "when should I see a doctor", and "I have chest pain" with fictional symptoms. The last message should show urgent guidance and a dialer button. Do not place an emergency call during a demo. No full Android build or runtime test was possible in the source-generation environment.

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
OpenStreetMap map loads inside the native Android screen. For worldwide place search, enter a query, tap Search or the keyboard Search key, and approve online search on first use. Categories submit an occasional explicit map-centred search. Offline matches appear without a network request. Search uses Photon demo (very occasional use only) with Android device Geocoder fallback; both may fail, and location accuracy/availability cannot be guaranteed. Walking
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
  Online mode shares viewed areas with the map provider. Search requests are not made while typing; first-use search consent is remembered. Online routes still ask for consent. Visible tiles are loaded incrementally using a small memory cache and HTTP disk cache. Offline road overlays are not drawn over raster tiles.
- Map data: Natural Earth (public domain); OpenStreetMap contributors (ODbL).
  See https://operations.osmfoundation.org/policies/tiles/ and
  https://github.com/komoot/photon#demo-server . For production or frequent use, deploy your own Photon service or contract a geocoding provider. The public Nominatim geocoder is no longer used.
  Online pedestrian routing: https://routing.openstreetmap.de/about.html .
  Map issues: https://www.openstreetmap.org/fixthemap .

## Updated interface and privacy

The navigation is Home, Explore, Safety, Activity, Help AI.
The profile is opened by the upper-right avatar; a small sun/moon control
switches the theme there. Home shows online status first, GPS second, battery,
SOS, live GPS, then the premium personal health card. Nearby facilities are
in Explore only. The old journey guardian and visible app dashboard/settings
have been removed. The last first-launch setup step offers location access and
selected contacts, shake SOS and opt-in real SMS. Never enable real SMS during
a simulated demonstration.

The personal card contains optional Aadhaar (12 digits) and ABHA (14 digits)
numbers, displayed masked by default, and private original front/back photo imports for both documents, organized as two white card previews. Open a saved card to view the original photo and switch between front and back. New numbers/images are encrypted using Android
Keystore AES-GCM. Old ABHA images migrate after successful encryption.
The private Medical ID screen blocks normal screenshots; IDs are never included
in SOS, AI or the public browser demo. No government document is issued,
generated or verified. Only import your own existing documents.

## Demonstrate the web version on your phone

Open the hosted showcase via GitHub Pages once enabled (main /docs).
To demonstrate without public hosting, keep the phone USB-connected and run:

```powershell
py -3 -m http.server 8765 --bind 127.0.0.1 --directory dashboard
```

Prefer serving the extracted web showcase directory if you do not want to
serve other files: `py -3 -m http.server 8765 --bind 127.0.0.1 --directory "$env:USERPROFILE\Downloads\AidNet-V35\web"`.
In another terminal run:

```powershell
$adb="$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb -d reverse tcp:8765 tcp:8765
```

Open http://127.0.0.1:8765/showcase.html (or / if serving the extracted web
directory). The browser version is a showcase with no live health readings, local city search, optional online map preview and a link to full OpenStreetMap place search. Use only fictional profile data and sample portraits in the web demo. The app no longer exposes laptop-dashboard
sync settings. Actual identifying and medical data stay on the Android device.

## Optional offline vision model

The built-in text guides work offline immediately. For real on-device image
classification, use `-EnableLocalAi` in addition to the Health Connect flag:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File "$env:USERPROFILE\Downloads\AidNet-V35\Install-AidNet-V35.ps1" -EnableHealthConnect -EnableLocalAi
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

Updated sources reviewed for consistency; XML and JSON assets validated and Python service syntax checked. The full Kotlin/Android compilation and runtime tests require your existing Android Studio project and SDK. The actual Android SDK/Gradle build,
physical GPS, BLE/watch compatibility, SMS delivery, and AI inference could not
be tested in the authoring workspace. Test on your phone before relying on it.
Never rely on AidNet as a substitute for emergency services or a clinician.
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

Google Maps URL documentation: https://developers.google.com/maps/documentation/urls/get-started
