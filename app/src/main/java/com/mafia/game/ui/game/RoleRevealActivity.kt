package com.mafia.game.ui.game

import android.content.Intent
import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import com.mafia.game.GameActivity
import com.mafia.game.R
import com.mafia.game.data.model.Player
import com.mafia.game.data.repository.GameRepository
import com.mafia.game.game.MafiaGameLogic
import com.mafia.game.ui.base.BaseActivity
import com.mafia.game.ui.common.MafiaMotion

class RoleRevealActivity : BaseActivity() {

    companion object {
        const val EXTRA_ROOM_CODE = "extra_room_code"
        const val EXTRA_PLAYER_UID = "extra_player_uid"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_role_reveal)

        val roomCode = intent.getStringExtra(EXTRA_ROOM_CODE).orEmpty()
        val playerUid = intent.getStringExtra(EXTRA_PLAYER_UID).orEmpty()

        if (roomCode.isBlank() || playerUid.isBlank()) {
            finish()
            return
        }

        val ivRoleImage = findViewById<ImageView>(R.id.ivRoleRevealImage)
        val tvTitle = findViewById<TextView>(R.id.tvAssignedRoleTitle)
        val tvTeam = findViewById<TextView>(R.id.tvAssignedRoleTeam)
        val tvDesc = findViewById<TextView>(R.id.tvAssignedRoleDesc)
        val btnAccept = findViewById<MaterialButton>(R.id.btnAcceptRole)

        tvTitle.text = "Определение роли..."
        tvTeam.text = "Синдикат Мафии"
        tvDesc.text = "Получение карты участника с сервера..."
        ivRoleImage.setImageResource(R.drawable.icon_role_civilian)

        MafiaMotion.fadeInSlide(findViewById(R.id.contentCardLayout))
        MafiaMotion.applyClickEffect(btnAccept)

        GameRepository.observeRoom(
            code = roomCode,
            callback = { room ->
                if (room != null && room.players.isNotEmpty()) {
                    val me = findMe(room.players, playerUid)
                    val roleKey = me?.role?.ifBlank { "CITIZEN" } ?: "CITIZEN"
                    val isMafiaTeam = me?.team == "MAFIA" || roleKey == "DON" || roleKey == "MAFIA"

                    runOnUiThread {
                        tvTitle.text = MafiaGameLogic.roleTitle(roleKey)
                        tvTeam.text = if (isMafiaTeam) "Команда: Синдикат Мафии" else "Команда: Мирные жители"
                        tvDesc.text = MafiaGameLogic.roleDescription(roleKey) + "\n\nСледите за ночным ходом и обсуждением на городском суде."
                        ivRoleImage.setImageResource(MafiaGameLogic.roleDrawableRes(roleKey))
                    }
                }
            },
            onError = {}
        )

        btnAccept.setOnClickListener {
            val intent = Intent(this, GameActivity::class.java).apply {
                putExtra(GameActivity.EXTRA_ROOM_CODE, roomCode)
                putExtra(GameActivity.EXTRA_PLAYER_UID, playerUid)
            }
            startActivity(intent)
            finish()
        }
    }

    private fun findMe(players: Map<String, Player>, targetUid: String): Player? {
        return players[targetUid]
            ?: players.values.firstOrNull { it.uid == targetUid }
            ?: players.values.firstOrNull { !it.uid.startsWith("bot_") }
            ?: players.values.firstOrNull()
    }
}
