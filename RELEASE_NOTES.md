# Jopes VPN 0.1.0-beta.9

Версия: `0.1.0-beta.9`
versionCode: `10009`
Дата: 2026-12-23

## Изменения

- Нижняя навигация: плашка уже, боковые отступы 28dp, симметричное распределение вкладок.
- Тест скорости: добавлен замер через активное подключение (локальный SOCKS), изоляция ошибок по серверам.

## APK

| Файл | ABI | Размер | SHA-256 |
|---|---|---:|---|
| `app-arm64-v8a-release.apk` | `arm64-v8a` | 44 804 528 Б | `841045614349e2193f6e373fc4d313a570bc8b7f6fe3d318ddfb413aaa9a2237` |
| `app-armeabi-v7a-release.apk` | `armeabi-v7a` | 43 985 336 Б | `3c28a908a99648c3d20283a5b31eb6070677e2b763b5a5c5bacb34723fc9cb81` |
| `app-universal-release.apk` | `arm64-v8a`, `armeabi-v7a` | 150 855 827 Б | `fb914bd94ac9e6c00b9087f5bf2aadace1568a24b71b4ce78f0053c6fdfeed71` |

Для установки на arm64-устройства использовать `app-arm64-v8a-release.apk`.

Подпись: `CN=Jopes VPN, O=Jopes VPN, C=RU`
SHA-256 сертификата: `0273ddfc883a35f5e2183e65f540d06528f2df43c501a799cf2b4683e96dc204`

## Примечания

- Обновление приложения работает через `/api/mobile/version`; backend читает последний не-draft релиз из `jopesvpn/jopes-vpn-android` и выбирает APK с `arm64` в имени.
- Тег релиза: `android-10009-0.1.0-beta.9`.
