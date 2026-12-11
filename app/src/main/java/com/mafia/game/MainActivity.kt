package com.mafia.game

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.core.view.GravityCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.transition.TransitionManager
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.firebase.database.ValueEventListener
import com.mafia.game.data.model.GameRoom
import com.mafia.game.data.model.Player
import com.mafia.game.data.repository.ClubMember
import com.mafia.game.data.repository.ClubsRepository
import com.mafia.game.data.repository.GameRepository
import com.mafia.game.data.repository.MafiaClub
import com.mafia.game.data.repository.ProfileRepository
import com.mafia.game.databinding.ActivityMainBinding
import com.mafia.game.ui.base.BaseActivity
import com.mafia.game.ui.friends.FriendsActivity
import com.mafia.game.ui.profile.AvatarStorage
import com.mafia.game.ui.profile.ProfileActivity
import com.mafia.game.ui.clubs.ClubsActivity
import com.mafia.game.ui.about.AboutActivity
import com.mafia.game.ui.notifications.NotificationsActivity
import com.mafia.game.ui.rules.RulesActivity
import com.mafia.game.ui.view.MafiaLoadingOverlay
import com.mafia.game.ui.common.MafiaMotion
import com.mafia.game.ui.game.RoleRevealActivity

class MainActivity : BaseActivity() {

    private lateinit var binding: ActivityMainBinding
    private val loadingOverlay by lazy { MafiaLoadingOverlay(this) }

    private var currentUid: String? = null
    private var currentRoomCode: String? = null
    private var roomListener: ValueEventListener? = null
    private var lastObservedRoom: GameRoom? = null
    private var gameScreenOpened = false
    private var selectedDrawerId = R.id.nav_home
    private var isPlayerOnline = false
    private var selectedMaxPlayers = 12

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val profile = ProfileRepository.loadProfile(this)
        val openedFromRegistration = intent.getBooleanExtra(
            RegistrationActivity.EXTRA_FROM_REGISTRATION,
            false
        )
        val shouldAutoEnter = ProfileRepository.isRememberMeEnabled(this) || openedFromRegistration

        if (!profile.isRegistered || profile.nickname.isBlank() || !shouldAutoEnter) {
            startActivity(Intent(this, RegistrationActivity::class.java))
            finish()
            return
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applySymmetricInsets(
            rootView = binding.drawerLayout,
            topBarView = binding.topHeaderBar,
            contentView = binding.contentPanelsContainer
        )

        if (savedInstanceState != null) {
            currentRoomCode = savedInstanceState.getString(STATE_ROOM_CODE)
            selectedDrawerId = savedInstanceState.getInt(
                STATE_DRAWER_ID,
                R.id.nav_home
            )
            selectedMaxPlayers = savedInstanceState.getInt(
                STATE_MAX_PLAYERS,
                12
            )
        }

        resolveActiveUid()
        setupToolbarAndDrawer()
        setupSeatSelector()
        setupBackNavigation()
        bindProfileHeader()
        updateOnlineIndicator(false)
        setupClickListeners()
        connectPlayer()
    }

    override fun onResume() {
        AvatarStorage.applyTo(binding.ivUserAvatar, R.drawable.icon_mafia_game)
        super.onResume()
        gameScreenOpened = false
        resolveActiveUid()
        bindProfileHeader()
        updateOnlineIndicator(isPlayerOnline)
        binding.navView.setCheckedItem(selectedDrawerId)

        val activeClub = ClubsRepository.getActiveClub()
        if (activeClub != null) {
            binding.btnQuickAddCommunity.visibility = View.VISIBLE
        } else {
            binding.btnQuickAddCommunity.visibility = View.GONE
        }
    }

    override fun onDestroy() {
        loadingOverlay.destroy()
        currentRoomCode?.let { code ->
            roomListener?.let {
                GameRepository.removeRoomListener(code, it)
            }
        }
        roomListener = null
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_ROOM_CODE, currentRoomCode)
        outState.putInt(STATE_DRAWER_ID, selectedDrawerId)
        outState.putInt(STATE_MAX_PLAYERS, selectedMaxPlayers)
    }

    private fun setupToolbarAndDrawer() {
        setSupportActionBar(binding.topToolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(false)
        supportActionBar?.setDisplayShowTitleEnabled(false)
        binding.topToolbar.navigationIcon = null

        binding.navView.setCheckedItem(selectedDrawerId)
        binding.navView.setNavigationItemSelectedListener { item ->
            handleDrawerSelection(item.itemId)
            binding.drawerLayout.closeDrawer(GravityCompat.START)
            true
        }
    }

    private fun setupSeatSelector() {
        val checkedId = when (selectedMaxPlayers) {
            6 -> R.id.btnSeats6
            8 -> R.id.btnSeats8
            else -> R.id.btnSeats12
        }
        binding.toggleSeatLimit.check(checkedId)
        updateSeatSummaryText()

        binding.toggleSeatLimit.addOnButtonCheckedListener { _, checkedButtonId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            selectedMaxPlayers = when (checkedButtonId) {
                R.id.btnSeats6 -> 6
                R.id.btnSeats8 -> 8
                else -> 12
            }
            updateSeatSummaryText()
        }
    }

    private fun updateSeatSummaryText() {
        binding.tvTableSummary.text =
            "Стол на $selectedMaxPlayers игроков · Минимум 5 для старта · Код комнаты выдаётся автоматически."
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    when {
                        binding.drawerLayout.isDrawerOpen(GravityCompat.START) -> {
                            binding.drawerLayout.closeDrawer(GravityCompat.START)
                        }

                        currentRoomCode != null -> {
                            leaveCurrentRoom()
                        }

                        else -> {
                            isEnabled = false
                            onBackPressedDispatcher.onBackPressed()
                        }
                    }
                }
            }
        )
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_toolbar_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_friends -> {
                startActivity(Intent(this, FriendsActivity::class.java))
                true
            }

            R.id.action_clubs -> {
                startActivity(Intent(this, ClubsActivity::class.java))
                true
            }

            R.id.action_notifications -> {
                startActivity(Intent(this, NotificationsActivity::class.java))
                true
            }

            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun handleDrawerSelection(itemId: Int) {
        selectedDrawerId = itemId

        when (itemId) {
            R.id.nav_home -> Unit

            R.id.nav_profile -> {
                openProfileScreen()
            }

            R.id.nav_roles -> {
                startActivity(Intent(this, RulesActivity::class.java))
            }

            R.id.nav_about -> {
                startActivity(Intent(this, AboutActivity::class.java))
            }
        }
    }

    private fun bindProfileHeader() {
        val profile = ProfileRepository.loadProfile(this)
        val passedNick = intent.getStringExtra(
            RegistrationActivity.EXTRA_REGISTERED_NICKNAME
        )

        val displayNick = profile.nickname.ifBlank { passedNick.orEmpty() }
        val activeUid = resolveActiveUid()
        val playerTag = buildPlayerTag(activeUid, displayNick)

        MafiaMotion.bindLogoBreathing(binding.ivUserAvatar)

        if (binding.navView.headerCount > 0) {
            val headerView = binding.navView.getHeaderView(0)
            headerView?.findViewById<TextView>(R.id.navHeaderNickname)?.text = displayNick
            headerView?.findViewById<TextView>(R.id.navHeaderStyle)?.text = playerTag
        }
    }

    private fun updateOnlineIndicator(online: Boolean) {
        isPlayerOnline = online
        binding.vOnlineStatus.setBackgroundResource(
            if (online) R.drawable.bg_status_dot_online else R.drawable.bg_status_dot_offline
        )
        MafiaMotion.bindOnlinePulse(binding.vOnlineStatus, online)
    }

    private fun buildPlayerTag(uid: String?, nickname: String): String {
        val seed = uid?.takeIf { it.isNotBlank() }
            ?: nickname.ifBlank { "PLAYER" }
        val code = seed.hashCode()
            .toUInt()
            .toString(36)
            .uppercase()
            .take(6)
            .padEnd(6, '0')
        return "Игрок #$code"
    }

    private fun resolveActiveUid(): String {
        currentUid?.takeIf { it.isNotBlank() }?.let { return it }
        val deviceId = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ANDROID_ID
        ).orEmpty().ifBlank { "guest_device" }
        return "local_$deviceId".also { currentUid = it }
    }

    private fun connectPlayer() {
        loadingOverlay.show("Установка связи с синдикатом…")
        binding.vOnlineStatus.postDelayed({
            loadingOverlay.hide()
            updateOnlineIndicator(true)
        }, 700)
    }

    private fun leaveCurrentRoom() {
        currentRoomCode?.let { code ->
            val uid = resolveActiveUid()
            loadingOverlay.show("Покидаем стол…")
            GameRepository.leaveRoom(code, uid) { _ ->
                runOnUiThread {
                    loadingOverlay.hide()
                    currentRoomCode = null
                    TransitionManager.beginDelayedTransition(binding.contentPanelsContainer)
                    binding.lobbyPanel.visibility = View.GONE
                    binding.homePanel.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun openProfileScreen() {
        startActivity(Intent(this, ProfileActivity::class.java))
    }

    private fun setActionButtonsEnabled(enabled: Boolean) {
        binding.btnCreateRoom.isEnabled = enabled
        binding.btnJoinRoom.isEnabled = enabled
    }

    private fun openLobby(code: String) {
        currentRoomCode = code
        TransitionManager.beginDelayedTransition(binding.contentPanelsContainer)
        binding.homePanel.visibility = View.GONE
        binding.lobbyPanel.visibility = View.VISIBLE
        binding.tvRoomCode.text = "Код комнаты: $code"
        MafiaMotion.fadeInSlide(binding.lobbyPanel)

        val activeClub = ClubsRepository.getActiveClub()
        if (activeClub != null) {
            binding.btnQuickAddCommunity.visibility = View.VISIBLE
            MafiaMotion.applyClickEffect(binding.btnQuickAddCommunity)
            binding.btnQuickAddCommunity.setOnClickListener {
                showCommunityMembersDialog(activeClub)
            }
        } else {
            binding.btnQuickAddCommunity.visibility = View.GONE
        }

        binding.rvLobbyPlayers.layoutManager = LinearLayoutManager(this)

        roomListener = GameRepository.observeRoom(
            code = code,
            callback = { room ->
                runOnUiThread {
                    if (room == null) return@runOnUiThread
                    lastObservedRoom = room

                    val statusText = when (room.status) {
                        "waiting" -> "Ожидание участников за столом"
                        "night" -> "Идёт Ночной ход"
                        "day" -> "Идёт Дневной суд"
                        "finished" -> "Партия завершена"
                        else -> room.status
                    }
                    binding.tvPlayerCount.text = "$statusText • Мест: ${room.players.size}/${room.maxPlayers}"

                    val sortedPlayers = room.players.values.sortedBy { it.joinedAt }
                    binding.rvLobbyPlayers.adapter = LobbyPlayersAdapter(sortedPlayers)

                    val canStart = room.players.size >= 5
                    binding.btnStartGame.isEnabled = canStart
                    if (canStart) {
                        MafiaMotion.bindGoldenPulseGlow(binding.btnStartGame)
                    }

                    if (room.status == "night" || room.status == "day") {
                        if (!gameScreenOpened) {
                            gameScreenOpened = true
                            val intent = Intent(this, RoleRevealActivity::class.java).apply {
                                putExtra(RoleRevealActivity.EXTRA_ROOM_CODE, code)
                                putExtra(RoleRevealActivity.EXTRA_PLAYER_UID, resolveActiveUid())
                            }
                            startActivity(intent)
                        }
                    }
                }
            },
            onError = { err ->
                runOnUiThread {
                    Toast.makeText(this, err, Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    private fun showCommunityMembersDialog(club: MafiaClub) {
        val dialog = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.layout_community_members_dialog, null)
        dialog.setContentView(view)

        val rv = view.findViewById<RecyclerView>(R.id.rvCommunityMembers)
        rv.layoutManager = LinearLayoutManager(this)

        val members = ClubsRepository.getClubMembers(club)
        rv.adapter = CommunityMembersAdapter(members) { member ->
            val roomCode = currentRoomCode ?: return@CommunityMembersAdapter
            val memberUid = "club_member_${member.tag.replace("#", "")}"
            GameRepository.joinRoom(roomCode, memberUid, member.name) { res ->
                runOnUiThread {
                    res.onSuccess {
                        Toast.makeText(this, "Участник ${member.name} (${member.tag}) приглашён за стол!", Toast.LENGTH_SHORT).show()
                        dialog.dismiss()
                    }.onFailure { err ->
                        Toast.makeText(this, err.message ?: "Ошибка добавления участника", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        dialog.show()
    }

    private class LobbyPlayersAdapter(
        private val players: List<Player>
    ) : RecyclerView.Adapter<LobbyPlayersAdapter.ViewHolder>() {

        class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val ivAvatar: ImageView = view.findViewById(R.id.ivLobbyAvatar)
            val tvName: TextView = view.findViewById(R.id.tvLobbyPlayerName)
            val tvBadge: TextView = view.findViewById(R.id.tvLobbyPlayerBadge)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_lobby_player, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val player = players[position]
            holder.tvName.text = "Слот #${position + 1} — ${player.name}"
            val badge = when {
                player.isHost -> "★ Ведущий стола"
                player.uid.startsWith("club_member_") -> "Сообщество (Клуб)"
                else -> "Гражданин города (В сети)"
            }
            holder.tvBadge.text = badge
            AvatarStorage.applyTo(holder.ivAvatar, R.drawable.icon_mafia_game)
        }

        override fun getItemCount(): Int = players.size
    }

    private class CommunityMembersAdapter(
        private val items: List<ClubMember>,
        private val onMemberClick: (ClubMember) -> Unit
    ) : RecyclerView.Adapter<CommunityMembersAdapter.ViewHolder>() {

        class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val tvName: TextView = view.findViewById(R.id.tvMemberName)
            val tvMeta: TextView = view.findViewById(R.id.tvMemberMeta)
            val tvStatus: TextView = view.findViewById(R.id.tvMemberStatus)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_community_member, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val member = items[position]
            holder.tvName.text = "${member.name} ${if (member.isHead) "★" else ""}"
            holder.tvMeta.text = "${member.tag} · Рейтинг: ${member.rating} · Винрейт: ${member.winrate}%"
            if (member.isOnline) {
                holder.tvStatus.text = "🟢 В сети"
                holder.tvStatus.setTextColor(0xFF34D399.toInt())
            } else {
                holder.tvStatus.text = "⚪ Не в сети"
                holder.tvStatus.setTextColor(0xFF9CA3AF.toInt())
            }
            holder.itemView.setOnClickListener { onMemberClick(member) }
        }

        override fun getItemCount(): Int = items.size
    }

    private fun setupClickListeners() {
        MafiaMotion.applyClickEffect(binding.btnCreateRoom)
        MafiaMotion.applyClickEffect(binding.btnJoinRoom)
        MafiaMotion.applyClickEffect(binding.btnStartGame)
        MafiaMotion.applyClickEffect(binding.btnLeaveRoom)

        binding.avatarContainer.setOnClickListener {
            openProfileScreen()
        }
        binding.btnLeaveRoom.setOnClickListener {
            leaveCurrentRoom()
        }
        binding.btnCreateRoom.setOnClickListener {
            val uid = resolveActiveUid()
            val playerName = ProfileRepository.loadProfile(this).nickname.trim()
                .ifBlank { "Игрок" }

            setActionButtonsEnabled(false)
            loadingOverlay.show("Создание закрытого стола…")

            GameRepository.createRoom(uid, playerName, selectedMaxPlayers) { result ->
                runOnUiThread {
                    loadingOverlay.hide()
                    setActionButtonsEnabled(true)

                    result.onSuccess { code ->
                        openLobby(code)
                    }.onFailure { error ->
                        Toast.makeText(
                            this,
                            error.message ?: "Ошибка создания комнаты",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }

        binding.btnJoinRoom.setOnClickListener {
            val uid = resolveActiveUid()
            val playerName = ProfileRepository.loadProfile(this).nickname.trim()
                .ifBlank { "Игрок" }
            val code = binding.etRoomCode.text.toString().trim().uppercase()

            if (code.length < 4) {
                Toast.makeText(this, "Введите корректный код комнаты", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            setActionButtonsEnabled(false)
            loadingOverlay.show("Подключение к столу…")

            GameRepository.joinRoom(code, uid, playerName) { result ->
                runOnUiThread {
                    loadingOverlay.hide()
                    setActionButtonsEnabled(true)

                    result.onSuccess {
                        openLobby(code)
                    }.onFailure { error ->
                        Toast.makeText(
                            this,
                            error.message ?: "Ошибка подключения к комнате",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }

        binding.btnStartGame.setOnClickListener {
            val code = currentRoomCode ?: return@setOnClickListener
            GameRepository.startGame(code) { result ->
                result.onFailure { error ->
                    runOnUiThread {
                        Toast.makeText(this, error.message ?: "Не удалось начать игру", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    companion object {
        private const val STATE_ROOM_CODE = "state_room_code"
        private const val STATE_DRAWER_ID = "state_drawer_id"
        private const val STATE_MAX_PLAYERS = "state_max_players"
    }
}