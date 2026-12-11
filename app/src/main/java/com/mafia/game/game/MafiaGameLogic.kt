package com.mafia.game.game

import com.mafia.game.R
import com.mafia.game.data.model.Player

data class NightResult(
    val updatedPlayers: Map<String, Player>,
    val summary: String
)

object MafiaGameLogic {

    val allRoles: List<String> = listOf("DON", "MAFIA", "DETECTIVE", "DOCTOR", "CITIZEN")

    fun roleTitle(role: String): String = when (role) {
        "DON" -> "Дон Мафии"
        "MAFIA" -> "Мафия"
        "DETECTIVE" -> "Комиссар"
        "DOCTOR" -> "Доктор"
        else -> "Мирный житель"
    }

    fun roleDescription(role: String): String = when (role) {
        "DON" -> "Глава клана мафии. Ночью вместе с мафией выбирает цель для устранения."
        "MAFIA" -> "Член синдиката. Ночью устраняет мирных жителей и скрывается днём."
        "DETECTIVE" -> "Ночью проверяет одного игрока и узнаёт, состоит ли он в мафии."
        "DOCTOR" -> "Ночью выбирает игрока для спасения от ночного нападения."
        else -> "Днём ищет мафию по логике и голосует на городском суде."
    }

    fun assignRoles(playersMap: Map<String, Player>): Map<String, Player> {
        val list = playersMap.values.sortedBy { it.joinedAt }
        val count = list.size
        val roles = ArrayList<String>(count)

        val mafiaCount = when {
            count <= 5 -> 1
            count <= 8 -> 2
            else -> 3
        }

        roles.add("DON")
        repeat(mafiaCount - 1) { roles.add("MAFIA") }
        if (count >= 4) roles.add("DETECTIVE")
        if (count >= 5) roles.add("DOCTOR")
        while (roles.size < count) {
            roles.add("CITIZEN")
        }
        roles.shuffle()

        return list.mapIndexed { idx, player ->
            val r = roles[idx]
            val t = if (r == "DON" || r == "MAFIA") "MAFIA" else "CITIZENS"
            player.uid to player.copy(
                role = r,
                team = t,
                isAlive = true,
                nightTargetUid = null
            )
        }.toMap()
    }

    fun autoAssignBotNightTargets(playersMap: Map<String, Player>): Map<String, Player> {
        val updated = HashMap(playersMap)
        val alive = updated.values.filter { it.isAlive }
        val aliveCitizens = alive.filter { it.team == "CITIZENS" }

        updated.forEach { (uid, player) ->
            if (player.isAlive && player.uid.startsWith("bot_")) {
                if (player.nightTargetUid == null) {
                    val target = when (player.role) {
                        "DON", "MAFIA" -> aliveCitizens.randomOrNull()?.uid
                        "DOCTOR" -> alive.randomOrNull()?.uid
                        "DETECTIVE" -> alive.filter { it.uid != player.uid }.randomOrNull()?.uid
                        else -> null
                    }
                    if (target != null) {
                        updated[uid] = player.copy(nightTargetUid = target)
                    }
                }
            }
        }
        return updated
    }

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

        val finalPlayers = updated.mapValues { (_, p) ->
            p.copy(nightTargetUid = null)
        }

        return NightResult(updatedPlayers = finalPlayers, summary = summary + detectiveNote)
    }

    fun checkWinner(playersMap: Map<String, Player>, currentRound: Int = 1, maxRounds: Int = 15): String? {
        val aliveMafia = playersMap.values.count { it.isAlive && it.team == "MAFIA" }
        val aliveCitizens = playersMap.values.count { it.isAlive && it.team == "CITIZENS" }

        if (aliveMafia == 0 && aliveCitizens == 0) return "DRAW"
        if (aliveMafia == 0) return "CITIZENS"
        if (aliveMafia >= aliveCitizens) return "MAFIA"

        if (currentRound >= maxRounds) {
            return "CITIZENS"
        }

        return null
    }

    fun roleDrawableRes(role: String): Int = when (role.uppercase()) {
        "DON" -> R.drawable.icon_role_don
        "MAFIA" -> R.drawable.icon_role_mafia
        "DETECTIVE" -> R.drawable.icon_role_comissar
        "DOCTOR" -> R.drawable.icon_role_doctor
        else -> R.drawable.icon_role_civilian
    }
}
