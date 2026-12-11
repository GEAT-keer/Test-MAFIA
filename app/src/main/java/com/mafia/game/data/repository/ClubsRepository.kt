package com.mafia.game.data.repository

import java.util.Locale
import kotlin.math.ceil
import kotlin.random.Random

data class ScheduledGameEvent(
    val id: String,
    val clubCode: String,
    val clubName: String,
    val dateText: String,
    val timeText: String,
    val note: String
)

data class MafiaClub(
    val code: String,
    val name: String,
    val motto: String,
    val emblemTitle: String,
    val vibeTitle: String,
    val maxMembers: Int,
    val currentMembers: Int,
    val autoSplitTables: Boolean,
    val preferredTableSize: Int,
    val isOwner: Boolean,
    val scheduledEvent: ScheduledGameEvent? = null
)

data class ClubNotification(
    val id: String,
    val title: String,
    val body: String,
    val timestampLabel: String
)

data class ClubMember(
    val name: String,
    val tag: String,
    val isHead: Boolean,
    val isOnline: Boolean,
    val rating: Int,
    val winrate: Int
)

object ClubsRepository {

    private val clubs = mutableListOf<MafiaClub>()

    private val notifications = mutableListOf(
        ClubNotification(
            id = "n1",
            title = "Синдикат Тёмных Улиц",
            body = "Добро пожаловать в раздел сообществ. Создайте свой клуб или присоединитесь по коду.",
            timestampLabel = "Система"
        )
    )

    private var activeClubCode: String? = null

    fun getClubs(): List<MafiaClub> = clubs.toList()

    fun getActiveClub(): MafiaClub? =
        clubs.firstOrNull { it.code == activeClubCode }

    fun setActiveClub(code: String) {
        if (clubs.any { it.code == code }) {
            activeClubCode = code
        }
    }

    fun leaveActiveClub() {
        val active = getActiveClub()
        if (active != null) {
            clubs.remove(active)
            activeClubCode = null
            addNotification(
                title = "Выход из сообщества",
                body = "Вы покинули клуб «${active.name}» и освободили слот."
            )
        }
    }

    fun getNotifications(): List<ClubNotification> = notifications.toList()

    fun addNotification(title: String, body: String, timestampLabel: String = "Только что") {
        notifications.add(
            0,
            ClubNotification(
                id = "n_${System.currentTimeMillis()}_${Random.nextInt(100, 999)}",
                title = title,
                body = body,
                timestampLabel = timestampLabel
            )
        )
    }

    fun getClubMembers(club: MafiaClub): List<ClubMember> {
        val names = listOf("Ильхам", "Алексей", "Максим", "Елена", "Дмитрий", "София", "Артур", "Виктор", "Ольга", "Тимур", "Иван", "Анна", "Сергей", "Кристина", "Павел", "Марина", "Денис", "Юлия", "Роман", "Екатерина")
        val tags = listOf("39F8CE", "7A4K9X", "1B2C3D", "99F1A2", "88E4B1", "55C3D2", "77A1F9", "44B2E8", "33D9C4", "22E8B5", "11F7A6", "66C8D3", "55B9E4", "44A2F1", "33F3C2", "22C1D4", "11B5E6", "99A9F8", "88D2C3", "77E4B5")
        val list = mutableListOf<ClubMember>()
        for (i in 0 until club.currentMembers.coerceAtMost(names.size)) {
            list.add(
                ClubMember(
                    name = names[i],
                    tag = "#${tags[i]}",
                    isHead = (i == 0),
                    isOnline = (i % 2 == 0 || i == 0),
                    rating = 1200 + (19 - i) * 35,
                    winrate = 50 + (i * 7) % 30
                )
            )
        }
        return list
    }

    fun createClub(
        name: String,
        motto: String,
        emblemTitle: String,
        vibeTitle: String,
        maxMembers: Int,
        autoSplitTables: Boolean,
        preferredTableSize: Int
    ): Result<MafiaClub> {
        if (getActiveClub() != null) {
            return Result.failure(IllegalStateException("Вы уже состоите в сообществе. Покиньте текущий клуб перед созданием нового."))
        }

        val cleanName = name.trim()
        if (cleanName.length < 3) {
            return Result.failure(IllegalArgumentException("Название клуба — минимум 3 символа"))
        }
        val clampedCap = maxMembers.coerceIn(6, 30)
        val code = generateUniqueCode()

        val club = MafiaClub(
            code = code,
            name = cleanName,
            motto = motto.trim().ifBlank { "Закрытый круг игроков в Мафию." },
            emblemTitle = emblemTitle,
            vibeTitle = vibeTitle,
            maxMembers = clampedCap,
            currentMembers = 1,
            autoSplitTables = autoSplitTables,
            preferredTableSize = preferredTableSize,
            isOwner = true
        )

        clubs.add(0, club)
        activeClubCode = club.code

        addNotification(
            title = "Создан клуб «${club.name}»",
            body = "Код приглашения: ${club.code} · Лимит: ${club.maxMembers} чел. · Стиль: ${club.vibeTitle}"
        )

        return Result.success(club)
    }

    fun joinClubByCode(rawCode: String): Result<MafiaClub> {
        if (getActiveClub() != null) {
            return Result.failure(IllegalStateException("Вы уже состоите в сообществе. Покиньте текущий клуб перед вступлением в новый."))
        }

        val normalized = rawCode.trim().uppercase(Locale.ROOT)
        if (normalized.length < 4) {
            return Result.failure(IllegalArgumentException("Введите код сообщества"))
        }

        val existingIndex = clubs.indexOfFirst { it.code.equals(normalized, ignoreCase = true) }
        if (existingIndex >= 0) {
            val current = clubs[existingIndex]
            if (current.currentMembers >= current.maxMembers) {
                return Result.failure(
                    IllegalStateException("В клубе «${current.name}» достигнут лимит (${current.maxMembers} чел.)")
                )
            }
            val updated = current.copy(currentMembers = current.currentMembers + 1)
            clubs[existingIndex] = updated
            activeClubCode = updated.code
            addNotification(
                title = "Вступление в «${updated.name}»",
                body = "Вы присоединились к сообществу (${updated.currentMembers}/${updated.maxMembers} участников)."
            )
            return Result.success(updated)
        }

        val formattedCode = if (normalized.startsWith("CLUB-")) normalized else "CLUB-${normalized.take(6)}"
        val joinedClub = MafiaClub(
            code = formattedCode,
            name = "Клуб $formattedCode",
            motto = "Присоединение по коду приглашения.",
            emblemTitle = "Знак Синдиката",
            vibeTitle = "Вечерний сбор",
            maxMembers = 30,
            currentMembers = 5,
            autoSplitTables = true,
            preferredTableSize = 12,
            isOwner = false
        )
        clubs.add(0, joinedClub)
        activeClubCode = joinedClub.code
        addNotification(
            title = "Новый клуб · ${joinedClub.name}",
            body = "Вы вошли по коду ${joinedClub.code}."
        )
        return Result.success(joinedClub)
    }

    fun scheduleGameEvent(
        clubCode: String,
        dateText: String,
        timeText: String,
        note: String
    ): Result<MafiaClub> {
        val index = clubs.indexOfFirst { it.code == clubCode }
        if (index < 0) {
            return Result.failure(IllegalStateException("Сообщество не найдено"))
        }
        val club = clubs[index]
        val event = ScheduledGameEvent(
            id = "evt_${System.currentTimeMillis()}",
            clubCode = club.code,
            clubName = club.name,
            dateText = dateText,
            timeText = timeText,
            note = note.trim().ifBlank { "Общий сбор за столами" }
        )
        val updated = club.copy(scheduledEvent = event)
        clubs[index] = updated

        addNotification(
            title = "Игра в «${club.name}» · $dateText в $timeText",
            body = "${event.note} (${tablesSummary(updated)})"
        )

        return Result.success(updated)
    }

    fun tablesSummary(club: MafiaClub): String {
        val seatSize = club.preferredTableSize.coerceIn(6, 12)
        val tablesCount = ceil(club.currentMembers.toDouble() / seatSize.toDouble()).toInt().coerceAtLeast(1)
        return if (club.autoSplitTables) {
            "Авто-разбивка: ~$tablesCount стол(а) по $seatSize мест"
        } else {
            "Ручной выбор столов (${club.currentMembers}/${club.maxMembers} чел.)"
        }
    }

    private fun generateUniqueCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        while (true) {
            val part = (1..4).map { chars[Random.nextInt(chars.length)] }.joinToString("")
            val candidate = "CLUB-$part"
            if (clubs.none { it.code == candidate }) return candidate
        }
    }
}
