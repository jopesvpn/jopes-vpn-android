# Jopes VPN 0.1.0-beta.3

Версия: `0.1.0-beta.3`
versionCode: `10003`
Дата: 2026-12-23

## Изменения

- Исправлена кнопка питания: `pointerInput` сохранял устаревший `onClick` через `rememberUpdatedState`, из-за чего после переподключения повторное нажатие снова отправляло `START` вместо `STOP`.
- Остановка VPN отправляет `ACTION_STOP` в сервис до fallback `stopService()`, снимает уведомление и корректно освобождает TUN, native-туннель и Xray-core.
- Добавлены логи жизненного цикла `JopesVpnService` для диагностики.
- Проверено на эмуляторе: цикл connect -> disconnect -> reconnect -> disconnect без перезапуска приложения.

## APK

| Файл | ABI | Размер | SHA-256 |
|---|---|---:|---|
| `app-arm64-v8a-release.apk` | `arm64-v8a` | 44 738 824 Б | `b11b222451caf7f0132b1ec228f29b66820fa90dc9fe59b9c464486788465bcf` |
| `app-armeabi-v7a-release.apk` | `armeabi-v7a` | 43 919 632 Б | `e51872b5acf65bc8789b562c36e6f25c20898a39f765893347ee6b458908c08c` |
| `app-universal-release.apk` | `arm64-v8a`, `armeabi-v7a` | 150 790 123 Б | `150fe75f9ea61440373af71772771ea8ee6b81a219772d34e0b46e27e8a3e32a` |

Для установки на arm64-устройства использовать `app-arm64-v8a-release.apk`.

Подпись: `CN=Jopes VPN, O=Jopes VPN, C=RU`
SHA-256 сертификата: `0273ddfc883a35f5e2183e65f540d06528f2df43c501a799cf2b4683e96dc204`

## Примечания

- Обновление приложения работает через `/api/mobile/version`; backend читает последний не-draft релиз из `jopesvpn/jopes-vpn-android` и выбирает APK с `arm64` в имени.
- Тег релиза: `android-10003-0.1.0-beta.3`.
