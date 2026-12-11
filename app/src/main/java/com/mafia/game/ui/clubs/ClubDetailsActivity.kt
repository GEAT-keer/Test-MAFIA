package com.mafia.game.ui.clubs

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.firebase.database.ValueEventListener
import com.mafia.game.R
import com.mafia.game.data.repository.ClubMember
import com.mafia.game.data.repository.ClubsRepository
import com.mafia.game.data.repository.MafiaClub
import com.mafia.game.ui.base.BaseActivity

class ClubDetailsActivity : BaseActivity() {

    private lateinit var tvClubTitle: TextView
    private lateinit var tvClubCodeMeta: TextView
    private lateinit var tvClubMotto: TextView
    private lateinit var tvClubTablesSummary: TextView
    private lateinit var membersListContainer: LinearLayout
    private lateinit var leaderboardContainer: LinearLayout
    private lateinit var tvClubStatsSummary: TextView
    private lateinit var tvClubUpcomingGame: TextView

    private var clubListener: ValueEventListener? = null
    private var observedClubCode: String? = null
    private var currentClub: MafiaClub? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_club_details)

        applySymmetricInsets(
            rootView = findViewById(R.id.rootClubDetailsLayout),
            topBarView = findViewById(R.id.appBarLayout),
            contentView = findViewById(R.id.contentContainer)
        )

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        toolbar.setNavigationOnClickListener { finish() }

        bindViews()

        val savedCode = intent.getStringExtra(EXTRA_CLUB_CODE)
            ?.takeIf { it.isNotBlank() }
            ?: getSharedPreferences(PREFS_CLUB_SESSION, Context.MODE_PRIVATE)
                .getString(KEY_ACTIVE_CLUB_CODE, null)

        val initialClub = ClubsRepository.getActiveClub()
            ?: savedCode?.let { code ->
                ClubsRepository.getClubs().firstOrNull { it.code.equals(code, ignoreCase = true) }
            }

        if (initialClub != null) {
            currentClub = initialClub
            saveActiveClubCode(initialClub.code)
            renderClubDetails(initialClub)
            startObservingClub(initialClub.code)
        } else if (!savedCode.isNullOrBlank()) {
            saveActiveClubCode(savedCode)
            startObservingClub(savedCode)
        }

        findViewById<MaterialButton>(R.id.btnQuickAddCommunity).setOnClickListener {
            val realMembers = currentClub?.let { ClubsRepository.getClubMembers(it) }.orEmpty()
            Toast.makeText(
                this,
                "Участники сообщества (${realMembers.size}) готовы к добавлению за стол",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onDestroy() {
        observedClubCode?.let { code ->
            clubListener?.let { ClubsRepository.removeClubListener(code, it) }
        }
        clubListener = null
        super.onDestroy()
    }

    private fun saveActiveClubCode(code: String) {
        getSharedPreferences(PREFS_CLUB_SESSION, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_CLUB_CODE, code)
            .apply()
    }

    private fun startObservingClub(code: String) {
        observedClubCode = code
        val uid = ClubsRepository.resolvePlayerUid(this)
        clubListener = ClubsRepository.observeClub(
            code = code,
            currentUid = uid,
            onUpdate = { updated ->
                runOnUiThread {
                    if (updated != null) {
                        currentClub = updated
                        ClubsRepository.setActiveClub(updated.code)
                        saveActiveClubCode(updated.code)
                        renderClubDetails(updated)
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

    private fun bindViews() {
        tvClubTitle = findViewById(R.id.tvClubTitle)
        tvClubCodeMeta = findViewById(R.id.tvClubCodeMeta)
        tvClubMotto = findViewById(R.id.tvClubMotto)
        tvClubTablesSummary = findViewById(R.id.tvClubTablesSummary)
        membersListContainer = findViewById(R.id.membersListContainer)
        leaderboardContainer = findViewById(R.id.leaderboardContainer)
        tvClubStatsSummary = findViewById(R.id.tvClubStatsSummary)
        tvClubUpcomingGame = findViewById(R.id.tvClubUpcomingGame)
    }

    private fun renderClubDetails(activeClub: MafiaClub) {
        val members: List<ClubMember> = ClubsRepository.getClubMembers(activeClub)
        val realCount = members.size

        tvClubTitle.text = activeClub.name
        val roleStr = if (activeClub.isOwner) "Глава клуба" else "Участник"
        tvClubCodeMeta.text =
            "Код: ${activeClub.code} · $realCount/${activeClub.maxMembers} участников · $roleStr"
        tvClubMotto.text = "«${activeClub.motto}» · Атмосфера: ${activeClub.vibeTitle}"
        tvClubTablesSummary.text = ClubsRepository.tablesSummary(activeClub)

        membersListContainer.removeAllViews()
        val inflater = LayoutInflater.from(this)

        if (members.isEmpty()) {
            val emptyView = inflater.inflate(android.R.layout.simple_list_item_1, membersListContainer, false)
            emptyView.findViewById<TextView>(android.R.id.text1).apply {
                text = "Пока нет присоединившихся участников"
                setTextColor(0xFF9CA3AF.toInt())
                textSize = 13f
            }
            membersListContainer.addView(emptyView)
        } else {
            for (m in members) {
                val view = inflater.inflate(android.R.layout.simple_list_item_2, membersListContainer, false)
                val title = view.findViewById<TextView>(android.R.id.text1)
                val subtitle = view.findViewById<TextView>(android.R.id.text2)

                title.text = "${m.name} (${m.tag}) ${if (m.isHead) "★ Глава" else ""}"
                title.setTextColor(0xFFF3F4F6.toInt())
                title.textSize = 14f

                val onlineLabel = if (m.isOnline) "🟢 В сети" else "⚪ Не в сети"
                subtitle.text = "$onlineLabel · Рейтинг: ${m.rating} · Винрейт: ${m.winrate}%"
                subtitle.setTextColor(0xFF9CA3AF.toInt())
                subtitle.textSize = 12f

                membersListContainer.addView(view)
            }
        }

        val sortedMembers = members.sortedByDescending { it.rating }
        leaderboardContainer.removeAllViews()
        if (sortedMembers.isEmpty()) {
            val emptyLeader = inflater.inflate(android.R.layout.simple_list_item_1, leaderboardContainer, false)
            emptyLeader.findViewById<TextView>(android.R.id.text1).apply {
                text = "Рейтинг появится после присоединения игроков"
                setTextColor(0xFFC4C4CE.toInt())
                textSize = 13f
            }
            leaderboardContainer.addView(emptyLeader)
        } else {
            sortedMembers.forEachIndexed { index, m ->
                val view = inflater.inflate(android.R.layout.simple_list_item_2, leaderboardContainer, false)
                val title = view.findViewById<TextView>(android.R.id.text1)
                val subtitle = view.findViewById<TextView>(android.R.id.text2)

                title.text = "#${index + 1} — ${m.name} (${m.tag})"
                title.setTextColor(0xFFE5B94C.toInt())
                title.textSize = 14f

                subtitle.text = "Рейтинг: ${m.rating} очков · Побед: ${m.winrate}%"
                subtitle.setTextColor(0xFFC4C4CE.toInt())
                subtitle.textSize = 12f

                leaderboardContainer.addView(view)
            }
        }

        tvClubStatsSummary.text =
            "Участников в клубе: $realCount/${activeClub.maxMembers} · Целевой размер стола: ${activeClub.preferredTableSize} игроков."

        val evt = activeClub.scheduledEvent
        tvClubUpcomingGame.text = if (evt != null) {
            "Ближайшая игра: ${evt.dateText} в ${evt.timeText}\n${evt.note}"
        } else {
            "Ближайшая игра в календаре не назначена."
        }
    }

    companion object {
        const val EXTRA_CLUB_CODE = "extra_club_code"
        private const val PREFS_CLUB_SESSION = "mafia_club_session_prefs"
        private const val KEY_ACTIVE_CLUB_CODE = "active_club_code"
    }
}