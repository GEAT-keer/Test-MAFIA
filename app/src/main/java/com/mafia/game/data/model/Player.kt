package com.mafia.game.data.model

data class Player(
    val uid: String = "",
    val name: String = "",
    val isHost: Boolean = false,
    val isReady: Boolean = false,
    val joinedAt: Long = 0L,
    val role: String = "CITIZEN",
    val team: String = "CITIZENS",
    val isAlive: Boolean = true,
    val nightTargetUid: String? = null,
    val hp: Int = 100,
    val maxHp: Int = 100,
    val weaponId: String = "revolver",
    val isBribed: Boolean = false,
    val isDeceiving: Boolean = false
)
