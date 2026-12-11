package com.mafia.game.data.model

data class UserProfile(
    val isRegistered: Boolean = false,
    val nickname: String = "",
    val playStyle: String = "Хладнокровный стратег",
    val wins: Int = 0,
    val losses: Int = 0,
    val draws: Int = 0,
    val coins: Int = 500,
    val equippedWeapon: String = "revolver",
    val equippedAvatar: String = "icon_mafia_game",
    val nicknameColor: String = "#F3F4F6",
    val unlockedAchievements: List<String> = emptyList(),
    val roleCounts: Map<String, Int> = mapOf(
        "DON" to 0,
        "MAFIA" to 0,
        "DETECTIVE" to 0,
        "DOCTOR" to 0,
        "CITIZEN" to 0
    )
) {
    val totalGames: Int
        get() = wins + losses + draws
}
