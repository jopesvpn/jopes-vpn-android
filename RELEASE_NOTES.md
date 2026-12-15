# Jopes VPN 0.1.0-beta.2

Версия: `0.1.0-beta.2`
versionCode: `10002`
Дата: 2026-12-22

## Изменения

- Исправлено полное отключение VPN из приложения: TUN закрывается, native-туннель и Xray-core останавливаются, foreground-уведомление снимается.
- Убран возврат сервиса после остановки (`START_NOT_STICKY`).
- Устранена гонка между повторным подключением и остановкой native-туннеля.
- Уведомление больше не перезаписывается после начала остановки.

## APK

| Файл | ABI | Размер | SHA-256 |
|---|---|---:|---|
| `app-arm64-v8a-release.apk` | `arm64-v8a` | 44 738 824 Б | `64d9272eca82b2d3d871b2e49f0b903de71ab573e98229bbf686cfd751c565b5` |
| `app-armeabi-v7a-release.apk` | `armeabi-v7a` | 43 919 632 Б | `c0d421386543d5a4fb25a646f06a76be908776046abb5ed6bb3a0e109f205b51` |
| `app-universal-release.apk` | `arm64-v8a`, `armeabi-v7a` | 150 790 123 Б | `dad42f1958d895b32934c01ab86f9f0f5445e25acf846bf78501118bf8f21f07` |

Для установки на arm64-устройства использовать `app-arm64-v8a-release.apk`.

Подпись: `CN=Jopes VPN, O=Jopes VPN, C=RU`
SHA-256 сертификата: `0273ddfc883a35f5e2183e65f540d06528f2df43c501a799cf2b4683e96dc204`

## Примечания

- Обновление приложения работает через `/api/mobile/version`; backend читает последний не-draft релиз из `jopesvpn/jopes-vpn-android` и выбирает APK с `arm64` в имени.
- Тег релиза: `android-10002-0.1.0-beta.2`.
- Для ручной проверки на x86_64-эмуляторе VPN не запустится: нативный `libhev-socks5-tunnel.so` собран только для `arm64-v8a` и `armeabi-v7a`.
