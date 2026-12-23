# Jopes VPN 0.1.0-beta.10

Версия: `0.1.0-beta.10`
versionCode: `10010`
Дата: 2026-12-23

## Изменения

- Нижняя навигация: вкладки равномерно заполняют плашку, боковые и вертикальные отступы симметричны.
- Тест скорости: исправлена отдача — прогресс и итоговое значение загрузки теперь обновляются корректно.
- Репозиторий: очищена история от служебных метаданных.

## APK

| Файл | ABI | Размер | SHA-256 |
|---|---|---:|---|
| `app-arm64-v8a-release.apk` | `arm64-v8a` | 44 804 528 Б | `dccd36a7a6fb186468b7f60d31af5fa0c2d6002775887e2f5544403e10caeb10` |
| `app-armeabi-v7a-release.apk` | `armeabi-v7a` | 43 985 336 Б | `a292cf799976a51ae9da9afe328a53cada573b39e1f89c85789c0d63bcccb470` |
| `app-universal-release.apk` | `arm64-v8a`, `armeabi-v7a` | 150 855 827 Б | `b278da0550858c3b79b5c9d66d0fece9dd02f289fbe3fddd7de74528994af0ad` |

Для установки на arm64-устройства использовать `app-arm64-v8a-release.apk`.

Подпись: `CN=Jopes VPN, O=Jopes VPN, C=RU`
SHA-256 сертификата: `0273ddfc883a35f5e2183e65f540d06528f2df43c501a799cf2b4683e96dc204`

## Примечания

- Обновление приложения работает через `/api/mobile/version`; backend читает последний не-draft релиз из `jopesvpn/jopes-vpn-android` и выбирает APK с `arm64` в имени.
- Тег релиза: `android-10010-0.1.0-beta.10`.
