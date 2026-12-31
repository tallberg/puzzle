# Tiny Puzzles

Puzzle games for toddlers (2–3 years), Android 8.0+. Four games, switched with the big tabs on the home screen:

**Puzzle** – jigsaw puzzles
- 8 built-in pictures, plus "add your own" via the system photo picker (no permissions needed). Long-press an own photo to remove it.
- Difficulty picked by sight: 2, 4, 6 or 9 pieces.
- Faint picture guide on the board, generous snap-to-place, sounds and haptics, confetti on completion.

**Shapes** – drag-and-drop shape matching
- Drag each coloured shape (circle, square, triangle, star, heart, diamond) onto its matching dashed outline.
- Pick 2–5 shapes; "next" adds one more shape, up to 5.
- Right shape snaps in; a wrong one plays a soft tone and glides back to the tray.

**Shadows** – match pictures to their shadows
- Drag a cat, duck, fish, car, rocket, house, tree or sun onto its grey silhouette.
- 2–5 pictures per round, same rules as Shapes.

**Colours** – colour sorting
- Drag balls into the basket of the same colour.
- Four levels: from 2 baskets with 2 balls each up to 4 baskets with 3 balls each.

**Parental lock**
- In a game, the home button must be held for 2 seconds (a ring fills up); a short tap only shows a hint.
- The back button/gesture is ignored in games and on the home screen.

## Build

You need JDK 17 and the Android SDK (platform 34, build-tools 34.0.0). Gradle itself is downloaded by the wrapper (`gradlew` / `gradlew.bat`). The finished APK ends up in `app/build/outputs/apk/release/app-release.apk`.

### Windows – Android Studio (easiest)

1. Install Android Studio: `winget install Google.AndroidStudio` (or download from https://developer.android.com/studio). Finish the first-run setup wizard; it installs the Android SDK.
2. Clone the repo: `git clone https://github.com/tallberg/puzzle.git`
3. In Android Studio: **File ▸ Open** and pick the `puzzle` folder. Wait for the Gradle sync to finish; accept any prompt to install missing SDK packages.
4. **Build ▸ Build App Bundle(s) / APK(s) ▸ Build APK(s)**. This gives a debug APK in `app\build\outputs\apk\debug\app-debug.apk`, which is fine to install on your own devices.

### Windows – command line (PowerShell)

1. Install JDK 17 and Git, then open a **new** PowerShell window:
   ```powershell
   winget install Microsoft.OpenJDK.17
   winget install Git.Git
   ```
2. Install the Android SDK (skip if Android Studio already installed it in `%LOCALAPPDATA%\Android\Sdk`):
   ```powershell
   $sdk = "$env:LOCALAPPDATA\Android\Sdk"
   Invoke-WebRequest https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip -OutFile "$env:TEMP\cmdline-tools.zip"
   Expand-Archive "$env:TEMP\cmdline-tools.zip" "$sdk\cmdline-tools" -Force
   Rename-Item "$sdk\cmdline-tools\cmdline-tools" latest
   & "$sdk\cmdline-tools\latest\bin\sdkmanager.bat" --licenses   # answer y
   & "$sdk\cmdline-tools\latest\bin\sdkmanager.bat" "platform-tools" "platforms;android-34" "build-tools;34.0.0"
   ```
3. Point Gradle at the SDK (once), then open a **new** PowerShell window:
   ```powershell
   [Environment]::SetEnvironmentVariable("ANDROID_HOME", "$env:LOCALAPPDATA\Android\Sdk", "User")
   ```
4. Build:
   ```powershell
   git clone https://github.com/tallberg/puzzle.git
   cd puzzle
   .\gradlew.bat assembleRelease
   ```

### WSL (Ubuntu)

Clone inside the Linux file system (e.g. `~/puzzle`), not under `/mnt/c` – builds there are much slower.

1. Install JDK 17 and tools:
   ```bash
   sudo apt update && sudo apt install -y openjdk-17-jdk-headless unzip git
   ```
2. Install the Android SDK:
   ```bash
   mkdir -p ~/android-sdk/cmdline-tools && cd ~/android-sdk/cmdline-tools
   curl -fLO https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
   unzip -q commandlinetools-linux-11076708_latest.zip && mv cmdline-tools latest
   yes | ~/android-sdk/cmdline-tools/latest/bin/sdkmanager --licenses > /dev/null
   ~/android-sdk/cmdline-tools/latest/bin/sdkmanager "platform-tools" "platforms;android-34" "build-tools;34.0.0"
   echo 'export ANDROID_HOME=$HOME/android-sdk' >> ~/.bashrc && source ~/.bashrc
   ```
3. Build:
   ```bash
   git clone https://github.com/tallberg/puzzle.git ~/puzzle
   cd ~/puzzle
   ./gradlew assembleRelease
   ```
4. Open the APK folder in Windows Explorer: `cd app/build/outputs/apk/release && explorer.exe .`

### Install on a phone or tablet

- **Copy the file:** send `app-release.apk` to the device (USB, Google Drive, e-mail …), open it there and allow installing from that app when asked.
- **With adb (Windows):** turn on *USB debugging* in the device's developer options, connect it by USB and run `adb install -r app\build\outputs\apk\release\app-release.apk` (`adb` is in `%LOCALAPPDATA%\Android\Sdk\platform-tools`). WSL cannot see USB devices by default, so run `adb` from Windows.

Release builds are currently signed with the debug key (fine for side-loading; set up a real keystore before publishing to Google Play).

Built-in pictures and sounds are generated by `python3 tools/generate_assets.py` (needs Pillow).
