# Jopes VPN 0.1.0-beta.1

Версия: `0.1.0-beta.1`
versionCode: `10001`
Дата: 2026-12-22

## APK

| Файл | ABI | Размер | SHA-256 |
|---|---|---:|---|
| `app-arm64-v8a-release.apk` | `arm64-v8a` | 44 738 824 Б | `0da2e546a997422c76374a75a278194110c67c5c7642406b30d265cf1b0625a6` |
| `app-armeabi-v7a-release.apk` | `armeabi-v7a` | 43 919 632 Б | `c817b1d5ba2ba00504cd684b9b65676b71020b02a31ac88cc4d11ef61a110a50` |
| `app-universal-release.apk` | `arm64-v8a`, `armeabi-v7a` | 150 790 123 Б | `865a4da08147ff5d928ddb678b7a76ef6d04f9ffc33ce1c0648497cdaceef0f0` |

Для установки на arm64-устройства использовать `app-arm64-v8a-release.apk`.

Подпись: `CN=Jopes VPN, O=Jopes VPN, C=RU`
SHA-256 сертификата: `0273ddfc883a35f5e2183e65f540d06528f2df43c501a799cf2b4683e96dc204`

## Реализовано

- Вход по одноразовому ключу из Telegram-бота, долгоживущая сессия, выход из аккаунта
- Подписка: Base64-список URI и Xray JSON
- Протоколы: VLESS + REALITY + Vision, VLESS + XHTTP (REALITY/TLS), Hysteria2 (Salamander), Trojan, Shadowsocks
- Список серверов: поиск, фильтры, ping, зелёный/красный статус, сортировка доступных выше
- Главный экран: таймер сессии, выбор сервера каруселью, статус подключения, трафик и скорость
- VPN: `VpnService`, TUN MTU 1420, Xray-core, `hev-socks5-tunnel`, локальный SOCKS5 `127.0.0.1:10808`
- Раздельное туннелирование, пользовательский DNS
- Уведомление с таймером, сервером, скоростью, трафиком и действием отключения
- Запрос разрешения на отображение поверх других окон
- Тест скорости: ping, скачивание, загрузка с пошаговым прогрессом
- Проверка обновлений через backend, скачивание APK с проверкой SHA-256, установка через FileProvider
- Настройки: подписка, тарифы, трафик, срок действия, DNS, split tunnel, автообновление, версия
- Тёмная тема, Compose UI, Haze, флаги FlagKit, иконка Telegram
- Юнит-тесты парсинга подписки, split routing, форматтеров и UI-сценариев

## Примечания

- Обновление приложения работает через `/api/mobile/version`; backend читает последний не-draft релиз из `jopesvpn/jopes-vpn-android` и выбирает APK с `arm64` в имени.
- Тег релиза: `android-10001-0.1.0-beta.1`.
- Для ручной проверки на x86_64-эмуляторе VPN не запустится: нативный `libhev-socks5-tunnel.so` собран только для `arm64-v8a` и `armeabi-v7a`.
