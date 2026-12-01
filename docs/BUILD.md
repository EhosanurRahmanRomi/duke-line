# Build Duke Line

The project uses Java and Android SDK 35. It supports Android 8.0 and later. Open the checkout in Android Studio and build the `app` module, or use the Python 3.11+ script with JDK 17 and Android SDK Build Tools 35.0.0.

```powershell
python build.py --jdk 'C:\Dev\jdk-17' --android-jar 'C:\Android\Sdk\platforms\android-35\android.jar' --build-tools 'C:\Android\Sdk\build-tools\35.0.0' --abi arm64-v8a --build-dir build/local --output Duke-Line.apk
```

Omit `--abi` for a universal APK. The script downloads OpenCV 4.12.0 from Maven Central and compares its SHA-256 with the pinned value. Pass `--opencv-aar` to use a verified local copy. The script compiles, signs and verifies the APK.

The script stores the signing key and its password in the selected build directory. Keep them local. An Android in-place update must use the same signer as the version already installed.

## Design

The detector fits the ground corners at 9 and 3 o’clock and uses their midpoint as the center. The planner extrapolates in both directions from the target through that midpoint. The two searches check their own deployment boundary when visible. OpenCV matches static landmarks to follow the map across translation and zoom. The overlay gives touches back to the game as soon as the target is selected.

The app’s Android emulator checks used a practice board and replayed captures to exercise screen registration, touch-through, pans and pinches, appearance preferences, and automatic guide cleanup. A verified visual guide still represents an estimate of the equipment’s flight.

Third-party license materials for the bundled OpenCV Android distribution are under [app assets](../app/src/main/assets/).
