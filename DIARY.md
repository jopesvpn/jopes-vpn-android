# Jopes VPN — рабочий дневник

## Репозитории и окружение
- Android: `/home/terv1q/Desktop/Jopes-VPN-Mobile-App` (Kotlin 2.2.21, Compose, AGP 8.13.2, minSdk 26, target/compile 35, manual DI).
- Бэкенд: `/home/terv1q/Desktop/JopesVPN` (Python 3.13, FastAPI, Remnawave, Next.js apps/site + apps/admin).
- Прод: `jopesvpn-swe1` (48.102.*.*) — основной; `jopesvpn-ru1` (138.124.*.*) — node + hy2-клиент + caddy подписки. SSH: `ssh jopesvpn-swe1` иногда нестабилен, fallback `ssh -J jopesvpn-ru1 jopesvpn-swe1`. Пароль/ключи в `~/.ssh/config`.
- Сайт: `https://arzhelper.tech` (приватность: `/legal/privacy`, приложение: `/app`), API: `https://arzhelper.tech/api/mobile/*`, панель: `https://remnawave.arzhelper.tech`, подписка: `sub-ru.arzhelper.tech`.

## Правила работы
- UI только русский, AMOLED #000000, оранжевый акцент; без комментариев в коде; никаких секретов в git/тестах/отчётах (маскировать IP/UUID/ключи); коммиты `jopesvpn <344823678+jopesvpn@users.noreply.github.com>`, Conventional Commits на русском, без AI-атрибуции, реалистичные даты; теги релизов `android-<code>-<versionName>`; pre-release с 3 APK (arm64, armeabi-v7a, universal).
- `.gitignore`: `.claude/`, `AGENTS.md`, `CLAUDE.md`, `DIARY.md`.
- После релиза обновлять `RELEASE_NOTES.md` и выкладывать GitHub Releases. Мобильное обновление читается из последнего не-draft релиза.

## Что сделано в Android
- Полный аудит + релизы 2.0.0-beta.1..beta.8.
- Ядро: VpnPhase-машина (DISCONNECTED/CONNECTING/CONNECTED/RECONNECTING/STOPPING/ERROR), Mutex-сериализация, teardown, NetworkCallback + подмена underlying networks, IPnat, MTU 1380, hev-socks5-tunnel 2.21.0, Xray console через libv2ray.aar (Xray-core v26.x), sniffing убран с верхнего уровня (ломал старт), domainStrategy=AsIs без AdBlock, sniffing только при AdBlock+geoReady, UseIPv4 при защите IPv6, ондemand логирование Xray warning, `XrayAssets.ensure()` копирует geosite/geoip в filesDir/xray.
- Безопасность: EncryptedSharedPreferences (session, connection, device) с fallback на обычные prefs; миграция legacy jopes_device и удаление plain jopes_connection; стабильный X-HWID (jopes-hwid-v2); crash-логгер filesDir/last_crash.txt в диагностике.
- LauncherRestore: алиасы NotesAlias/CalculatorAlias возвращены в манифест disabled=false; один раз на версию идемпотентно включает MainActivity / отключает алиасы; receiver MY_PACKAGE_REPLACED.
- UI: 4 вкладки Главная/Серверы/Тариф/Меню; плавающий glass BottomNav (Haze, плавная пилюля spring, подпись только у активной вкладки сбоку); темы Dark/AMOLED/Light/SYSTEM (по умолчанию SYSTEM); Главная с телеметрией, спарклайном, маскированным IP по глазику (`IP: 185.•••.•••.12`), плитки Kill Switch/Туннель/DNS, «Приложения · Все приложения»; Серверы — без верхних фильтров, группы свернуты по умолчанию, Автовыбор сверху, Мосты с двумя полуфлагами и названием маршрута «Россия → Швеция»; Тест скорости — кнопка «←», джиттер (прогрев + diff), upload 3 потоками 256 КБ, отмена, замер всех, подтверждение при активном VPN; Тариф — QR (zxing), копирование ключа, deviceLimit, вторичная кнопка бота; Меню — свитчи с белым ползунком, реальные статусы Always-on/battery, DNS-пресеты (DoH), AdBlock, LAN, IPv6, темы/язык, диагностика для поддержки (версия, устройство, Xray, сервер, пинг, скорость, трафик, ошибки, настройки, подсистемы, последний сбой); профиль — имя и аватар из Telegram (Coil + GET /api/mobile/avatar, fallback t.me/i/userpic, инициал).
- Аватар бэкенд: `/v1/mobile/avatar` (customer_api/app.py) + прокси `/api/mobile/avatar` (apps/site) — задеплоено в beta.4? (в прод-релизе сайта).
- Прочее: SubscriptionRefreshWorker (WorkManager, 1/6/12/24 ч), BootReceiver (автоподключение), QS Tile (JopesTileService, API 29+ subtitle), FullScreen intent нет; уведомление throttle 3с + пауза при выключенном экране; пинги 6с/30с; быстрый запуск (lazy AppContainer).
- Release-сборка: `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ANDROID_HOME=/opt/android-sdk ./gradlew ... --no-parallel -q` (ОЗУ 14 ГБ мало при эмуляторе+сборке — падало; эмулятор убить). MockPreviewActivity в `src/debug` для скриншотов (в release отсутствует, проверять aapt2).

## Прод-архитектура (как устроено)
- `swe1` (`/opt/jopesvpn`): docker compose `deploy/production/docker-compose.yml` (+ `.node.yml`): bot, admin-web, customer-web (сайт), panel (remnawave/backend:3.4.7), postgres, valkey, subpage, grafana/prometheus/loki/alloy, checker, node (remnawave/node:3.4.3), ru-swe-hy2-server (udp 19576).
- `ru1`: remnanode (тот же образ, порты 2443/3443/4443 udp/9443/13053/18443 и др.), ru1-sub-caddy (443, sub-ru), ru-swe-hy2-client (SOCKS 127.0.0.1:19577 → swe1:19576), jopes-checker-ru.
- Pull-подписка: `sub-ru.arzhelper.tech` (Caddy → ru1 node). Мосты russia_sweden_* идут через hy2 19577→19576. Путь ru1↔swe1 нестабилен: 40–80% packet loss UDP/ICMP → Hysteria2/мосты лагают; TCP 443/2443 живы.
- Remnawave panel API: `https://remnawave.arzhelper.tech/api/...`, Bearer `PANEL_API_TOKEN` из `/opt/jopesvpn/deploy/production/.env` (читать через `docker exec jopesvpn-production-bot python` — python 3.13 и сеть; в curl-контейнере токен/сеть не работают). Hosts: `/api/hosts` PATCH `{uuid, remark, isDisabled, viewPosition, tags}`. Subscription rules: `/api/subscription-settings` PATCH `{uuid, responseRules:{rules:[...]}}` — учесть: при PATCH обязательно передавать uuid; убрали tag-фильтры (includeHostsByTags не срабатывал), теперь все правила без фильтра и отдают все enabled-хосты.
- Хосты (после чистки, beta.3+): включены 6 — Швеция XHTTP Reality (3443), Швеция XHTTP TLS (9443), Швеция Hysteria 2 (4443/udp), Россия Мост в Швецию (443), Россия XHTTP Reality (3443), Россия Hysteria 2 (4443/udp). Выключены: ⚡ Быстрый, ⚡ Hysteria, VLESS Reality, Trojan, Shadowsocks, XHTTP TLS RU. Все включённые с тегом JOPES_APP.
- Профили конфиграции в панели: основной, Sweden (917480d9…), Russia (e1462691…). Инбаунды: sweden_vless_tcp_reality(2443), sweden_xhttp_reality(3443), sweden_shadowsocks(13053), sweden_trojan(10443), sweden_xhttp_tls(9443), sweden_hysteria2(4443); russia_vless_tcp_reality, russia_xhttp_reality, russia_youtube_xhttp, russia_sweden_xhttp, russia_shadowsocks, russia_sweden_reserve, russia_direct_xhttp_tls, russia_hysteria2, russia_sweden_https, russia_sweden_https_h2, russia_trojan.
- Бэкап панели до правок: `/root/panel-backup-20261223/all.json` на swe1 (hosts, sub, profiles).

## Деплой (важно, как релизить прод)
- Схема: `full-release.py <release.tar.gz> <backup-dir> <sha recovery>` из `/opt/jopesvpn/deploy/production`. Требует в backup-dir: `source-before.tar.gz` (текущие исходники по политике `tools/package_release.py` + RELEASE_COMMIT/RELEASE_MANIFEST.json/deploy/production/.env), `recovery.tar` (с `backup-export.py --root /opt/jopesvpn --uncompressed`), `release.tar.gz`, `release.tar.manifest.json`, `images.json` (docker inspect текущих admin-web/bot/customer-web), `SHA256.json` (хэши всех файлов backup, ключ `recovery.tar` должен совпасть с arg3).
- На swe1 системный python 3.10 — в нём нет `hashlib.file_digest`/`Path.is_junction`, поэтому `full-release.py` и `package_release.py` нужно гонять через контейнерный python 3.13: `docker run --rm --user root --network host -v /usr/bin/docker:/usr/bin/docker:ro -v /usr/libexec/docker:/usr/libexec/docker:ro -v /usr/lib/docker:/usr/lib/docker:ro -v /var/run/docker.sock:/var/run/docker.sock -v /opt/jopesvpn:/opt/jopesvpn -v /home/jopesvpn:/home/jopesvpn -w /opt/jopesvpn/deploy/production --entrypoint python jopesvpn-admin-web:1.0.0 /opt/jopesvpn/deploy/production/full-release.py ...`.
- Пакет: локально `.venv/bin/python tools/package_release.py /tmp/release/candidate.tar.gz` (+ `.manifest.json`), scp на swe1, скопировать в backup dir.
- Ограничение CPU: по умолчанию 2 сэмпла насыщения >95% → abort. Для Next-сборки ставить `-e JOPES_RELEASE_CPU_FULL_SAMPLES=10 -e JOPES_RELEASE_ALLOW_CPU_SATURATION=1`.
- Инкрементальный режим для Python: патчит файлы в текущем образе без полной пересборки (bot, admin-web). `customer-web` всегда пересобирает Next (долго ~15+ мин на маленьком сервере, 4 ГБ RAM).
- Релиз `20261223T1900Z-site-app` (страница /app + api/mobile/avatar + подписи/фильтры) запущен в фоне, собран customer-web, требуется проверить `/app` и `/` (если не доделался — повторить команду).

## Тестовые данные и ограничения
- Android-эмулятор `jopes_test` (x86_64) в `~/.android/avd`, ARM-only hev не работает, только mock-state скриншоты; убивать после.
- Unit-тесты: core-subscription 13, core-vpn 5, app 13; lintDebug 0 ошибок.
- Firewall swe1 (ufw): открыты 22/80/443/2443/3443/4444udp/9443/10443/13053/2222/8443/19576udp(only 138.124.253.15); ru1 — свои правила.
- Старые секреты (IP/UUID/pbk/sid) удалены из git-истории force-push (заменено на RFC5737 203.0.113.10/198.51.100.20, example.test). Старые ключи всё равно лучше ротировать.
