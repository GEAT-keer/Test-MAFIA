package com.mafia.game.ui.clubs

import android.os.Bundle
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.mafia.game.R
import com.mafia.game.data.repository.ClubsRepository
import com.mafia.game.ui.base.BaseActivity

data class ClubMember(
    val name: String,
    val tag: String,
    val isHead: Boolean,
    val isOnline: Boolean,
    val rating: Int,
    val winrate: Int
)

class ClubDetailsActivity : BaseActivity() {

    private lateinit var tvClubTitle: TextView
    private lateinit var tvClubCodeMeta: TextView
    private lateinit var tvClubMotto: TextView
    private lateinit var tvClubTablesSummary: TextView
    private lateinit var membersListContainer: LinearLayout
    private lateinit var leaderboardContainer: LinearLayout
    private lateinit var tvClubStatsSummary: TextView
    private lateinit var tvClubUpcomingGame: TextView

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
        renderClubDetails()

        findViewById<MaterialButton>(R.id.btnQuickAddCommunity).setOnClickListener {
            val activeClub = ClubsRepository.getActiveClub()
            val count = activeClub?.currentMembers ?: 5
            Toast.makeText(this, "Участники сообщества ($count) добавлены за игровой стол!", Toast.LENGTH_SHORT).show()
        }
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

    private fun renderClubDetails() {
        val activeClub = ClubsRepository.getActiveClub() ?: return

        tvClubTitle.text = activeClub.name
        val roleStr = if (activeClub.isOwner) "Глава клуба" else "Участник"
        tvClubCodeMeta.text = "Код: ${activeClub.code} · ${activeClub.currentMembers}/${activeClub.maxMembers} участников · $roleStr"
        tvClubMotto.text = "«${activeClub.motto}» · Атмосфера: ${activeClub.vibeTitle}"
        tvClubTablesSummary.text = ClubsRepository.tablesSummary(activeClub)

        val members = generateMockMembers(activeClub.currentMembers)

        membersListContainer.removeAllViews()
        val inflater = LayoutInflater.from(this)
        for (m in members) {
            val view = inflater.inflate(android.R.layout.simple_list_item_2, membersListContainer, false)
            val title = view.findViewById<TextView>(android.R.id.text1)
            val subtitle = view.findViewById<TextView>(android.R.id.text2)

            title.text = "${m.name} (${m.tag}) ${if (m.isHead) "★ Глава" else ""}"
            title.setTextColor(0xFFF3F4F6.toInt())
            title.textSize = 14f

            val statusText = if (m.isOnline) "🟢 В сети · Рейтинг: ${m.rating} · Винрейт: ${m.winrate}%" else "⚪ Не в сети · Рейтинг: ${m.rating} · Винрейт: ${m.winrate}%"
            subtitle.text = statusText
            subtitle.setTextColor(0xFF9CA3AF.toInt())
            subtitle.textSize = 12f

            membersListContainer.addView(view)
        }

        val sortedMembers = members.sortedByDescending { it.rating }
        leaderboardContainer.removeAllViews()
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

        tvClubStatsSummary.text = "Сыграно матчей под эгидой клуба: 142 · Побед мира: 58% · Побед мафии: 42%\nСредний состав стола: ${activeClub.preferredTableSize} игроков."

        val evt = activeClub.scheduledEvent
        tvClubUpcomingGame.text = if (evt != null) {
            "Ближайшая игра: ${evt.dateText} в ${evt.timeText}\n${evt.note}"
        } else {
            "Ближайшая игра в календаре не назначена."
        }
    }

    private fun generateMockMembers(count: Int): List<ClubMember> {
        val names = listOf("Ильхам", "Алексей", "Максим", "Елена", "Дмитрий", "София", "Артур", "Виктор", "Ольга", "Тимур", "Иван", "Анна", "Сергей", "Кристина", "Павел", "Марина", "Денис", "Юлия", "Роман", "Екатерина")
        val tags = listOf("39F8CE", "7A4K9X", "1B2C3D", "99F1A2", "88E4B1", "55C3D2", "77A1F9", "44B2E8", "33D9C4", "22E8B5", "11F7A6", "66C8D3", "55B9E4", "44A2F1", "33F3C2", "22C1D4", "11B5E6", "99A9F8", "88D2C3", "77E4B5")
        val list = mutableListOf<ClubMember>()
        for (i in 0 until count.coerceAtMost(names.size)) {
            list.add(
                ClubMember(
                    name = names[i],
                    tag = "#${tags[i]}",
                    isHead = (i == 0),
                    isOnline = (i % 3 == 0 || i == 0),
                    rating = 1200 + (19 - i) * 35 + (i * 12) % 40,
                    winrate = 45 + (i * 7) % 35
                )
            )
        }
        return list
    }
}
