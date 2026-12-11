package com.mafia.game.ui.profile

data class RoleStat(
    val key: String,
    val title: String,
    val games: Int,
    val wins: Int,
    val losses: Int,
    val draws: Int,
    val survivalRate: Float,
    val actionAccuracy: Float
)
