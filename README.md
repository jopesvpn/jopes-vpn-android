# Jopes VPN Android

Android VPN client for the Jopes VPN service.

## Stack

- Kotlin 2.2.21, Jetpack Compose (BOM 2025.05.01), Material 3
- Android Gradle Plugin 8.13.2, Gradle 8.13
- Xray-core via `core-vpn/libs/libv2ray.aar` (AndroidLibXrayLite)
- `hev-socks5-tunnel` 2.21.0 (JNI, `arm64-v8a`, `armeabi-v7a`)
- Android `VpnService`, TUN MTU 1420, local SOCKS5 `127.0.0.1:10808`
- OkHttp 4.12.0, kotlinx.serialization 1.9.0, Haze 1.6.10, FlagKit 1.1.0
- minSdk 26, compileSdk/targetSdk 35, JVM target 17

## Modules

| Module | Responsibility |
|---|---|
| `:app` | Compose UI, ViewModel, activity, update dialog, dependency wiring |
| `:core-vpn` | `VpnService`, Xray-core wrapper, `hev-socks5-tunnel` bridge, split tunnel, notification |
| `:core-subscription` | Subscription parsing (Base64 URI list and Xray JSON), server model and filters |
| `:core-network` | Customer API client, session storage, device identity, speed test, update manager |

## Protocols

- VLESS + REALITY + Vision (TCP)
- VLESS + XHTTP (REALITY and TLS)
- Hysteria2 (QUIC/UDP, Salamander obfuscation)
- Trojan (TLS)
- Shadowsocks (AEAD)
- Subscription input: Base64-encoded URI list or Xray JSON

## Requirements

- JDK 17 or newer
- Android SDK with platform 35
- `JAVA_HOME` and `ANDROID_HOME` set
- Git

Optional environment variable:

```bash
JOPES_API_BASE=https://arzhelper.tech/
```

Default API base URL is `https://arzhelper.tech/`.

## Build

Debug:

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export ANDROID_HOME=/opt/android-sdk
./gradlew :app:assembleDebug
```

Debug APK outputs (`app/build/outputs/apk/debug/`):

- `app-arm64-v8a-debug.apk`
- `app-armeabi-v7a-debug.apk`
- `app-universal-debug.apk`

Release:

```bash
./gradlew :app:assembleRelease
```

Release APK outputs (`app/build/outputs/apk/release/`):

- `app-arm64-v8a-release.apk`
- `app-armeabi-v7a-release.apk`
- `app-universal-release.apk`

## Release signing

Create `keystore.properties` in the project root (ignored by Git):

```properties
storeFile=release.jks
storePassword=your-store-password
keyAlias=your-key-alias
keyPassword=your-key-password
```

`storeFile` is resolved relative to the project root. The same values can be supplied through environment variables `storeFile`, `storePassword`, `keyAlias`, `keyPassword`. Without signing configuration the release build is unsigned.

## Versioning

`versionName` format:

```text
major.minor.patch[-beta.N]
```

`versionCode` formula:

```text
versionCode = major * 1000000 + minor * 10000 + patch * 100 + beta
```

`beta` is the beta number for pre-release builds and `0` for stable builds.

| versionName | versionCode |
|---|---:|
| `0.1.0-beta.1` | `10001` |
| `0.1.0-beta.2` | `10002` |
| `0.1.1-beta.1` | `10101` |
| `0.2.0-beta.1` | `20001` |
| `1.0.0` | `1000000` |

Both values are set in `app/build.gradle.kts` under `defaultConfig`.

## Release publication

GitHub release tag format:

```text
android-<versionCode>-<versionName>
```

The backend update endpoint resolves the latest non-draft release from `jopesvpn/jopes-vpn-android`, selects the APK whose filename contains `arm64`, and compares `versionCode` with the installed app.

```bash
gh release create android-10001-0.1.0-beta.1 \
  app/build/outputs/apk/release/app-arm64-v8a-release.apk \
  --repo jopesvpn/jopes-vpn-android \
  --title "0.1.0-beta.1" \
  --notes "Jopes VPN 0.1.0-beta.1" \
  --prerelease
```

Use `--prerelease` for beta builds. The `android-<versionCode>-<versionName>` tag is required for correct version parsing.
