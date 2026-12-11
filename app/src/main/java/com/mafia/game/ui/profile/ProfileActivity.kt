package com.mafia.game.ui.profile

import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.mafia.game.R
import com.mafia.game.data.repository.ProfileRepository
import com.mafia.game.ui.base.BaseActivity

class ProfileActivity : BaseActivity() {

    private var selectedRoleKey: String? = null // null = Все роли
    private var allRoles: List<RoleStat> = emptyList()

    private lateinit var tvWinrate: TextView
    private lateinit var tvGamesCount: TextView
    private lateinit var tvWinsCount: TextView
    private lateinit var tvLossesCount: TextView
    private lateinit var tvDrawsCount: TextView
    private lateinit var statsChartView: StatsChartView
    private lateinit var ivProfileAvatar: ImageView

    private val pickAvatarLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        val saved = AvatarStorage.saveFromUri(this, uri)
        if (saved) {
            AvatarStorage.applyTo(ivProfileAvatar, R.drawable.icon_mafia_game)
            Toast.makeText(this, "Аватарка обновлена", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Не удалось загрузить изображение", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile)

        ivProfileAvatar = findViewById(R.id.ivProfileAvatar)
        AvatarStorage.applyTo(ivProfileAvatar, R.drawable.icon_mafia_game)
        ivProfileAvatar.setOnClickListener {
            pickAvatarLauncher.launch("image/*")
        }

        applySymmetricInsets(
            rootView = findViewById(R.id.rootProfileLayout),
            topBarView = findViewById(R.id.appBarLayout),
            contentView = findViewById(R.id.contentContainer)
        )

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        toolbar.setNavigationOnClickListener { finish() }

        val profile = ProfileRepository.loadProfile(this)
        findViewById<TextView>(R.id.tvPlayerName).text = profile.nickname.ifBlank { "Игрок" }
        findViewById<TextView>(R.id.tvPlayerTag).text = "#39F8CE"
        findViewById<TextView>(R.id.tvAccountStatus).text = "Аккаунт активен"

        tvWinrate = findViewById(R.id.tvWinrate)
        tvGamesCount = findViewById(R.id.tvGamesCount)
        tvWinsCount = findViewById(R.id.tvWinsCount)
        tvLossesCount = findViewById(R.id.tvLossesCount)
        tvDrawsCount = findViewById(R.id.tvDrawsCount)
        statsChartView = findViewById(R.id.statsChartView)
    }

    override fun onResume() {
        super.onResume()
        val profile = ProfileRepository.loadProfile(this)
        findViewById<TextView>(R.id.tvPlayerName).text = profile.nickname.ifBlank { "Игрок" }
        allRoles = ProfileRepository.loadRoleStats(this)
        setupRoleFilters(findViewById(R.id.chipGroupFilters))
        refreshUi()
    }

    private fun setupRoleFilters(chipGroup: ChipGroup) {
        chipGroup.removeAllViews()

        val allChip = createRoleChip(title = "Все роли", isChecked = (selectedRoleKey == null))
        allChip.setOnClickListener {
            selectedRoleKey = null
            refreshUi()
        }
        chipGroup.addView(allChip)

        allRoles.forEach { role ->
            val chip = createRoleChip(title = role.title, isChecked = (selectedRoleKey == role.key))
            chip.setOnClickListener {
                selectedRoleKey = role.key
                refreshUi()
            }
            chipGroup.addView(chip)
        }
    }

    private fun createRoleChip(title: String, isChecked: Boolean): Chip {
        return Chip(this).apply {
            text = title
            isCheckable = true
            this.isChecked = isChecked
            setTextColor(Color.parseColor("#F3F4F6"))
            chipBackgroundColor = ColorStateList.valueOf(Color.parseColor("#17191F"))
            chipStrokeColor = ColorStateList.valueOf(Color.parseColor("#E5B94C"))
            chipStrokeWidth = 1f * resources.displayMetrics.density
        }
    }

    private fun refreshUi() {
        val visibleRoles = if (selectedRoleKey == null) {
            allRoles
        } else {
            allRoles.filter { it.key == selectedRoleKey }
        }

        val games = visibleRoles.sumOf { it.games }
        val wins = visibleRoles.sumOf { it.wins }
        val losses = visibleRoles.sumOf { it.losses }
        val draws = visibleRoles.sumOf { it.draws }

        val decisiveTotal = wins + losses + draws
        val winrate = if (decisiveTotal == 0) 0 else ((wins.toFloat() / decisiveTotal) * 100).toInt()

        tvGamesCount.text = games.toString()
        tvWinsCount.text = wins.toString()
        tvLossesCount.text = losses.toString()
        tvDrawsCount.text = draws.toString()
        tvWinrate.text = "Винрейт: $winrate%"

        val safeDenom = decisiveTotal.coerceAtLeast(1)
        val winPct = (wins.toFloat() / safeDenom) * 100f
        val lossPct = (losses.toFloat() / safeDenom) * 100f
        val drawPct = (draws.toFloat() / safeDenom) * 100f
        val effPct = winrate.toFloat()

        statsChartView.setBars(
            listOf(
                ChartBarData("Доля побед", winPct, Color.parseColor("#34D399")),
                ChartBarData("Доля поражений", lossPct, Color.parseColor("#F87171")),
                ChartBarData("Доля ничьих", drawPct, Color.parseColor("#FBBF24")),
                ChartBarData("Эффективность", effPct, Color.parseColor("#E5B94C"))
            )
        )
    }
}
