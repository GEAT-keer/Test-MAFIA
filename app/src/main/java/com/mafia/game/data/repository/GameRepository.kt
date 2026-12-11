package com.mafia.game.data.repository

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.ValueEventListener
import com.mafia.game.data.model.GameRoom
import com.mafia.game.data.model.Player
import com.mafia.game.game.MafiaGameLogic
import com.mafia.game.network.FirebaseManager
import kotlin.random.Random

object GameRepository {

    private val roomsRef: DatabaseReference by lazy {
        FirebaseManager.rooms
    }

    private fun generateRoomCode(length: Int = 8): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString {
            repeat(length) {
                append(chars[Random.nextInt(chars.length)])
            }
        }
    }

    fun createRoom(hostUid: String, hostName: String, maxPlayers: Int = 12, onComplete: (Result<String>) -> Unit) {
        val code = generateRoomCode()
        val roomRef = roomsRef.child(code)
        val now = System.currentTimeMillis()

        val hostPlayer = Player(
            uid = hostUid,
            name = hostName,
            isHost = true,
            isReady = true,
            joinedAt = now,
            role = "CITIZEN",
            team = "CITIZENS",
            isAlive = true,
            nightTargetUid = null
        )

        val roomMap = HashMap<String, Any>().apply {
            put("roomCode", code)
            put("hostUid", hostUid)
            put("status", "waiting")
            put("createdAt", now)
            put("maxPlayers", maxPlayers)
            put("round", 1)
            put("lastNightSummary", "")
            put("winnerTeam", "")
            put("players", mapOf(hostUid to hostPlayer))
        }

        roomRef.setValue(roomMap)
            .addOnSuccessListener { onComplete(Result.success(code)) }
            .addOnFailureListener { error -> onComplete(Result.failure(error)) }
    }

    fun joinRoom(code: String, uid: String, name: String, onComplete: (Result<Unit>) -> Unit) {
        val roomRef = roomsRef.child(code)
        roomRef.get()
            .addOnSuccessListener { snapshot ->
                if (!snapshot.exists()) {
                    onComplete(Result.failure(IllegalArgumentException("Комната с таким кодом не найдена")))
                    return@addOnSuccessListener
                }

                val status = snapshot.child("status").getValue(String::class.java) ?: "waiting"
                if (status != "waiting") {
                    onComplete(Result.failure(IllegalStateException("Игра уже началась")))
                    return@addOnSuccessListener
                }

                val maxPlayers = snapshot.child("maxPlayers").getValue(Int::class.java) ?: 12
                val currentCount = snapshot.child("players").childrenCount.toInt()
                val alreadyInRoom = snapshot.child("players").hasChild(uid)

                if (!alreadyInRoom && currentCount >= maxPlayers) {
                    onComplete(Result.failure(IllegalStateException("Комната заполнена")))
                    return@addOnSuccessListener
                }

                val player = Player(
                    uid = uid,
                    name = name,
                    isHost = false,
                    isReady = false,
                    joinedAt = System.currentTimeMillis(),
                    role = "CITIZEN",
                    team = "CITIZENS",
                    isAlive = true,
                    nightTargetUid = null
                )

                roomRef.child("players").child(uid).setValue(player)
                    .addOnSuccessListener { onComplete(Result.success(Unit)) }
                    .addOnFailureListener { error -> onComplete(Result.failure(error)) }
            }
            .addOnFailureListener { error -> onComplete(Result.failure(error)) }
    }

    fun leaveRoom(code: String, uid: String, onComplete: (Result<Unit>) -> Unit) {
        roomsRef.child(code).child("players").child(uid).removeValue()
            .addOnSuccessListener { onComplete(Result.success(Unit)) }
            .addOnFailureListener { error -> onComplete(Result.failure(error)) }
    }

    fun setPlayerReady(code: String, uid: String, ready: Boolean, onComplete: (Result<Unit>) -> Unit) {
        roomsRef.child(code).child("players").child(uid).child("ready").setValue(ready)
            .addOnSuccessListener { onComplete(Result.success(Unit)) }
            .addOnFailureListener { error -> onComplete(Result.failure(error)) }
    }

    fun fillBots(code: String, targetCount: Int = 5, onComplete: (Result<Unit>) -> Unit) {
        val roomRef = roomsRef.child(code)
        roomRef.get().addOnSuccessListener { snapshot ->
            val room = parseRoom(snapshot, code)
            if (room == null) {
                onComplete(Result.failure(IllegalStateException("Комната не найдена")))
                return@addOnSuccessListener
            }

            val currentPlayers = room.players
            val maxSeats = room.maxPlayers.coerceAtMost(12)
            val fillTo = targetCount.coerceAtMost(maxSeats)
            val needed = fillTo - currentPlayers.size
            if (needed <= 0) {
                onComplete(Result.success(Unit))
                return@addOnSuccessListener
            }

            val mafiaBotNames = listOf(
                "Дон Корлеоне", "Аль Капоне", "Лаки Лучано", "Чикаго", "Тень", "Скарлетт",
                "Бони", "Клайд", "Марчелло", "Сальери", "Винченцо", "Томми", "Фрэнк",
                "Фрэнки Пальцы", "Джонни Торио", "Багси", "Карло", "Сони", "Донни Браско", "Бутч"
            )

            val updates = HashMap<String, Any>()
            var addedCount = 0

            for (i in 1..20) {
                if (currentPlayers.size + addedCount >= fillTo) break
                val botUid = "bot_mafia_$i"
                if (!currentPlayers.containsKey(botUid)) {
                    val nameIndex = (i - 1) % mafiaBotNames.size
                    val botName = "${mafiaBotNames[nameIndex]} (Бот)"
                    val botPlayer = Player(
                        uid = botUid,
                        name = botName,
                        isHost = false,
                        isReady = true,
                        joinedAt = System.currentTimeMillis() + i,
                        role = "CITIZEN",
                        team = "CITIZENS",
                        isAlive = true,
                        hp = 100,
                        maxHp = 100
                    )
                    updates["players/$botUid"] = botPlayer
                    addedCount++
                }
            }

            if (updates.isEmpty()) {
                onComplete(Result.success(Unit))
                return@addOnSuccessListener
            }

            roomRef.updateChildren(updates)
                .addOnSuccessListener { onComplete(Result.success(Unit)) }
                .addOnFailureListener { err -> onComplete(Result.failure(err)) }
        }.addOnFailureListener { err -> onComplete(Result.failure(err)) }
    }

    fun startGame(code: String, onComplete: (Result<Unit>) -> Unit) {
        val roomRef = roomsRef.child(code)
        roomRef.get()
            .addOnSuccessListener { snapshot ->
                val room = parseRoom(snapshot, code) ?: run {
                    onComplete(Result.failure(IllegalStateException("Комната не найдена")))
                    return@addOnSuccessListener
                }

                if (room.players.size < 5) {
                    onComplete(Result.failure(IllegalStateException("Нужно минимум 5 игроков для старта")))
                    return@addOnSuccessListener
                }

                val assigned = MafiaGameLogic.assignRoles(room.players)
                val updates = HashMap<String, Any>().apply {
                    put("status", "night")
                    put("round", 1)
                    put("lastNightSummary", "")
                    put("winnerTeam", "")
                    put("players", assigned)
                }

                roomRef.updateChildren(updates)
                    .addOnSuccessListener { onComplete(Result.success(Unit)) }
                    .addOnFailureListener { error -> onComplete(Result.failure(error)) }
            }
            .addOnFailureListener { error -> onComplete(Result.failure(error)) }
    }

    fun submitNightAction(
        code: String,
        actorUid: String,
        targetUid: String?,
        onComplete: (Result<Unit>) -> Unit
    ) {
        val roomRef = roomsRef.child(code)
        roomRef.get()
            .addOnSuccessListener { snapshot ->
                val room = parseRoom(snapshot, code) ?: run {
                    onComplete(Result.failure(IllegalStateException("Комната не найдена")))
                    return@addOnSuccessListener
                }

                val updatedPlayers = HashMap(room.players)
                val actor = updatedPlayers[actorUid]
                if (actor != null && actor.isAlive) {
                    updatedPlayers[actorUid] = actor.copy(nightTargetUid = targetUid)
                }

                val nightResult = MafiaGameLogic.processNight(updatedPlayers)
                val winner = MafiaGameLogic.checkWinner(nightResult.updatedPlayers, room.round, room.maxRounds)

                val updates = HashMap<String, Any>().apply {
                    put("players", nightResult.updatedPlayers)
                    put("lastNightSummary", nightResult.summary)
                    if (winner != null) {
                        put("status", "finished")
                        put("winnerTeam", winner)
                    } else {
                        put("status", "day")
                    }
                }

                roomRef.updateChildren(updates)
                    .addOnSuccessListener { onComplete(Result.success(Unit)) }
                    .addOnFailureListener { error -> onComplete(Result.failure(error)) }
            }
            .addOnFailureListener { error -> onComplete(Result.failure(error)) }
    }

    fun submitDayVote(
        code: String,
        eliminatedUid: String?,
        onComplete: (Result<Unit>) -> Unit
    ) {
        val roomRef = roomsRef.child(code)
        roomRef.get()
            .addOnSuccessListener { snapshot ->
                val room = parseRoom(snapshot, code) ?: run {
                    onComplete(Result.failure(IllegalStateException("Комната не найдена")))
                    return@addOnSuccessListener
                }

                val updatedPlayers = HashMap(room.players)
                if (eliminatedUid != null) {
                    updatedPlayers[eliminatedUid]?.let { target ->
                        updatedPlayers[eliminatedUid] = target.copy(isAlive = false)
                    }
                }

                val winner = MafiaGameLogic.checkWinner(updatedPlayers, room.round, room.maxRounds)
                val updates = HashMap<String, Any>().apply {
                    put("players", updatedPlayers)
                    if (winner != null) {
                        put("status", "finished")
                        put("winnerTeam", winner)
                    } else {
                        put("status", "night")
                        put("round", room.round + 1)
                    }
                }

                roomRef.updateChildren(updates)
                    .addOnSuccessListener { onComplete(Result.success(Unit)) }
                    .addOnFailureListener { error -> onComplete(Result.failure(error)) }
            }
            .addOnFailureListener { error -> onComplete(Result.failure(error)) }
    }

    fun observeRoom(
        code: String,
        callback: (GameRoom?) -> Unit,
        onError: (String) -> Unit
    ): ValueEventListener {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) {
                    callback(null)
                    return
                }
                callback(parseRoom(snapshot, code))
            }

            override fun onCancelled(error: DatabaseError) {
                onError(error.message)
            }
        }
        roomsRef.child(code).addValueEventListener(listener)
        return listener
    }

    fun removeRoomListener(code: String, listener: ValueEventListener) {
        roomsRef.child(code).removeEventListener(listener)
    }

    private fun parseRoom(snapshot: DataSnapshot, fallbackCode: String): GameRoom? {
        val playersMap = HashMap<String, Player>()
        for (child in snapshot.child("players").children) {
            val uid = child.child("uid").getValue(String::class.java) ?: child.key.orEmpty()
            if (uid.isBlank()) continue
            val isReadyValue = child.child("ready").getValue(Boolean::class.java)
                ?: child.child("isReady").getValue(Boolean::class.java)
                ?: false
            val isHostValue = child.child("host").getValue(Boolean::class.java)
                ?: child.child("isHost").getValue(Boolean::class.java)
                ?: false
            val isAliveValue = child.child("alive").getValue(Boolean::class.java)
                ?: child.child("isAlive").getValue(Boolean::class.java)
                ?: true

            playersMap[uid] = Player(
                uid = uid,
                name = child.child("name").getValue(String::class.java) ?: "Игрок",
                isHost = isHostValue,
                isReady = isReadyValue,
                joinedAt = child.child("joinedAt").getValue(Long::class.java) ?: 0L,
                role = child.child("role").getValue(String::class.java) ?: "CITIZEN",
                team = child.child("team").getValue(String::class.java) ?: "CITIZENS",
                isAlive = isAliveValue,
                nightTargetUid = child.child("nightTargetUid").getValue(String::class.java)
            )
        }

        return GameRoom(
            roomCode = snapshot.child("roomCode").getValue(String::class.java) ?: fallbackCode,
            hostUid = snapshot.child("hostUid").getValue(String::class.java) ?: "",
            status = snapshot.child("status").getValue(String::class.java) ?: "waiting",
            createdAt = snapshot.child("createdAt").getValue(Long::class.java) ?: 0L,
            maxPlayers = snapshot.child("maxPlayers").getValue(Int::class.java) ?: 12,
            round = snapshot.child("round").getValue(Int::class.java) ?: 1,
            lastNightSummary = snapshot.child("lastNightSummary").getValue(String::class.java) ?: "",
            winnerTeam = snapshot.child("winnerTeam").getValue(String::class.java) ?: "",
            players = playersMap
        )
    }
}
