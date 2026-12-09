# Sypayy Studio

Professional Android mobile video editor (`com.sypayy.studio`) built with Kotlin, Jetpack Compose, Material 3, AndroidX Media3 (ExoPlayer, Transformer, Effect), Room, DataStore, and optional Firebase AI Logic.

## GitHub Arkaly APK Taýýarlamak (GitHub Actions)

Bu taslama GitHub Actions bilen awtomatiki APK ýygnamaga taýýardyr (`.github/workflows/android-apk.yml`):

1. Kody täze GitHub repository-ä ýükläň (`git init`, `git add .`, `git commit`, `git push`).
2. GitHub sahypasynda **Actions** bölümine giriň -> **Build Sypayy Studio APK** iş akymyny açyň (ýa-da **Run workflow** düwmesine basyň).
3. Iş akymy tamamlanandan soň, **Artifacts** bölüminden **`sypayy-studio-debug-apk`** faýlyny ýükläp alyň we Android telefonyňyza gurnaň.
4. *(Isleg boýunça Release APK üçin)* GitHub Repository **Settings -> Secrets and variables -> Actions** bölüminde şu gizlin açarlary goşuň:
   - `KEYSTORE_BASE64`: `.jks` keystore faýlyňyzyň base64 görnüşi
   - `STORE_PASSWORD`: Keystore paroly
   - `KEY_PASSWORD`: Açar (key) paroly

## Local Build Instructions (Android Studio / CLI)

```bash
# Run unit & Robolectric tests
./gradlew :app:testDebugUnitTest

# Build Debug APK
./gradlew :app:assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk

# Build Release APK (requires upload keystore env vars)
./gradlew :app:assembleRelease
```
