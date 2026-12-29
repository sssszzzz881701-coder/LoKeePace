package com.lokeepace.app.data

import com.lokeepace.app.model.FaqItem
import com.lokeepace.app.model.IntervalBlock
import com.lokeepace.app.model.WalkPreset

object HomeContentCatalog {
    val walkingPresets: List<WalkPreset> = listOf(
        WalkPreset(
            id = "pomo_25",
            title = "Под столом: Pomodoro 25",
            subtitle = "Спокойный рабочий шаг 2.5 → 3.2 км/ч",
            totalMinutes = 25,
            estimatedSteps = 2300,
            blocks = listOf(
                IntervalBlock("Втягивание", 300, 2.5),
                IntervalBlock("Фокус-шаг", 900, 3.0),
                IntervalBlock("Бодрый финиш", 300, 3.2)
            )
        ),
        WalkPreset(
            id = "extra_10",
            title = "Extra Steps · 10 мин",
            subtitle = "Быстрый добор ~1000 шагов · 4.0 км/ч",
            totalMinutes = 10,
            estimatedSteps = 1050,
            blocks = listOf(
                IntervalBlock("Разгон", 120, 3.2),
                IntervalBlock("Основной шаг", 420, 4.2),
                IntervalBlock("Заминка", 60, 2.5)
            )
        ),
        WalkPreset(
            id = "extra_15",
            title = "Extra Steps · 15 мин",
            subtitle = "Около ~1550 шагов · 4.2 км/ч",
            totalMinutes = 15,
            estimatedSteps = 1550,
            blocks = listOf(
                IntervalBlock("Разминка", 180, 3.2),
                IntervalBlock("Ровный ритм", 600, 4.4),
                IntervalBlock("Заминка", 120, 2.8)
            )
        ),
        WalkPreset(
            id = "fatburn_30",
            title = "Жиросжигающая волна",
            subtitle = "Смена 4.0 ↔ 5.5 км/ч · 30 мин",
            totalMinutes = 30,
            estimatedSteps = 3400,
            blocks = listOf(
                IntervalBlock("Разминка", 300, 3.5),
                IntervalBlock("Волна 1", 300, 5.2),
                IntervalBlock("Отдых 1", 180, 4.0),
                IntervalBlock("Волна 2", 300, 5.5),
                IntervalBlock("Отдых 2", 180, 4.0),
                IntervalBlock("Волна 3", 300, 5.5),
                IntervalBlock("Заминка", 240, 3.2)
            )
        ),
        WalkPreset(
            id = "after_lunch_15",
            title = "После обеда · 15 мин",
            subtitle = "Мягкий шаг для бодрости · 3.2 км/ч",
            totalMinutes = 15,
            estimatedSteps = 1350,
            blocks = listOf(
                IntervalBlock("Мягкий старт", 180, 2.5),
                IntervalBlock("Комфорт", 600, 3.4),
                IntervalBlock("Плавный финиш", 120, 2.4)
            )
        ),
        WalkPreset(
            id = "morning_20",
            title = "Бодрое утро · 20 мин",
            subtitle = "Плавный рост 3.5 → 5.0 км/ч",
            totalMinutes = 20,
            estimatedSteps = 2150,
            blocks = listOf(
                IntervalBlock("Пробуждение", 240, 3.2),
                IntervalBlock("Разгон", 360, 4.2),
                IntervalBlock("Тонус", 420, 5.0),
                IntervalBlock("Заминка", 180, 3.0)
            )
        ),
        WalkPreset(
            id = "antistress_15",
            title = "Антистресс · 15 мин",
            subtitle = "Неторопливый ритм 2.2–3.0 км/ч",
            totalMinutes = 15,
            estimatedSteps = 1200,
            blocks = listOf(
                IntervalBlock("Ровное дыхание", 300, 2.2),
                IntervalBlock("Свободный шаг", 480, 2.8),
                IntervalBlock("Выдох", 120, 2.0)
            )
        ),
        WalkPreset(
            id = "power_walk_25",
            title = "Силовая ходьба · 25 мин",
            subtitle = "Интенсивная панель 5.0–6.0 км/ч",
            totalMinutes = 25,
            estimatedSteps = 3100,
            blocks = listOf(
                IntervalBlock("Разминка", 240, 4.0),
                IntervalBlock("Темп", 600, 5.4),
                IntervalBlock("Пик панели", 420, 6.0),
                IntervalBlock("Заминка", 240, 3.5)
            )
        )
    )

    val faqItems: List<FaqItem> = listOf(
        FaqItem(
            id = "lube",
            category = "Уход за RFX T340F",
            title = "Когда смазывать полотно?",
            body = "Используй только 100% силиконовую смазку (~10 мл под обе стороны полотна). Ориентир: при нагрузке до 3 ч/нед — раз в 5 месяцев; 4–7 ч/нед — раз в 2 месяца; свыше 7 ч/нед — каждый месяц. Нельзя применять WD-40 и машинное масло. После нанесения дай полотну поработать 2–3 мин на 1.5–2 км/ч."
        ),
        FaqItem(
            id = "center",
            category = "Уход за RFX T340F",
            title = "Как отцентрировать полотно?",
            body = "Включи минимальную скорость (2–3 км/ч) и посмотри, уходит ли полотно вбок. Регулируй задние натяжные винты шестигранником по 1/4 оборота за раз, дожидаясь стабилизации после каждого шага."
        ),
        FaqItem(
            id = "static",
            category = "Уход за RFX T340F",
            title = "Почему бьёт статикой зимой?",
            body = "Причина — сухой воздух при отоплении (<35–40% влажности), синтетическая одежда и пыль под полотном. Помогают увлажнитель в комнате, регулярная протирка рамы и натуральные носки."
        ),
        FaqItem(
            id = "health_connect",
            category = "Health Connect",
            title = "Как работают запись и чтение?",
            body = "Демо-тренировки в LoKeePace НИКОГДА не записываются в Health Connect. Реальные тренировки пишутся только если включён тумблер «Запись в Health Connect» в Настройках и выданы права. Права чтения (READ_*) нужны для отображения сводной статистики без дублирования."
        ),
        FaqItem(
            id = "fluid_cloud",
            category = "OnePlus / ColorOS",
            title = "Как включить Живые оповещения (Fluid Cloud)?",
            body = "Настройки → Уведомления и быстрые настройки → Живые оповещения → LoKeePace → Вкл. Стороннее приложение не может включить этот тумблер само по правилам Android 16–17. Если активна запись экрана, она может временно занимать слот капсулы."
        ),
        FaqItem(
            id = "ble_tips",
            category = "Bluetooth и часы",
            title = "Дорожка не находится или не отвечает?",
            body = "Закрой и выгрузи родной FitShow из недавних — дорожка держит только одно BLE-соединение. Для пульса на OnePlus Watch 4 включи трансляцию пульса (работает по стандартному BLE 0x180D). Если нужны логи, включи «BLE Packet Logger» в Настройках, затем в меню логов нажми «Сохранить в Download»."
        )
    )
}
