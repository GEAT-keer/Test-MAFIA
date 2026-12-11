package com.mafia.game.data.repository

import android.content.Context
import com.mafia.game.data.model.RoleStatItem
import com.mafia.game.data.model.UserProfile
import com.mafia.game.game.MafiaGameLogic
import com.mafia.game.ui.profile.RoleStat
import org.json.JSONObject

object ProfileRepository {

    private const val PREFS_NAME = "mafia_user_profile_prefs"
    private const val KEY_IS_REGISTERED = "is_registered"
    private const val KEY_REMEMBER_ME = "remember_me"
    private const val KEY_NICKNAME = "nickname"
    private const val KEY_PLAY_STYLE = "play_style"
    private const val KEY_WINS = "wins"
    private const val KEY_LOSSES = "losses"
    private const val KEY_DRAWS = "draws"
    private const val KEY_COINS = "coins"
    private const val KEY_EQUIPPED_WEAPON = "equipped_weapon"
    private const val KEY_EQUIPPED_AVATAR = "equipped_avatar"
    private const val KEY_NICKNAME_COLOR = "nickname_color"
    private const val KEY_ACHIEVEMENTS = "unlocked_achievements"
    private const val KEY_ROLES_JSON = "role_counts_json"
    private const val KEY_ROLE_STATS_DETAILED_JSON = "role_stats_detailed_json"
    private const val KEY_RECORDED_MATCHES = "recorded_matches"

    fun isRememberMeEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_REMEMBER_ME, true)
    }

    fun setRememberMeEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_REMEMBER_ME, enabled).apply()
    }

    fun loadProfile(context: Context): UserProfile {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val isRegistered = prefs.getBoolean(KEY_IS_REGISTERED, false)
        val nickname = prefs.getString(KEY_NICKNAME, "").orEmpty()
        val playStyle = prefs.getString(KEY_PLAY_STYLE, "Хладнокровный стратег").orEmpty()
        val wins = prefs.getInt(KEY_WINS, 0)
        val losses = prefs.getInt(KEY_LOSSES, 0)
        val draws = prefs.getInt(KEY_DRAWS, 0)
        val coins = prefs.getInt(KEY_COINS, 500)
        val weapon = prefs.getString(KEY_EQUIPPED_WEAPON, "revolver").orEmpty()
        val avatar = prefs.getString(KEY_EQUIPPED_AVATAR, "icon_mafia_game").orEmpty()
        val nickColor = prefs.getString(KEY_NICKNAME_COLOR, "#F3F4F6").orEmpty()

        val achievementsSet = prefs.getStringSet(KEY_ACHIEVEMENTS, emptySet()).orEmpty().toList()

        val rolesMap = HashMap<String, Int>()
        MafiaGameLogic.allRoles.forEach { rolesMap[it] = 0 }

        val rawRoles = prefs.getString(KEY_ROLES_JSON, null)
        if (!rawRoles.isNullOrBlank()) {
            runCatching {
                val json = JSONObject(rawRoles)
                MafiaGameLogic.allRoles.forEach { role ->
                    rolesMap[role] = json.optInt(role, 0)
                }
            }
        }

        return UserProfile(
            isRegistered = isRegistered,
            nickname = nickname,
            playStyle = playStyle.ifBlank { "Хладнокровный стратег" },
            wins = wins,
            losses = losses,
            draws = draws,
            coins = coins,
            equippedWeapon = weapon,
            equippedAvatar = avatar,
            nicknameColor = nickColor.ifBlank { "#F3F4F6" },
            unlockedAchievements = achievementsSet,
            roleCounts = rolesMap
        )
    }

    fun loadRoleStats(context: Context): List<RoleStat> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rawJson = prefs.getString(KEY_ROLE_STATS_DETAILED_JSON, null)

        val statsMap = HashMap<String, JSONObject>()
        if (!rawJson.isNullOrBlank()) {
            runCatching {
                val json = JSONObject(rawJson)
                MafiaGameLogic.allRoles.forEach { code ->
                    if (json.has(code)) {
                        statsMap[code] = json.getJSONObject(code)
                    }
                }
            }
        }

        return MafiaGameLogic.allRoles.map { code ->
            val json = statsMap[code]
            val games = json?.optInt("games", 0) ?: 0
            val wins = json?.optInt("wins", 0) ?: 0
            val losses = json?.optInt("losses", 0) ?: 0
            val draws = json?.optInt("draws", 0) ?: 0

            RoleStat(
                key = code,
                title = MafiaGameLogic.roleTitle(code),
                games = games,
                wins = wins,
                losses = losses,
                draws = draws,
                survivalRate = if (games == 0) 0f else ((wins.toFloat() / games) * 100f),
                actionAccuracy = if (games == 0) 0f else ((wins.toFloat() / games) * 90f + 10f)
            )
        }
    }

    fun saveProfileIdentity(context: Context, nickname: String, playStyle: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_IS_REGISTERED, true)
            .putString(KEY_NICKNAME, nickname.trim())
            .putString(KEY_PLAY_STYLE, playStyle.trim().ifBlank { "Хладнокровный стратег" })
            .apply()
    }

    fun addCoins(context: Context, amount: Int): UserProfile {
        val profile = loadProfile(context)
        val newCoins = (profile.coins + amount).coerceAtLeast(0)
        val updated = profile.copy(coins = newCoins)
        saveFullProfile(context, updated)
        return updated
    }

    fun saveFullProfile(context: Context, profile: UserProfile) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_IS_REGISTERED, profile.isRegistered)
            .putString(KEY_NICKNAME, profile.nickname.trim())
            .putString(KEY_PLAY_STYLE, profile.playStyle)
            .putInt(KEY_WINS, profile.wins)
            .putInt(KEY_LOSSES, profile.losses)
            .putInt(KEY_DRAWS, profile.draws)
            .putInt(KEY_COINS, profile.coins)
            .putString(KEY_EQUIPPED_WEAPON, profile.equippedWeapon)
            .putString(KEY_EQUIPPED_AVATAR, profile.equippedAvatar)
            .putString(KEY_NICKNAME_COLOR, profile.nicknameColor)
            .putStringSet(KEY_ACHIEVEMENTS, profile.unlockedAchievements.toSet())
            .apply()
    }

    fun buildRoleStatItems(profile: UserProfile): List<RoleStatItem> {
        val maxCount = profile.roleCounts.values.maxOrNull() ?: 0
        return MafiaGameLogic.allRoles.map { code ->
            val count = profile.roleCounts[code] ?: 0
            RoleStatItem(
                roleCode = code,
                roleTitle = MafiaGameLogic.roleTitle(code),
                gamesPlayed = count,
                isTopRole = maxCount > 0 && count == maxCount
            )
        }
    }

    fun recordMatchResult(
        context: Context,
        matchKey: String,
        role: String,
        outcome: String
    ): UserProfile {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val recorded = HashSet<String>(prefs.getStringSet(KEY_RECORDED_MATCHES, emptySet()).orEmpty())
        val current = loadProfile(context)

        if (matchKey.isNotBlank() && recorded.contains(matchKey)) {
            return current
        }

        val normalizedRole = if (role in MafiaGameLogic.allRoles) role else "CITIZEN"
        val updatedRoles = HashMap(current.roleCounts).apply {
            this[normalizedRole] = (this[normalizedRole] ?: 0) + 1
        }

        val rawRoleStatsJson = prefs.getString(KEY_ROLE_STATS_DETAILED_JSON, null)
        val detailedJson = if (!rawRoleStatsJson.isNullOrBlank()) {
            runCatching { JSONObject(rawRoleStatsJson) }.getOrDefault(JSONObject())
        } else {
            JSONObject()
        }

        val roleObj = if (detailedJson.has(normalizedRole)) {
            detailedJson.getJSONObject(normalizedRole)
        } else {
            JSONObject()
        }

        val rGames = roleObj.optInt("games", 0) + 1
        val rWins = roleObj.optInt("wins", 0) + (if (outcome == "WIN") 1 else 0)
        val rLosses = roleObj.optInt("losses", 0) + (if (outcome == "LOSS") 1 else 0)
        val rDraws = roleObj.optInt("draws", 0) + (if (outcome == "DRAW") 1 else 0)

        roleObj.put("games", rGames)
        roleObj.put("wins", rWins)
        roleObj.put("losses", rLosses)
        roleObj.put("draws", rDraws)

        detailedJson.put(normalizedRole, roleObj)

        val coinReward = when (outcome) {
            "WIN" -> if (role == "DON") 250 else 180
            "LOSS" -> if (role == "DON") 80 else 50
            else -> 100
        }

        val updatedProfile = when (outcome) {
            "WIN" -> current.copy(
                wins = current.wins + 1,
                coins = current.coins + coinReward,
                roleCounts = updatedRoles
            )
            "LOSS" -> current.copy(
                losses = current.losses + 1,
                coins = current.coins + coinReward,
                roleCounts = updatedRoles
            )
            else -> current.copy(
                draws = current.draws + 1,
                coins = current.coins + coinReward,
                roleCounts = updatedRoles
            )
        }

        val rolesJson = JSONObject()
        MafiaGameLogic.allRoles.forEach { r ->
            rolesJson.put(r, updatedProfile.roleCounts[r] ?: 0)
        }

        if (matchKey.isNotBlank()) {
            recorded.add(matchKey)
        }

        prefs.edit()
            .putBoolean(KEY_IS_REGISTERED, true)
            .putString(KEY_NICKNAME, updatedProfile.nickname)
            .putString(KEY_PLAY_STYLE, updatedProfile.playStyle)
            .putInt(KEY_WINS, updatedProfile.wins)
            .putInt(KEY_LOSSES, updatedProfile.losses)
            .putInt(KEY_DRAWS, updatedProfile.draws)
            .putInt(KEY_COINS, updatedProfile.coins)
            .putStringSet(KEY_RECORDED_MATCHES, recorded)
            .putString(KEY_ROLES_JSON, rolesJson.toString())
            .putString(KEY_ROLE_STATS_DETAILED_JSON, detailedJson.toString())
            .apply()

        return updatedProfile
    }

    fun saveProfile(context: Context, userProfile: UserProfile) {
        saveFullProfile(context, userProfile)
    }
}