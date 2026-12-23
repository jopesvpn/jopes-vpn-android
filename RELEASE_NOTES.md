# Jopes VPN 0.2.0-beta.8

Версия: `0.2.0-beta.8`
versionCode: `20008`
Дата: 2026-12-23

## Изменения

- Стабильность запуска: `LauncherRestore` теперь идемпотентен и выполняется один раз на версию (проверяет реальные состояния компонентов перед `setComponentEnabledSetting`).
- Защита от краша хранилища: `SessionStore`/`ConnectionStore`/`DeviceIdentity` при ошибке Keystore/EncryptedSharedPreferences переходят на обычные prefs вместо падения.
- Ленивая инициализация хранилищ в `AppContainer` — быстрый старт.
- Логгер последнего необработанного исключения в `filesDir/last_crash.txt`, строка «Последний сбой» добавлена в «Скопировать диагностику».
- Исправлен счётчик приложений в раздельном туннеле (исключён собственный пакет, было `-1`).

## APK

| Файл | ABI | Размер | SHA-256 |
|---|---|---:|---|
| `app-arm64-v8a-release.apk` | `arm64-v8a` | 45 067 527 Б | `8b000c8a6e26255ff9531b0db2eca25a10cdfcf027f10cabeb360d08634e5bcb` |
| `app-armeabi-v7a-release.apk` | `armeabi-v7a` | 44 248 335 Б | `cbaf542be5ff42f6a925e8b153948eacda19451b068c8e98026f5ef5f58789c5` |
| `app-universal-release.apk` | `arm64-v8a`, `armeabi-v7a` | 151 118 826 Б | `196e113244ce778fb5a97c16a54cf9e238dfe8ccac38f412cb9bdac2961c7fe2` |

Подпись: `CN=Jopes VPN, O=Jopes VPN, C=RU`
SHA-256 сертификата: `0273ddfc883a35f5e2183e65f540d06528f2df43c501a799cf2b4683e96dc204`

## Примечания

- Тег релиза: `android-20008-0.2.0-beta.8`.
