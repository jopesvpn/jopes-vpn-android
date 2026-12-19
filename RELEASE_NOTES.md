# Jopes VPN 0.1.0-beta.4

Версия: `0.1.0-beta.4`
versionCode: `10004`
Дата: 2026-12-23

## Изменения

- Диалог обновления показывает только раздел «Изменения» из релиза, без заголовка, метаданных и таблицы APK.
- Убраны markdown-маркеры и пустые строки в тексте обновления.
- Добавлен тест форматирования заметок релиза.

## APK

| Файл | ABI | Размер | SHA-256 |
|---|---|---:|---|
| `app-arm64-v8a-release.apk` | `arm64-v8a` | 44 738 820 Б | `b039c7bd8d7bf83f5e487b9af33bee521eabc46e6f2b262603201ec58b60cc83` |
| `app-armeabi-v7a-release.apk` | `armeabi-v7a` | 43 919 628 Б | `d114532434835a17d2704c22056d5edf1326596e280cc15e3b121d54c69860d7` |
| `app-universal-release.apk` | `arm64-v8a`, `armeabi-v7a` | 150 790 119 Б | `8627aead0e65c10ef04b4c3a974691d04c6b6d837e3609f1ea37f02305f7459c` |

Для установки на arm64-устройства использовать `app-arm64-v8a-release.apk`.

Подпись: `CN=Jopes VPN, O=Jopes VPN, C=RU`
SHA-256 сертификата: `0273ddfc883a35f5e2183e65f540d06528f2df43c501a799cf2b4683e96dc204`

## Примечания

- Обновление приложения работает через `/api/mobile/version`; backend читает последний не-draft релиз из `jopesvpn/jopes-vpn-android` и выбирает APK с `arm64` в имени.
- Тег релиза: `android-10004-0.1.0-beta.4`.
