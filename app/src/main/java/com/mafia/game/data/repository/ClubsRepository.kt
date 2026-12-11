package com.mafia.game.data.repository

import android.content.Context
import android.provider.Settings
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener
import java.util.Locale
import kotlin.math.ceil
import kotlin.random.Random

data class ScheduledGameEvent(
    val id: String = "",
    val clubCode: String = "",
    val clubName: String = "",
    val dateText: String = "",
    val timeText: String = "",
    val note: String = ""
)

data class MafiaClub(
    val code: String = "",
    val name: String = "",
    val motto: String = "",
    val emblemTitle: String = "",
    val vibeTitle: String = "",
    val maxMembers: Int = 30,
    val currentMembers: Int = 0,
    val autoSplitTables: Boolean = true,
    val preferredTableSize: Int = 12,
    val ownerUid: String = "",
    val isOwner: Boolean = false,
    val scheduledEvent: ScheduledGameEvent? = null,
    val members: Map<String, ClubMember> = emptyMap()
)

data class ClubNotification(
    val id: String,
    val title: String,
    val body: String,
    val timestampLabel: String
)

data class ClubMember(
    val uid: String = "",
    val name: String = "",
    val tag: String = "",
    val isHead: Boolean = false,
    val isOnline: Boolean = true,
    val rating: Int = 1200,
    val winrate: Int = 50,
    val joinedAt: Long = 0L
)

object ClubsRepository {

    private const val PREFS_CLUBS = "mafia_clubs_prefs"
    private const val KEY_ACTIVE_CLUB_CODE = "active_club_code"
    private const val FIREBASE_DB_URL =
        "https://mafiagame-18600-default-rtdb.asia-southeast1.firebasedatabase.app/"

    private val database: FirebaseDatabase by lazy {
        try {
            FirebaseDatabase.getInstance(FIREBASE_DB_URL)
        } catch (_: Exception) {
            FirebaseDatabase.getInstance()
        }
    }

    private fun clubsRef(): DatabaseReference = database.getReference("clubs")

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

    fun resolvePlayerUid(context: Context): String {
        val deviceId = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID
        ).orEmpty().ifBlank { "guest_device" }
        return "local_$deviceId"
    }

    fun buildPlayerTag(uid: String, nickname: String): String {
        val seed = uid.ifBlank { nickname.ifBlank { "PLAYER" } }
        val code = seed.hashCode()
            .toUInt()
            .toString(36)
            .uppercase(Locale.ROOT)
            .take(6)
            .padEnd(6, '0')
        return "#$code"
    }

    fun buildCurrentMember(context: Context, isHead: Boolean, isOnline: Boolean = true): ClubMember {
        val profile = ProfileRepository.loadProfile(context)
        val uid = resolvePlayerUid(context)
        val nick = profile.nickname.trim().ifBlank { "Игрок" }
        val totalGames = (profile.wins + profile.losses + profile.draws).coerceAtLeast(0)
        val winrate = if (totalGames == 0) 0 else ((profile.wins.toFloat() / totalGames.toFloat()) * 100f).toInt()
        val rating = (1200 + profile.wins * 35 - profile.losses * 15 + profile.draws * 10).coerceAtLeast(800)

        return ClubMember(
            uid = uid,
            name = nick,
            tag = buildPlayerTag(uid, nick),
            isHead = isHead,
            isOnline = isOnline,
            rating = rating,
            winrate = winrate,
            joinedAt = System.currentTimeMillis()
        )
    }

    fun persistActiveClubCode(context: Context, code: String?) {
        val normalized = code?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
        activeClubCode = normalized
        context.getSharedPreferences(PREFS_CLUBS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_CLUB_CODE, normalized)
            .apply()
    }

    fun getSavedActiveClubCode(context: Context): String? {
        if (!activeClubCode.isNullOrBlank()) return activeClubCode
        val saved = context.getSharedPreferences(PREFS_CLUBS, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_CLUB_CODE, null)
            ?.trim()
            ?.uppercase(Locale.ROOT)
            ?.takeIf { it.isNotBlank() }
        activeClubCode = saved
        return saved
    }

    fun getClubs(): List<MafiaClub> = clubs.toList()

    fun getActiveClub(): MafiaClub? {
        val code = activeClubCode ?: return null
        return clubs.firstOrNull { it.code.equals(code, ignoreCase = true) }
    }

    fun getActiveClub(context: Context): MafiaClub? {
        val code = getSavedActiveClubCode(context) ?: return null
        return clubs.firstOrNull { it.code.equals(code, ignoreCase = true) }
    }

    fun setActiveClub(code: String) {
        val normalized = code.trim().uppercase(Locale.ROOT)
        if (clubs.any { it.code.equals(normalized, ignoreCase = true) }) {
            activeClubCode = normalized
        }
    }

    fun leaveActiveClub(context: Context, onComplete: ((Result<Unit>) -> Unit)? = null) {
        val active = getActiveClub(context) ?: getActiveClub()
        val codeToLeave = active?.code ?: getSavedActiveClubCode(context)
        if (codeToLeave.isNullOrBlank()) {
            persistActiveClubCode(context, null)
            onComplete?.invoke(Result.success(Unit))
            return
        }

        val normalizedCode = codeToLeave.trim().uppercase(Locale.ROOT)
        val uid = resolvePlayerUid(context)
        val clubName = active?.name ?: normalizedCode
        clubs.removeAll { it.code.equals(normalizedCode, ignoreCase = true) }
        persistActiveClubCode(context, null)
        addNotification(
            title = "Выход из сообщества",
            body = "Вы покинули клуб «$clubName» и освободили слот."
        )

        val clubRef = clubsRef().child(normalizedCode)
        clubRef.child("members").child(uid).removeValue()
        clubRef.child("members").get()
            .addOnSuccessListener { snap: DataSnapshot ->
                val remaining = snap.childrenCount.toInt()
                if (remaining <= 0) {
                    clubRef.removeValue()
                } else {
                    clubRef.child("currentMembers").setValue(remaining)
                }
                onComplete?.invoke(Result.success(Unit))
            }
            .addOnFailureListener { err: Exception ->
                onComplete?.invoke(Result.failure(err))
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
        return club.members.values
            .filter { it.name.isNotBlank() }
            .sortedBy { it.joinedAt }
    }

    fun observeClub(
        code: String,
        currentUid: String,
        onUpdate: (MafiaClub?) -> Unit,
        onError: (String) -> Unit
    ): ValueEventListener {
        val cleanCode = code.trim().uppercase(Locale.ROOT)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) {
                    onUpdate(null)
                    return
                }
                val parsed = parseClubSnapshot(snapshot, currentUid)
                if (parsed != null) {
                    val idx = clubs.indexOfFirst { it.code.equals(parsed.code, ignoreCase = true) }
                    if (idx >= 0) {
                        clubs[idx] = parsed
                    } else {
                        clubs.add(0, parsed)
                    }
                    activeClubCode = parsed.code
                }
                onUpdate(parsed)
            }

            override fun onCancelled(error: DatabaseError) {
                onError(error.message)
            }
        }
        clubsRef().child(cleanCode).addValueEventListener(listener)
        return listener
    }

    fun removeClubListener(code: String, listener: ValueEventListener) {
        clubsRef().child(code.trim().uppercase(Locale.ROOT)).removeEventListener(listener)
    }

    fun createClub(
        context: Context,
        name: String,
        motto: String,
        emblemTitle: String,
        vibeTitle: String,
        maxMembers: Int,
        autoSplitTables: Boolean,
        preferredTableSize: Int,
        onResult: (Result<MafiaClub>) -> Unit
    ) {
        val currentActive = getActiveClub(context) ?: getActiveClub()
        if (currentActive != null) {
            onResult(
                Result.failure(
                    IllegalStateException("Вы уже состоите в сообществе. Покиньте текущий клуб перед созданием нового.")
                )
            )
            return
        }

        val cleanName = name.trim()
        if (cleanName.length < 3) {
            onResult(Result.failure(IllegalArgumentException("Название клуба — минимум 3 символа")))
            return
        }

        val clampedCap = maxMembers.coerceIn(6, 30)
        val code = generateUniqueCode()
        val ownerMember = buildCurrentMember(context, isHead = true, isOnline = true)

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
            ownerUid = ownerMember.uid,
            isOwner = true,
            members = mapOf(ownerMember.uid to ownerMember)
        )

        val payload = mapOf(
            "code" to club.code,
            "name" to club.name,
            "motto" to club.motto,
            "emblemTitle" to club.emblemTitle,
            "vibeTitle" to club.vibeTitle,
            "maxMembers" to club.maxMembers,
            "currentMembers" to 1,
            "autoSplitTables" to club.autoSplitTables,
            "preferredTableSize" to club.preferredTableSize,
            "ownerUid" to ownerMember.uid,
            "members" to mapOf(
                ownerMember.uid to mapOf(
                    "uid" to ownerMember.uid,
                    "name" to ownerMember.name,
                    "tag" to ownerMember.tag,
                    "isHead" to true,
                    "isOnline" to true,
                    "rating" to ownerMember.rating,
                    "winrate" to ownerMember.winrate,
                    "joinedAt" to ownerMember.joinedAt
                )
            )
        )

        clubsRef().child(code).setValue(payload)
            .addOnSuccessListener { _: Void? ->
                clubs.removeAll { it.code.equals(club.code, ignoreCase = true) }
                clubs.add(0, club)
                persistActiveClubCode(context, club.code)
                addNotification(
                    title = "Создан клуб «${club.name}»",
                    body = "Код приглашения: ${club.code} · Лимит: ${club.maxMembers} чел. · Стиль: ${club.vibeTitle}"
                )
                onResult(Result.success(club))
            }
            .addOnFailureListener { err: Exception ->
                onResult(Result.failure(err))
            }
    }

    fun joinClubByCode(
        context: Context,
        rawCode: String,
        onResult: (Result<MafiaClub>) -> Unit
    ) {
        if (getActiveClub(context) != null || getActiveClub() != null) {
            onResult(
                Result.failure(
                    IllegalStateException("Вы уже состоите в сообществе. Покиньте текущий клуб перед вступлением в новый.")
                )
            )
            return
        }

        val normalized = rawCode.trim().uppercase(Locale.ROOT)
        if (normalized.length < 4) {
            onResult(Result.failure(IllegalArgumentException("Введите код сообщества")))
            return
        }

        val member = buildCurrentMember(context, isHead = false, isOnline = true)
        val clubRef = clubsRef().child(normalized)

        clubRef.runTransaction(object : Transaction.Handler {
            override fun doTransaction(currentData: MutableData): Transaction.Result {
                if (currentData.value == null) {
                    return Transaction.abort()
                }
                val maxCap = (currentData.child("maxMembers").getValue(Int::class.java) ?: 30).coerceIn(6, 30)
                val membersNode = currentData.child("members")
                val alreadyInside = membersNode.hasChild(member.uid)
                val currentCount = membersNode.childrenCount.toInt()

                if (!alreadyInside && currentCount >= maxCap) {
                    return Transaction.abort()
                }

                val memberMap = mapOf(
                    "uid" to member.uid,
                    "name" to member.name,
                    "tag" to member.tag,
                    "isHead" to (currentData.child("ownerUid").getValue(String::class.java) == member.uid),
                    "isOnline" to true,
                    "rating" to member.rating,
                    "winrate" to member.winrate,
                    "joinedAt" to member.joinedAt
                )
                membersNode.child(member.uid).value = memberMap
                val updatedCount = if (alreadyInside) currentCount else currentCount + 1
                currentData.child("currentMembers").value = updatedCount
                return Transaction.success(currentData)
            }

            override fun onComplete(
                error: DatabaseError?,
                committed: Boolean,
                currentData: DataSnapshot?
            ) {
                if (error != null) {
                    onResult(Result.failure(error.toException()))
                    return
                }
                if (!committed || currentData == null || !currentData.exists()) {
                    onResult(
                        Result.failure(
                            IllegalStateException("Клуб с кодом «$normalized» не найден или достигнут лимит участников")
                        )
                    )
                    return
                }

                val parsed = parseClubSnapshot(currentData, member.uid)
                if (parsed == null) {
                    onResult(Result.failure(IllegalStateException("Ошибка чтения данных клуба")))
                    return
                }

                clubs.removeAll { it.code.equals(parsed.code, ignoreCase = true) }
                clubs.add(0, parsed)
                persistActiveClubCode(context, parsed.code)

                addNotification(
                    title = "Вступление в «${parsed.name}»",
                    body = "Вы присоединились к сообществу (${parsed.currentMembers}/${parsed.maxMembers} участников)."
                )
                onResult(Result.success(parsed))
            }
        })
    }

    fun scheduleGameEvent(
        clubCode: String,
        dateText: String,
        timeText: String,
        note: String,
        onResult: ((Result<MafiaClub>) -> Unit)? = null
    ) {
        val cleanCode = clubCode.trim().uppercase(Locale.ROOT)
        val eventId = "evt_${System.currentTimeMillis()}"
        val cleanNote = note.trim().ifBlank { "Общий сбор за столами" }

        val eventMap = mapOf(
            "id" to eventId,
            "clubCode" to cleanCode,
            "dateText" to dateText,
            "timeText" to timeText,
            "note" to cleanNote
        )

        clubsRef().child(cleanCode).child("scheduledEvent").setValue(eventMap)
            .addOnSuccessListener { _: Void? ->
                val idx = clubs.indexOfFirst { it.code.equals(cleanCode, ignoreCase = true) }
                if (idx >= 0) {
                    val club = clubs[idx]
                    val updated = club.copy(
                        scheduledEvent = ScheduledGameEvent(
                            id = eventId,
                            clubCode = cleanCode,
                            clubName = club.name,
                            dateText = dateText,
                            timeText = timeText,
                            note = cleanNote
                        )
                    )
                    clubs[idx] = updated
                    addNotification(
                        title = "Игра в «${updated.name}» · $dateText в $timeText",
                        body = "$cleanNote (${tablesSummary(updated)})"
                    )
                    onResult?.invoke(Result.success(updated))
                } else {
                    onResult?.invoke(Result.failure(IllegalStateException("Клуб не найден в локальном кэше")))
                }
            }
            .addOnFailureListener { err: Exception ->
                onResult?.invoke(Result.failure(err))
            }
    }

    fun tablesSummary(club: MafiaClub): String {
        val seatSize = club.preferredTableSize.coerceIn(6, 12)
        val count = club.members.size.coerceAtLeast(club.currentMembers)
        val tablesCount = ceil(count.toDouble() / seatSize.toDouble()).toInt().coerceAtLeast(1)
        return if (club.autoSplitTables) {
            "Авто-разбивка: ~$tablesCount стол(а) по $seatSize мест"
        } else {
            "Ручной выбор столов ($count/${club.maxMembers} чел.)"
        }
    }

    private fun parseClubSnapshot(snapshot: DataSnapshot, currentUid: String): MafiaClub? {
        val code = snapshot.child("code").getValue(String::class.java)
            ?.takeIf { it.isNotBlank() }
            ?: snapshot.key
            ?: return null

        val name = snapshot.child("name").getValue(String::class.java).orEmpty().ifBlank { "Клуб $code" }
        val motto = snapshot.child("motto").getValue(String::class.java).orEmpty().ifBlank { "Закрытый круг игроков в Мафию." }
        val emblemTitle = snapshot.child("emblemTitle").getValue(String::class.java).orEmpty().ifBlank { "Герб Донов" }
        val vibeTitle = snapshot.child("vibeTitle").getValue(String::class.java).orEmpty().ifBlank { "Классический нуар" }
        val maxMembers = (snapshot.child("maxMembers").getValue(Int::class.java) ?: 30).coerceIn(6, 30)
        val autoSplitTables = snapshot.child("autoSplitTables").getValue(Boolean::class.java) ?: true
        val preferredTableSize = (snapshot.child("preferredTableSize").getValue(Int::class.java) ?: 12).coerceIn(6, 12)
        val ownerUid = snapshot.child("ownerUid").getValue(String::class.java).orEmpty()

        val membersMap = LinkedHashMap<String, ClubMember>()
        for (child in snapshot.child("members").children) {
            val uid = child.child("uid").getValue(String::class.java).orEmpty().ifBlank { child.key.orEmpty() }
            if (uid.isBlank()) continue
            val mName = child.child("name").getValue(String::class.java).orEmpty().ifBlank { "Игрок" }
            val mTag = child.child("tag").getValue(String::class.java).orEmpty()
                .ifBlank { buildPlayerTag(uid, mName) }
            val isHead = child.child("isHead").getValue(Boolean::class.java) ?: (uid == ownerUid)
            val isOnline = child.child("isOnline").getValue(Boolean::class.java) ?: true
            val rating = child.child("rating").getValue(Int::class.java) ?: 1200
            val winrate = child.child("winrate").getValue(Int::class.java) ?: 0
            val joinedAt = child.child("joinedAt").getValue(Long::class.java) ?: 0L

            membersMap[uid] = ClubMember(
                uid = uid,
                name = mName,
                tag = mTag,
                isHead = isHead,
                isOnline = isOnline,
                rating = rating,
                winrate = winrate,
                joinedAt = joinedAt
            )
        }

        val realCount = membersMap.size
        val eventSnap = snapshot.child("scheduledEvent")
        val scheduledEvent = if (eventSnap.exists()) {
            val d = eventSnap.child("dateText").getValue(String::class.java).orEmpty()
            val t = eventSnap.child("timeText").getValue(String::class.java).orEmpty()
            val n = eventSnap.child("note").getValue(String::class.java).orEmpty()
            if (d.isNotBlank() || t.isNotBlank() || n.isNotBlank()) {
                ScheduledGameEvent(
                    id = eventSnap.child("id").getValue(String::class.java).orEmpty(),
                    clubCode = code,
                    clubName = name,
                    dateText = d,
                    timeText = t,
                    note = n
                )
            } else {
                null
            }
        } else {
            null
        }

        return MafiaClub(
            code = code,
            name = name,
            motto = motto,
            emblemTitle = emblemTitle,
            vibeTitle = vibeTitle,
            maxMembers = maxMembers,
            currentMembers = realCount,
            autoSplitTables = autoSplitTables,
            preferredTableSize = preferredTableSize,
            ownerUid = ownerUid,
            isOwner = ownerUid.isNotBlank() && ownerUid == currentUid,
            scheduledEvent = scheduledEvent,
            members = membersMap
        )
    }

    private fun generateUniqueCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        while (true) {
            val part = (1..4).map { chars[Random.nextInt(chars.length)] }.joinToString("")
            val candidate = "CLUB-$part"
            if (clubs.none { it.code.equals(candidate, ignoreCase = true) }) return candidate
        }
    }
}