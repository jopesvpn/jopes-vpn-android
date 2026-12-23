# Jopes VPN 0.2.0-beta.4

Версия: `0.2.0-beta.4`
versionCode: `20004`
Дата: 2026-12-23

## Изменения

- Навигация: названия вкладок скрыты, показываются только у активной.
- Аккаунт: имя и аватар из Telegram (`/api/mobile/avatar` с fallback на `t.me/i/userpic`), вместо чипа `PRO/FREE`.
- «Скопировать диагностику»: расширенный отчёт для поддержки (версия, Android, устройство, Xray, VPN, сервер, пинг, скорость, трафик, ошибка, настройки, Kill Switch, батарея, подписка) без IP, токенов и ключей.
- VPN: MTU 1380 синхронизирован с `hev`, `hev` таймауты, IPv6-маршрут согласован с `hev` (`fdfe:dcba:9876::1`), `domainStrategy AsIs` без AdBlock, `loglevel warning`, троттлинг уведомления.
- Спидтест: прогревочный ping-запрос, честный джиттер, параллельная отдача 3 потоками.
- Политика конфиденциальности: `https://arzhelper.tech/legal/privacy`.

## APK

| Файл | ABI | Размер | SHA-256 |
|---|---|---:|---|
| `app-arm64-v8a-release.apk` | `arm64-v8a` | 45 067 527 Б | `eac4436ebac98a9a034686b77216a457f93077d96a7316f49c6a0f776d8d234f` |
| `app-armeabi-v7a-release.apk` | `armeabi-v7a` | 44 248 335 Б | `eb52d73c47fc04028cb087e90f1ff91b158554ee7d398bb0bff4c8016789500b` |
| `app-universal-release.apk` | `arm64-v8a`, `armeabi-v7a` | 151 118 826 Б | `4e5df645133bb45b8617821d01abd2ceabdf50ccc0696ea825b15df4e2ad607d` |

Подпись: `CN=Jopes VPN, O=Jopes VPN, C=RU`
SHA-256 сертификата: `0273ddfc883a35f5e2183e65f540d06528f2df43c501a799cf2b4683e96dc204`

## Серверная часть (панель Remnawave)

- Отключены нестабильные/дублирующие хосты: `⚡ Быстрый` (SE/RU), `Hysteria` (SE), `Hysteria 2` (SE/RU), `Мост в Швецию` (RU). Рабочие хосты `VLESS Reality`, `XHTTP Reality`, `XHTTP TLS`, `Trojan`, `Shadowsocks` помечены тегом `JOPES_APP`.
- Правило `Jopes VPN — приложение` теперь отдаёт только `JOPES_APP` (`includeHostsByTags`), правило `Happ/INCY/RenoarX` — все остальные (`excludeHostsByTags: JOPES_APP`).
- Бэкап состояния панели до правок: `/root/panel-backup-20261223/all.json` на swe1.

## Примечания

- Тег релиза: `android-20004-0.2.0-beta.4`.
