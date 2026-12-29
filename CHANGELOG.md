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
