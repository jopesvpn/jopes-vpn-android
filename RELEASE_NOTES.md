# Jopes VPN 0.2.0-beta.1

Версия: `0.2.0-beta.1`
versionCode: `20001`
Дата: 2026-12-23

## Изменения

- Безопасность: outbound и HWID в EncryptedSharedPreferences, боевые секреты убраны из тестов, маскировка IP и сырых ошибок, Log вырезан в release.
- VPN-ядро: state-машина VpnPhase, сериализация команд, гарантированный teardown, синхронизация с системным VPN, LAN-обход, защита IPv6, запрет пустого ONLY_SELECTED.
- Сеть: NetworkCallback и автопереподключение, BootReceiver, реальный статус Always-on/Lockdown, батарея без ограничений, QS Tile без краша API 26–28.
- Ядро Xray: sniffing, routing, AdBlock, DNS-пресеты с DoH, устойчивый парсер подписки.
- Данные: уникальные имена серверов, роли, избранное, автовыбор, честный пинг и спидтест с джиттером, потерями, отменой и замером всех.
- Автообновление подписки через WorkManager, настройки темы, языка, иконки, уведомлений.
- UI: новая дизайн-система с Dark/AMOLED/Light, 4 вкладки Главная/Серверы/Тариф/Меню, пересобраны все экраны, QR подписки, официальные иконки соцсетей.

## APK

| Файл | ABI | Размер | SHA-256 |
|---|---|---:|---|
| `app-arm64-v8a-release.apk` | `arm64-v8a` | 44 903 548 Б | `6fb8d04a01033027c6e823ae192a986f7b938757d735bb6ac04ff8f27f77336b` |
| `app-armeabi-v7a-release.apk` | `armeabi-v7a` | 44 084 356 Б | `698c3f8ab4934c0383cea9841679511e82fd1b99859c226b9213a29a23aaab9c` |
| `app-universal-release.apk` | `arm64-v8a`, `armeabi-v7a` | 150 954 847 Б | `f80c90f990d05aed37df65cbc88a36c45291ef7827f1bee67666c2db5cfbc729` |

Для установки на arm64-устройства использовать `app-arm64-v8a-release.apk`.

Подпись: `CN=Jopes VPN, O=Jopes VPN, C=RU`
SHA-256 сертификата: `0273ddfc883a35f5e2183e65f540d06528f2df43c501a799cf2b4683e96dc204`

## Примечания

- Тег релиза: `android-20001-0.2.0-beta.1`.
- Старые ключи и IP из git-истории рекомендуется ротировать.
