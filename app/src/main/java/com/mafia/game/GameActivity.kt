package com.mafia.game

import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.firebase.database.ValueEventListener
import com.mafia.game.data.model.GameRoom
import com.mafia.game.data.model.Player
import com.mafia.game.data.repository.GameRepository
import com.mafia.game.data.repository.ProfileRepository
import com.mafia.game.databinding.ActivityGameBinding
import com.mafia.game.game.MafiaGameLogic
import com.mafia.game.ui.base.BaseActivity
import com.mafia.game.ui.view.MafiaLoadingOverlay

class GameActivity : BaseActivity() {

    private lateinit var binding: ActivityGameBinding
    private val loadingOverlay by lazy { MafiaLoadingOverlay(this) }

    private var roomCode: String = ""
    private var playerUid: String = ""
    private var roomListener: ValueEventListener? = null
    private var matchRecorded = false
    private var lastRenderedSignature: String = ""
    private var latestRoom: GameRoom? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityGameBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applySymmetricInsets(
            rootView = binding.rootGameLayout,
            topBarView = binding.gameToolbar,
            contentView = binding.gameContentContainer
        )

        setSupportActionBar(binding.gameToolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.gameToolbar.setNavigationOnClickListener { finish() }

        roomCode = intent.getStringExtra(EXTRA_ROOM_CODE).orEmpty()
        playerUid = intent.getStringExtra(EXTRA_PLAYER_UID).orEmpty()

        if (roomCode.isBlank() || playerUid.isBlank()) {
            finish()
            return
        }

        supportFragmentManager.setFragmentResultListener(
            PhaseActionFragment.REQUEST_KEY_PHASE_ACTION,
            this
        ) { _, bundle ->
            val targetUid = bundle.getString(PhaseActionFragment.BUNDLE_TARGET_UID).orEmpty().ifBlank { null }

            if (targetUid == "EXIT_ROOM") {
                loadingOverlay.show("Покидаем стол...")
                GameRepository.leaveRoom(roomCode, playerUid) { _ ->
                    runOnUiThread {
                        loadingOverlay.hide()
                        finish()
                    }
                }
            } else {
                handlePhaseActionSubmitted(targetUid)
            }
        }

        roomListener = GameRepository.observeRoom(
            code = roomCode,
            callback = { room ->
                runOnUiThread {
                    if (room == null) {
                        Toast.makeText(this, "Комната закрыта", Toast.LENGTH_SHORT).show()
                        finish()
                        return@runOnUiThread
                    }
                    handleRoomUpdate(room)
                }
            },
            onError = { errorMsg ->
                runOnUiThread {
                    Toast.makeText(this, errorMsg, Toast.LENGTH_LONG).show()
                }
            }
        )
    }

    private fun handlePhaseActionSubmitted(targetUid: String?) {
        val currentRoom = latestRoom ?: return
        val me = findMe(currentRoom.players, playerUid)

        when (currentRoom.status) {
            "night" -> {
                GameRepository.submitNightAction(roomCode, playerUid, targetUid) { result ->
                    runOnUiThread {
                        result.onFailure { error ->
                            Toast.makeText(this, error.message ?: "Ошибка ночного хода", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            "day" -> {
                GameRepository.submitDayVote(roomCode, targetUid) { result ->
                    runOnUiThread {
                        result.onFailure { error ->
                            Toast.makeText(this, error.message ?: "Ошибка голосования", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            else -> {
                if (!me.isAlive) {
                    Toast.makeText(this, "Вы выбыли из раунда", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun handleRoomUpdate(room: GameRoom) {
        latestRoom = room
        val me = findMe(room.players, playerUid)
        val alivePlayers = room.players.values.filter { it.isAlive }

        if (room.status == "finished") {
            binding.includeResultOverlay.resultOverlayRoot.visibility = View.VISIBLE
            val outcome = when {
                room.winnerTeam == "DRAW" -> "DRAW"
                room.winnerTeam == me.team -> "WIN"
                else -> "LOSE"
            }

            val outcomeTitle = when (outcome) {
                "WIN" -> "ПОБЕДА"
                "LOSE" -> "ПОРАЖЕНИЕ"
                else -> "НИЧЬЯ"
            }

            val subtitleText = when (room.winnerTeam) {
                "CITIZENS" -> "Победили Мирные жители"
                "MAFIA" -> "Победил Синдикат Мафии"
                else -> "Ничья за столом"
            }

            binding.includeResultOverlay.tvResultOutcome.text = outcomeTitle
            binding.includeResultOverlay.tvResultSubtitle.text = subtitleText

            // Winning team icons
            val teamIconsContainer = binding.includeResultOverlay.llWinningTeamIcons
            teamIconsContainer.removeAllViews()

            val winningRoles = when (room.winnerTeam) {
                "MAFIA" -> listOf("DON", "MAFIA")
                "CITIZENS" -> listOf("DETECTIVE", "DOCTOR", "CITIZEN")
                else -> listOf("CITIZEN")
            }

            winningRoles.forEach { roleCode ->
                val card = MaterialCardView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        (44f * resources.displayMetrics.density).toInt(),
                        (54f * resources.displayMetrics.density).toInt()
                    ).apply {
                        marginEnd = (8f * resources.displayMetrics.density).toInt()
                    }
                    radius = 8f * resources.displayMetrics.density
                    setCardBackgroundColor(0xFF12141A.toInt())
                    strokeWidth = (1f * resources.displayMetrics.density).toInt()
                    strokeColor = 0xFFE5B94C.toInt()
                }
                val iv = ImageView(this).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setImageResource(MafiaGameLogic.roleDrawableRes(roleCode))
                }
                card.addView(iv)
                teamIconsContainer.addView(card)
            }

            // Player roles summary container with role icons
            val rolesContainer = binding.includeResultOverlay.llRolesSummaryContainer
            rolesContainer.removeAllViews()

            room.players.values.forEach { p ->
                val rowCard = MaterialCardView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = (8f * resources.displayMetrics.density).toInt()
                    }
                    radius = 12f * resources.displayMetrics.density
                    setCardBackgroundColor(0xFF12141A.toInt())
                    strokeWidth = (1f * resources.displayMetrics.density).toInt()
                    strokeColor = 0xFF2B2F3A.toInt()
                }

                val rowLayout = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(
                        (10f * resources.displayMetrics.density).toInt(),
                        (10f * resources.displayMetrics.density).toInt(),
                        (10f * resources.displayMetrics.density).toInt(),
                        (10f * resources.displayMetrics.density).toInt()
                    )
                }

                val iconCard = MaterialCardView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        (36f * resources.displayMetrics.density).toInt(),
                        (44f * resources.displayMetrics.density).toInt()
                    )
                    radius = 8f * resources.displayMetrics.density
                    setCardBackgroundColor(0xFF17191F.toInt())
                    strokeWidth = (1f * resources.displayMetrics.density).toInt()
                    strokeColor = 0xFFE5B94C.toInt()
                }
                val ivRole = ImageView(this).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setImageResource(MafiaGameLogic.roleDrawableRes(p.role))
                }
                iconCard.addView(ivRole)

                val textLayout = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = (12f * resources.displayMetrics.density).toInt()
                    }
                }

                val tvName = TextView(this).apply {
                    text = p.name
                    setTextColor(0xFFF3F4F6.toInt())
                    textSize = 14f
                    setTypeface(null, Typeface.BOLD)
                }

                val tvRole = TextView(this).apply {
                    text = "${MafiaGameLogic.roleTitle(p.role)} · ${if (p.team == "MAFIA") "Синдикат Мафии" else "Мирные жители"}"
                    setTextColor(0xFF9CA3AF.toInt())
                    textSize = 12f
                }

                textLayout.addView(tvName)
                textLayout.addView(tvRole)

                rowLayout.addView(iconCard)
                rowLayout.addView(textLayout)
                rowCard.addView(rowLayout)
                rolesContainer.addView(rowCard)
            }

            if (!matchRecorded) {
                matchRecorded = true
                val matchKey = "${room.roomCode}_${room.createdAt}_$playerUid"
                ProfileRepository.recordMatchResult(
                    context = this,
                    matchKey = matchKey,
                    role = me.role,
                    outcome = outcome
                )
            }

            val card = binding.includeResultOverlay.cardResultContent
            when (outcome) {
                "WIN" -> {
                    card.scaleX = 0.85f
                    card.scaleY = 0.85f
                    card.alpha = 0f
                    card.animate().scaleX(1f).scaleY(1f).alpha(1f).duration = 350
                }
                "LOSE" -> {
                    card.translationY = 50f * resources.displayMetrics.density
                    card.alpha = 0f
                    card.animate().translationY(0f).alpha(1f).duration = 300
                }
                else -> {
                    card.alpha = 0f
                    card.animate().alpha(1f).duration = 300
                }
            }

            binding.includeResultOverlay.btnExitRoomResult.setOnClickListener {
                loadingOverlay.show("Покидаем стол...")
                GameRepository.leaveRoom(roomCode, playerUid) { _ ->
                    runOnUiThread {
                        loadingOverlay.hide()
                        finish()
                    }
                }
            }
            return
        }

        val phaseLabel = when (room.status) {
            "night" -> "Раунд ${room.round} / ${room.maxRounds} • Ночь"
            "day" -> "Раунд ${room.round} / ${room.maxRounds} • День и суд"
            else -> "Раунд ${room.round} / ${room.maxRounds}"
        }
        binding.tvPhaseHeader.text = phaseLabel
        binding.tvAliveSummary.text = "Живых игроков: ${alivePlayers.size}"
        binding.tvPhaseTimer.text = "Фаза активна"
        binding.pbPhaseTimer.progress = 100

        val chronicle = when (room.status) {
            "night" -> "Хроника: Наступила Ночь ${room.round}. Город погрузился в сон..."
            "day" -> if (room.lastNightSummary.isNotBlank()) "Хроника: ${room.lastNightSummary}" else "Хроника: Наступил День ${room.round}. Город обсуждает подозрения."
            else -> "Хроника: Следите за развитием событий за столом."
        }
        binding.tvChronicleLog.text = chronicle

        val chronicleIconRes = when {
            chronicle.contains("доктор", ignoreCase = true) || chronicle.contains("спас", ignoreCase = true) -> R.drawable.icon_role_doctor
            chronicle.contains("мафия", ignoreCase = true) || chronicle.contains("устранила", ignoreCase = true) -> R.drawable.icon_role_mafia
            chronicle.contains("дон", ignoreCase = true) -> R.drawable.icon_role_don
            chronicle.contains("комиссар", ignoreCase = true) || chronicle.contains("проверк", ignoreCase = true) -> R.drawable.icon_role_comissar
            else -> R.drawable.icon_role_civilian
        }
        binding.ivChronicleIcon.setImageResource(chronicleIconRes)

        val signature = "${room.status}_${room.round}_${me.role}_${me.isAlive}_${alivePlayers.size}_${room.winnerTeam}"
        if (signature == lastRenderedSignature) return
        lastRenderedSignature = signature

        val roleFrag = RoleCardFragment.newInstance(
            role = me.role,
            isAlive = me.isAlive
        )
        supportFragmentManager.beginTransaction()
            .replace(binding.roleFragmentContainer.id, roleFrag)
            .setPrimaryNavigationFragment(roleFrag)
            .commit()

        val actionFrag = buildPhaseFragment(room, me, alivePlayers)
        supportFragmentManager.beginTransaction()
            .replace(binding.phaseFragmentContainer.id, actionFrag)
            .commit()
    }

    private fun buildPhaseFragment(
        room: GameRoom,
        me: Player,
        alivePlayers: List<Player>
    ): PhaseActionFragment {
        if (!me.isAlive) {
            return PhaseActionFragment.newInstance(
                title = "Наблюдение",
                prompt = "Вы выбыли из игры. Ожидайте завершения раунда или выберите выход из комнаты.",
                buttonText = "ОБНОВИТЬ",
                targetNames = listOf("Ожидать"),
                targetUids = listOf("")
            )
        }

        return when (room.status) {
            "night" -> {
                val candidates = if (me.role == "DOCTOR") alivePlayers else alivePlayers.filter { it.uid != playerUid }
                val names = candidates.map { it.name }
                val uids = candidates.map { it.uid }

                val promptText = when (me.role) {
                    "DON", "MAFIA" -> "Выберите цель для ночного действия в списке ниже."
                    "DOCTOR" -> "Выберите игрока для защиты от ночной атаки."
                    "DETECTIVE" -> "Выберите игрока для проверки на принадлежность к мафии."
                    else -> "Мирные жители спят. Подтвердите переход ко дню."
                }
                PhaseActionFragment.newInstance(
                    title = "Ночной ход",
                    prompt = promptText,
                    buttonText = "СДЕЛАТЬ ХОД",
                    targetNames = names,
                    targetUids = uids
                )
            }
            else -> {
                val names = alivePlayers.map { it.name }
                val uids = alivePlayers.map { it.uid }

                PhaseActionFragment.newInstance(
                    title = "Дневное голосование",
                    prompt = "Выберите кандидата на исключение в списке ниже.",
                    buttonText = "ПОДТВЕРДИТЬ ГОЛОС",
                    targetNames = names,
                    targetUids = uids
                )
            }
        }
    }

    private fun findMe(players: Map<String, Player>, targetUid: String): Player {
        return players[targetUid]
            ?: players.values.firstOrNull { it.uid == targetUid }
            ?: players.values.firstOrNull { !it.uid.startsWith("bot_") }
            ?: players.values.firstOrNull()
            ?: Player(uid = targetUid, name = "Игрок", role = "CITIZEN", team = "CITIZENS")
    }

    override fun onDestroy() {
        loadingOverlay.destroy()
        super.onDestroy()
        roomListener?.let { GameRepository.removeRoomListener(roomCode, it) }
    }

    companion object {
        const val EXTRA_ROOM_CODE = "extra_room_code"
        const val EXTRA_PLAYER_UID = "extra_player_uid"
    }
}
