# Jopes VPN 0.2.0-beta.3

Версия: `0.2.0-beta.3`
versionCode: `20003`
Дата: 2026-12-23

## Изменения

- Возврат ярлыка при обновлении с `0.2.0-beta.1`: старые `activity-alias` с `enabled=false` и перенаправлением на основную иконку, `LauncherRestoreReceiver` на `MY_PACKAGE_REPLACED` и идемпотентный `LauncherRestore.restore` в `JopesApp.onCreate()`, unit-тест логики.
- Вкладка `BottomNav`: точная геометрия пилюли (`BoxWithConstraints`, `tabWidth * selectedIndex`), стекло `Haze` 24dp, градиентный кант.
- `HomeScreen`: плитки Kill Switch/Туннель/DNS без «коробки в коробке», одна карточка телеметрии с впаянным спарклайном, полный маск IP, единая карточка сервера, `Туннель · Исключено: N`.
- Аккаунт: в шапке и в Меню — имя из Telegram и аватар (Coil + fallback-инициал), вместо чипа `PRO/FREE`.
- Ярлыки серверов: нумерация `#1…#N` для всех нод в группе (`uniqueDisplayName(occurrence, total)`), `Авто`-бейдж вместо двойной оранжевой рамки, ровная звезда, `(i)` в едином стеклянном стиле, правый fade чипов.
- `SpeedScreen`: `↓ Скачивание` вместо `Результат`, кнопка `←`, номера/роли, `—` при ошибке, честный джиттер (прогрев + RFC-дифф), параллельная отдача 3 потоками 256 КБ, «Отключить VPN и замерить» при активном VPN.
- `SubscriptionScreen`: вторая CTA — вторичная стеклянная кнопка, ссылка на политику — `https://arzhelper.tech/legal/privacy`.
- Производительность VPN: MTU 1380, `hev` таймауты/буферы, `domainStrategy AsIs` без AdBlock, `sniffing` только при AdBlock с `geoReady`, `XrayAssets` кэширует `.dat` в `filesDir`, `loglevel warning`, уведомление с throttle 3 с и паузой при выключенном экране, пинг-интервалы 6 с / 30 с.
- Локализация: RU/EN ресурсы, числа с запятой в RU.
- CI: `.github/workflows/android.yml`.
- Debug-only `MockPreviewActivity` для скриншотов состояний (в release отсутствует).

## APK

| Файл | ABI | Размер | SHA-256 |
|---|---|---:|---|
| `app-arm64-v8a-release.apk` | `arm64-v8a` | 45 067 523 Б | `8ac41da09fa24b6878b08b5a235d365e632b448866cd27d76180478c2002cfcb` |
| `app-armeabi-v7a-release.apk` | `armeabi-v7a` | 44 248 331 Б | `b33f0031595efb6d7c00a6d3a591ba7e55625d425a08282dc1e170c2879702a5` |
| `app-universal-release.apk` | `arm64-v8a`, `armeabi-v7a` | 151 118 822 Б | `90aa4fac6217968fbec45ca60ad19043e1c8e34885339ddfb19169f03dce3606` |

Для установки на arm64-устройства использовать `app-arm64-v8a-release.apk`.

Подпись: `CN=Jopes VPN, O=Jopes VPN, C=RU`
SHA-256 сертификата: `0273ddfc883a35f5e2183e65f540d06528f2df43c501a799cf2b4683e96dc204`

## Примечания

- Проверено автоматически: unit-тесты (13 + 5 + 13), lintDebug/lintRelease 0 ошибок, сборка APK, валидация Xray JSON, скриншоты состояний на эмуляторе x86_64 (mock state).
- Не проверено на реальном ARM-устройстве: живое подключение по 5 протоколам и обоим серверам, полоса/лаги на LTE, обновление поверх beta.1/beta.2.
- Тег релиза: `android-20003-0.2.0-beta.3`.
