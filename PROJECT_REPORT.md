# Отчёт по проекту: MafiaGame (Мобильное приложение «Мафия»)

---

## 1. Назначение и концепция игры

**MafiaGame** — это атмосферная многопользовательская настольная игра «Мафия» для платформы Android, разработанная на чистом **Kotlin** с использованием **XML Layouts (ViewBinding)** и **Firebase Realtime Database** для синхронизации в реальном времени.

### Игровой процесс и фазы:
1. **Сбор игроков (Лобби)**: Создание закрытого стола с кодом комнаты или подключение по коду. Автоматический подбор ботов («до 5 игроков (Debug)») или быстрое добавление участников из сообщества.
2. **Распределение ролей**: Случайное распределение ролей среди участников (Дон Мафии, Мафия, Комиссар, Доктор, Мирные жители) с учётом количества игроков.
3. **Вручение роли (`RoleRevealActivity`)**: Персональный экран для каждого игрока с показом его роли, команды и задач, завершающийся кнопкой **«ИГРАТЬ»**.
4. **Ночная фаза**: Мафия выбирает цель для устранения, Комиссар проверяет игрока на принадлежность к синдикату, Доктор выбирает цель для защиты.
5. **Дневной суд и голосование**: Открытое обсуждение и голосование участников в реальном времени с выбором кандидата на исключение.
6. **Хроника стола (`tvChronicleLog`)**: Публичная лента ключевых событий партии (*«Наступила Ночь 1...»*, *«Этой ночью мафия устранила игрока...»*).
7. **Условия победы и финал**: Победа Мирных жителей, победа Синдиката Мафии или Ничья (с учётом лимита в 15 раундов), автоматический пересчет статистики и показ итогового экрана с раскрытием ролей всех участников стола.

### Визуальный стиль («Нуар + Нюансное золото»):
- **Основной фон**: `#0E0F12` (глубокий обсидиан).
- **Карточки и поверхности**: `#17191F`.
- **Акценты**: Золото (`#E5B94C` / `@color/mafia_gold`) и бордовый (`#721C26`).
- **Типографика**: Единый стандарт беззасечкового шрифта (Material 3 Sans-Serif).

---

## 2. Архитектура и основные компоненты

Проект построен по модульно-репозиторной архитектуре с использованием шаблона **MVVM / Repository**:

- **Базовый класс (`BaseActivity.kt`)**: Управляет включением `edgeToEdge()` и безопасными отступами системных панелей через `applySymmetricInsets(...)`.
- **Экраны (`Activity`)**:
  - `SplashActivity` / `RegistrationActivity`: Вход, регистрация и ввод никнейма.
  - `MainActivity`: Главное меню, боковая панель навигации, создание/подключение к комнатам и лобби ожидания со списком участников (`LobbyPlayersAdapter`).
  - `RoleRevealActivity`: Экран ознакомления с выданной ролью.
  - `GameActivity`: Основной игровой процесс, смена фаз, хроника, интеграция голосования и экран завершения матча.
  - `ProfileActivity`: Профиль игрока, статистика и анимированный график эффективности (`StatsChartView`).
  - `ClubsActivity` / `ClubDetailsActivity`: Управление клубами и сообществами.
  - `FriendsActivity`: Список друзей и приглашения за стол.
  - `RulesActivity` / `AboutActivity` / `NotificationsActivity`: Правила, справочники и уведомления.
- **Репозитории (`Data / Repository`)**:
  - `GameRepository`: Синхронизация комнат, игроков, фаз, голосования и ночных ходов через Firebase RTDB.
  - `ProfileRepository`: Сохранение профиля, начисление монет и фиксация результатов матчей в `SharedPreferences`.
  - `ClubsRepository`: Управление клубами и составом участников.
- **Игровая логика (`MafiaGameLogic.kt`)**:
  - Алгоритмы распределения ролей, процессинга ночных ходов, автоназначения целей ботов и проверки условий победы.

---

## 3. Актуальные фрагменты кода

### Логика ночного хода и процессинга в `MafiaGameLogic.kt`:
```kotlin
object MafiaGameLogic {
    fun processNight(playersMap: Map<String, Player>): NightResult {
        val withBotsAssigned = autoAssignBotNightTargets(playersMap)

        val mafiaActor = withBotsAssigned.values.lastOrNull { it.isAlive && (it.role == "DON" || it.role == "MAFIA") && it.nightTargetUid != null }
        val mafiaShotUid = mafiaActor?.nightTargetUid

        val doctorActor = withBotsAssigned.values.lastOrNull { it.isAlive && it.role == "DOCTOR" && it.nightTargetUid != null }
        val doctorHealUid = doctorActor?.nightTargetUid

        val detectiveCheckUid = withBotsAssigned.values
            .lastOrNull { it.isAlive && it.role == "DETECTIVE" && it.nightTargetUid != null }
            ?.nightTargetUid

        val updated = HashMap(withBotsAssigned)
        var summary = "Ночь прошла спокойно: потерь нет."

        if (mafiaShotUid != null && updated.containsKey(mafiaShotUid)) {
            val target = updated[mafiaShotUid]!!
            if (target.isAlive) {
                if (mafiaShotUid == doctorHealUid) {
                    summary = "Мафия совершила нападение на игрока ${target.name}, но Доктор вовремя спас его!"
                } else {
                    val victimRole = roleTitle(target.role)
                    updated[mafiaShotUid] = target.copy(isAlive = false)
                    summary = "Этой ночью мафия устранила игрока ${target.name} ($victimRole)."
                }
            }
        }

        val detectiveNote = if (detectiveCheckUid != null) {
            val checkedPlayer = updated[detectiveCheckUid]
            val checkedName = checkedPlayer?.name ?: "Игрок"
            val isMafia = checkedPlayer?.team == "MAFIA"
            "\nПроверка комиссара: $checkedName — ${if (isMafia) "принадлежит к Мафии" else "честный гражданин"}."
        } else {
            ""
        }

        val finalPlayers = updated.mapValues { (_, p) -> p.copy(nightTargetUid = null) }
        return NightResult(updatedPlayers = finalPlayers, summary = summary + detectiveNote)
    }
}
```

### Анимированный график эффективности в `StatsChartView.kt`:
```kotlin
class StatsChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {
    private var bars: List<ChartBarData> = emptyList()
    private var animatedValues: FloatArray = floatArrayOf()
    private var animator: ValueAnimator? = null

    fun setBars(newBars: List<ChartBarData>) {
        animator?.cancel()
        val startValues = if (animatedValues.size == newBars.size) animatedValues.clone() else FloatArray(newBars.size) { 0f }
        bars = newBars
        animatedValues = FloatArray(newBars.size) { 0f }

        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 750
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { anim ->
                val fraction = anim.animatedValue as Float
                for (i in newBars.indices) {
                    val target = newBars[i].percent.coerceIn(0f, 100f)
                    val start = startValues.getOrNull(i) ?: 0f
                    animatedValues[i] = start + (target - start) * fraction
                }
                invalidate()
            }
            start()
        }
    }
}
```

---

## 4. Что реализовано и проверено

1. **Многопользовательское лобби и боты**:
   - Создание комнат с настраиваемым лимитом игроков (6, 8, 12).
   - Автозаполнение ботами с уникальными именами мафии (Дон Корлеоне, Аль Капоне, Лаки Лучано и др.) и слотами.
   - Список участников с отображением аватарок, слотов и статусов в реальном времени.
2. **Игровой цикл и фазы**:
   - Экран выдачи ролей (`RoleRevealActivity`) с кнопкой **«ИГРАТЬ»**.
   - Ночные ходы (Мафия, Комиссар, Доктор) и дневное голосование в реальном времени через диалоговое окно Городского Совета.
   - Ограничение в 15 раундов и автоматическая развязка финала.
   - Лента хроники стола (`tvChronicleLog`).
3. **Экран результатов и профиль**:
   - Итоговый оверлей с раскрытием ролей всех участников стола и определением победителя (Мирные жители / Синдикат Мафии).
   - Профиль игрока с независимыми общими счётчиками статистики и фильтрацией графика эффективности по ролям.
4. **Сборка и стабильность**:
   - Проект успешно собирается (`app:assembleDebug`) без ошибок компиляции и предупреждений.
