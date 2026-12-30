## 0.4.0 (0650-3012) — versionCode 9
### Настоящая локальная нейросеть Stable Audio 3 Small Music (LiteRT 2.5.0)
- **Полное удаление 8-битного синтезатора (`OPEN-003`)**: файл `ProceduralMusicEngine.kt` удалён безвозвратно. Введён чистый интерфейс `LocalMusicEngine.kt` и маппер темпа/промптов `MusicTempoMapper.kt`.
- **Нейросетевой движок `StableAudio3Engine.kt` на Google LiteRT 2.5.0 (`litert-ynnpack:2.5.0`)**: 3-стадийный локальный пайплайн (`T5Gemma fp16` → `SA3 Small Music DiT w8a8`, 8 шагов pingpong rectified flow → тайловый декодер `SAME-S dec_w8a8` с `TRIM=16`), студийное стерео `44.1 кГц` WAV, плоский профиль RAM (~0.8 ГБ), предгенерация следующего трека в фоне и плавный Audio Ducking под голос тренера (25 мс вниз / 220 мс вверх).
- **Чистый Kotlin-токенизатор (`SentencePieceBpeTokenizer.kt`)**: встроенный protobuf-парсер `ModelProto` + BPE merge + `<0xXX>` byte fallback без C++/NDK, чтобы гарантировать быструю и стабильную облачную сборку в StarForge Air (`arm64-v8a`).
- **Умный менеджер загрузки весов (`ModelDownloadManager.kt`)**: скачивание 4 пиннованных файлов (`1,201,501,987` Б ≈ `1.12 ГБ`) с Hugging Face только по Wi-Fi (`NET_CAPABILITY_NOT_METERED`), проверка свободного места `StatFs` (+250 МБ запаса), докачка по `HTTP Range` и атомарное сохранение `.part` → целевой файл.
- **Обновлённый OLED Liquid Glass UI (`MusicCoachPill.kt`, `MusicCoachSheet.kt`)**: честные статусы загрузки/генерации, детерминированный прогресс-бар в МБ и скорости, кнопки «Скачать по Wi-Fi», «Пауза / Продолжить», «Сгенерировать трек», «Удалить 1.12 ГБ» и атрибуция `Powered by Stability AI`.
- **Права и ProGuard**: в `AndroidManifest.xml` добавлены `INTERNET` и `ACCESS_NETWORK_STATE`; в `proguard-rules.pro` добавлено сохранение `com.google.ai.edge.litert.**`.

## 0.3.0 (0205-3012) — versionCode 8
### Музыка + Голосовой тренер-наблюдатель (интерактивный шаблон)
- **Процедурный адаптивный синтезатор (`ProceduralMusicEngine.kt`)**: чистый `AudioTrack` без внешних зависимостей, 4 жанра (`Рок`, `Хард-рок`, `Поп`, `Drum & Bass`), переключатель вокальной мелодии / инструментала, плавная смена BPM по скорости дорожки без искажения тональности и реакция слоёв на зону пульса.
- **Голосовой тренер-наблюдатель (`CoachVoiceEngine.kt`)**: встроенный русский TTS (`ru-RU`) с выбором мягкого женского или мужского голоса, плавным приглушением музыки (**Audio Ducking** 1.0 → 0.24 + системный `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`), безопасными правилами подсказок (высокий пульс с удержанием 15 с, скачок скорости, вехи 1 км / 5 мин / половина цели, похвала за ровный темп, аварийная остановка) и кнопкой «Проверить голос и приглушение музыки».
- **Нативный OLED Liquid Glass UI (`MusicCoachPill.kt`, `MusicCoachSheet.kt`)**: стеклянная пилюля на главном экране и в полноэкранном пульте, оживлены плитки Библиотеки «Музыка» и «С тренером», локальная карта вкусов по лайкам/дизлайкам и заготовка тумблера ночной генерации на зарядке (под ACE-Step 1.5).
- **Android 15–17 совместимость**: в `AndroidManifest.xml` добавлен `FOREGROUND_SERVICE_MEDIA_PLAYBACK` и тип `mediaPlayback` у `WorkoutForegroundService`.

## 0.2.2 (2007-2912) — versionCode 7
### Блок 1 — Критичные исправления и возвращённые функции
- Исправлен сброс скорости в `1.0 км/ч` при нажатии `+`/`−` на обоих пультах (`TOP_THIRD_DOCK` и `FULLSCREEN_HUD`): `MainActivity.onChangeSpeed` переведён на `WorkoutForegroundService.adjustTargetSpeed(delta)`.
- В `LiveWorkoutHudCard` лимит скорости привязан к `state.speedMode.maxKmh`.
- `WorkoutForegroundService.setTargetSpeed` отправляет BLE-команду только в фазе `RUNNING`; `TreadmillBleController.sendTargetSpeed` блокируется при `safetyKeyTripped`.
- Передача реального `EXTRA_TARGET_MIN` из `GoalWorkoutSheet`, `WalkingPresetsSheet`, `CustomIntervalSheet` и `PlansScreen`.
- Восстановлен `CustomIntervalSheet` (с сохранением/удалением пресетов в `LocalWorkoutDb`) и подключён к кнопке «Своя».
- Возвращены в `SettingsDialog` тумблеры «Запись в Health Connect», «BLE Packet Logger (.jsonl.gz)», выбор `Панель 1–6 / Бег 1–14` и диплинк уведомлений Fluid Cloud.
- В `BleConnectionDialog` добавлены кнопки отключения дорожки и часов; в `CrashLogsDialog` — асинхронное чтение и бейдж «Свежий».
- В `HealthConnectManager` классификация тренировки и `SpeedRecord` используют `avgSpeedKmh` вместо конечной скорости заминки.
- В `TreadmillBleController` добавлены скан-фильтры `0xFFE0`/`0xAE00`, сброс `gattOpInFlight` при обрыве, и исправлен bounds check Expended Energy (`offset + 5`).

### Блок 2 — Честные данные и интерактив
- `StatsScreen`: реальная недельная статистика `LocalWorkoutDb.getCurrentWeekPoints()`, интерактивный выбор дня тапом, реальный `dailyKcalGoal` в кольцах и графике, убран хардкод `2433` в `NutritionCard`.
- `PlansScreen`: возвращён запуск программ `onStartBlocks`, убран фейковый прогресс `12/28`.
- `ChallengesScreen`: рабочая фильтрация по сегментам (`Все вызовы` / `Пройденные` / `Командные`).
- `TopHeaderBar`: подключены `showDeviceStatus` и `linkHealthColor`; обновлён KDoc в `CrashLogger.kt`.

### Блок 3 — Исправленные адаптивные иконки и `MotionLogos.kt`
- Все 3 адаптивные иконки переработаны строго внутри safe zone `66dp` с нативными `<aapt:attr>` градиентами и `strokeLineJoin="round"`:
  - `TRACK_PULSE`: опущена на `+3dp` для оптического центрирования, добавлена мятная точка пика.
  - `KINETIC_TRACK`: строго концентрические овалы (`3.3dp` равный зазор), настоящий **разомкнутый `<path>`** (без тёмной заплатки — идеально для `<monochrome>` API 33+), шевроны повёрнуты на `-38°` с чистым воздухом над внутренним овалом.
  - `RUNNER_PULSE`: передняя стопа приподнята над дугой полотна.
- Геометрия `LoKeeIconMark` в `MotionLogos.kt` синхронизирована с реальными launcher-иконками.

# История изменений LoKeePace

## v0.2.1 LoKeePace (1432-2912)
Полный возврат эталонного визуального дизайна **v0.1.3** с аккуратным встраиванием всех рабочих функций **v0.2.0** (ни одной визуальной регрессии!).

### Возвращённый дизайн v0.1.3 (1-в-1)
- **TopHeaderBar**: логотип `LoKeeIconMark` + вордмарк `LoKeePace`, обе стеклянные капсулы (`SurfaceGlassTop/Bottom`, `24.dp`, блик `0x45FFFFFF`), иконка `Watch` с точкой-индикатором и аватар с градиентом и online-точкой.
- **FloatingNavCapsule**: `64.dp`, `navigationBarsPadding()`, живая скользящая spring-пилюля (`animateDpAsState`), радиальное свечение `MintPill @ 0.32f` и яркий блик `0x55FFFFFF`.
- **MotionLogos**: оригинальная геометрия `TRACK_PULSE`, `KINETIC_TRACK`, `RUNNER_PULSE` (`drawWithCache`) и полноценный `LaunchSplashOverlay`.
- **WorkoutScreen**: `HeroQuickStartCard` `26.dp` с огоньком и радиальным свечением, градиентный прогресс-бар `10.dp` с halo, единый ряд кнопок (`56.dp` «Быстрый старт» с `PlayArrow` + `68×56.dp` «Цели» и «Своя»), разряженный капс `БИБЛИОТЕКА`, горизонтальные `BentoTile` `88.dp` со свечением и `.keepScreenOn()`.
- **PlansScreen**: заголовок «Планы тренировок» `28.sp ExtraBold`, `CircleShape`-чипсы с `luminousBorder`, карточки `22.dp` с градиентом, левые сквирклы `48.dp` со свечением, пилюли «Активен»/«Начать» и полоса прогресса `6.dp`.
- **ChallengesScreen**: заголовок сезона «Зима 2026», `AutoAwesome`, сегмент-контрол и обе атмосферные карточки вызовов с угловым свечением и `56.dp` сквирклами.
- **StatsScreen**: тройные светящиеся кольца активности `ActivityRingsCard` (`144.dp` с бликами на концах дуг), `RingMetricRow`, карточка `NutritionCard` (`Eco`), `WeeklyBarChartCard` с капсульными треками `#282A2E`, пунктирной линией цели, плавающим тултипом и встроенной капсулой-переключателем.
- **MainActivity и DialogsAndSheets**: `SystemBarStyle.dark(TRANSPARENT)`, `showBottomGlow` на `Stats`, `Crossfade(tween(200))`, `collectAsStateWithLifecycle()`, `startWorkoutSafe`, автоскан + сырой BLE-лог, превью `LoKeeIconMark` и предпросмотр splash в настройках.

### Встроенные функции v0.2.0
- Проверенный BLE (`FTMS 0x00 Request Control`, `WRITE_TYPE_DEFAULT`, сохранение `ftmsControlChar`, очередь GATT, `1–6` / `1–14 км/ч` без наклона, универсальный BLE HR `0x180D`/`0x2A37`, watchdog `2.5 с / 5 с`).
- Двухрежимный пульт (`TOP_THIRD_DOCK` и `FULLSCREEN_HUD`) в едином OLED-стиле `v0.1.3`.
- Портретная фиксация везде, кроме `FULLSCREEN_HUD`; `rememberSaveable` splash (не перезапускается при повороте).
- Отложенная безопасная смена иконки в `onStop()` (ColorOS fix).
- `LocalWorkoutDb` (`SQLiteOpenHelper`) + `Zero-Write Guard` для DEMO в Health Connect + экспорт логов в `Download/LoKeePace/` (`DD.MM_HH-MM_v0.2.1_<type>.log`).
- Реальные диалоги `GoalWorkoutSheet`, `WalkingPresetsSheet` (8 программ `1–6 км/ч`) и `TipsFaqSheet` (6 статей FAQ + счётчик смазки полотна RFX T340F).
- Честные счётчики на плитках Библиотеки и `softWrap = false` на кнопках, плюс WCAG AA dark ink.
- Обновлён `media_descriptions.md` на Google Диске (добавлены `34998.mp4` и `35017.mp4`).
