package com.mafia.game.data.model

data class GameRoom(
    val roomCode: String = "",
    val hostUid: String = "",
    val status: String = "waiting", // waiting, night, day, finished
    val createdAt: Long = 0L,
    val maxPlayers: Int = 12,
    val round: Int = 1,
    val maxRounds: Int = 15,
    val lastNightSummary: String = "",
    val winnerTeam: String = "",
    val players: Map<String, Player> = emptyMap()
)
