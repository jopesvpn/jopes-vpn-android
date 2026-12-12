# Jopes VPN Android

Android-клиент VPN для сервиса Jopes VPN.

## Стек

- Kotlin 2.2.21, Jetpack Compose (BOM 2025.05.01), Material 3
- Android Gradle Plugin 8.13.2, Gradle 8.13
- Xray-core через `core-vpn/libs/libv2ray.aar` (AndroidLibXrayLite)
- `hev-socks5-tunnel` 2.21.0 (JNI, `arm64-v8a`, `armeabi-v7a`)
- Android `VpnService`, TUN MTU 1420, локальный SOCKS5 `127.0.0.1:10808`
- OkHttp 4.12.0, kotlinx.serialization 1.9.0, Haze 1.6.10, FlagKit 1.1.0
- minSdk 26, compileSdk/targetSdk 35, JVM target 17

## Модули

| Модуль | Назначение |
|---|---|
| `:app` | Compose UI, ViewModel, activity, диалог обновления, DI |
| `:core-vpn` | `VpnService`, обёртка Xray-core, мост `hev-socks5-tunnel`, split tunnel, уведомление |
| `:core-subscription` | Парсинг подписки (Base64 URI и Xray JSON), модель сервера и фильтры |
| `:core-network` | Клиент customer API, хранилище сессии, идентификатор устройства, спидтест, менеджер обновлений |

## Протоколы

- VLESS + REALITY + Vision (TCP)
- VLESS + XHTTP (REALITY и TLS)
- Hysteria2 (QUIC/UDP, обфускация Salamander)
- Trojan (TLS)
- Shadowsocks (AEAD)
- Формат подписки: Base64 URI-список или Xray JSON

## Требования

- JDK 17 или новее
- Android SDK с platform 35
- Установленные `JAVA_HOME` и `ANDROID_HOME`
- Git

Необязательная переменная окружения:

```bash
JOPES_API_BASE=https://arzhelper.tech/
```

Базовый URL API по умолчанию: `https://arzhelper.tech/`.

## Сборка

Debug:

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export ANDROID_HOME=/opt/android-sdk
./gradlew :app:assembleDebug
```

Артефакты debug (`app/build/outputs/apk/debug/`):

- `app-arm64-v8a-debug.apk`
- `app-armeabi-v7a-debug.apk`
- `app-universal-debug.apk`

Release:

```bash
./gradlew :app:assembleRelease
```

Артефакты release (`app/build/outputs/apk/release/`):

- `app-arm64-v8a-release.apk`
- `app-armeabi-v7a-release.apk`
- `app-universal-release.apk`

## Подпись release

Создать `keystore.properties` в корне проекта (игнорируется Git):

```properties
storeFile=release.jks
storePassword=your-store-password
keyAlias=your-key-alias
keyPassword=your-key-password
```

`storeFile` разрешается относительно корня проекта. Те же значения можно задать через переменные окружения `storeFile`, `storePassword`, `keyAlias`, `keyPassword`. Без конфигурации подписи release-сборка остаётся неподписанной.

## Версионирование

Формат `versionName`:

```text
major.minor.patch[-beta.N]
```

Формула `versionCode`:

```text
versionCode = major * 1000000 + minor * 10000 + patch * 100 + beta
```

`beta` — номер бета-сборки для pre-release и `0` для стабильной версии.

| versionName | versionCode |
|---|---:|
| `0.1.0-beta.1` | `10001` |
| `0.1.0-beta.2` | `10002` |
| `0.1.1-beta.1` | `10101` |
| `0.2.0-beta.1` | `20001` |
| `1.0.0` | `1000000` |

Оба значения задаются в `app/build.gradle.kts` в блоке `defaultConfig`.

## Публикация релиза

Формат тега GitHub release:

```text
android-<versionCode>-<versionName>
```

Backend-эндпоинт обновлений берёт последний не-draft релиз из `jopesvpn/jopes-vpn-android`, выбирает APK с `arm64` в имени файла и сравнивает `versionCode` с установленным приложением.

```bash
gh release create android-10001-0.1.0-beta.1 \
  app/build/outputs/apk/release/app-arm64-v8a-release.apk \
  --repo jopesvpn/jopes-vpn-android \
  --title "0.1.0-beta.1" \
  --notes "Jopes VPN 0.1.0-beta.1" \
  --prerelease
```

Для бета-сборок использовать `--prerelease`. Тег `android-<versionCode>-<versionName>` обязателен для корректного парсинга версии.
