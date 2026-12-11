package com.mafia.game.ui.profile

import android.os.Bundle
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.mafia.game.R
import com.mafia.game.data.repository.ProfileRepository
import com.mafia.game.ui.base.BaseActivity

data class ShopItem(
    val id: String,
    val title: String,
    val description: String,
    val price: Int,
    val type: String // WEAPON, COLOR
)

data class AchievementDef(
    val id: String,
    val title: String,
    val description: String,
    val tier: String, // Бронза, Серебро, Золото
    val isUnlocked: Boolean
)

class RpgShopActivity : BaseActivity() {

    private lateinit var tvPlayerCoins: TextView
    private lateinit var shopItemsContainer: LinearLayout
    private lateinit var achievementsContainer: LinearLayout

    private val shopProducts = listOf(
        ShopItem("weapon_pistol", "Бесшумный пистолет", "Урон в игре: 75 HP (выше стандартного револьвера)", 250, "WEAPON"),
        ShopItem("weapon_thompson", "Томпсон Синдиката", "Урон в игре: 100 HP (мощное оружие Дона)", 500, "WEAPON"),
        ShopItem("color_gold", "Золотой ник", "Эксклюзивный золотой цвет псевдонима в лобби и чатах", 300, "COLOR"),
        ShopItem("color_ruby", "Рубиновый ник", "Кроваво-красный цвет псевдонима", 300, "COLOR"),
        ShopItem("color_emerald", "Изумрудный ник", "Зелёный неоновый цвет псевдонима", 300, "COLOR")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_rpg_shop)

        applySymmetricInsets(
            rootView = findViewById(R.id.rootRpgShopLayout),
            topBarView = findViewById(R.id.appBarLayout),
            contentView = findViewById(R.id.contentContainer)
        )

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        toolbar.setNavigationOnClickListener { finish() }

        tvPlayerCoins = findViewById(R.id.tvPlayerCoins)
        shopItemsContainer = findViewById(R.id.shopItemsContainer)
        achievementsContainer = findViewById(R.id.achievementsContainer)

        findViewById<MaterialButton>(R.id.btnClaimBonus).setOnClickListener {
            ProfileRepository.addCoins(this, 100)
            renderUi()
            Toast.makeText(this, "Получен бонус +100 монет синдиката!", Toast.LENGTH_SHORT).show()
        }

        renderUi()
    }

    private fun renderUi() {
        val profile = ProfileRepository.loadProfile(this)
        tvPlayerCoins.text = "🪙 ${profile.coins} монет"

        // Render Shop
        shopItemsContainer.removeAllViews()
        val inflater = LayoutInflater.from(this)

        for (item in shopProducts) {
            val isOwned = when (item.type) {
                "WEAPON" -> profile.equippedWeapon == item.id
                "COLOR" -> profile.nicknameColor == when (item.id) {
                    "color_gold" -> "#E5B94C"
                    "color_ruby" -> "#F87171"
                    "color_emerald" -> "#34D399"
                    else -> "#F3F4F6"
                }
                else -> false
            }

            val card = createCard(inflater, shopItemsContainer)
            val titleView = card.findViewById<TextView>(android.R.id.text1)
            val subView = card.findViewById<TextView>(android.R.id.text2)

            titleView.text = "${item.title} — ${item.price} 🪙"
            titleView.setTextColor(0xFFF3F4F6.toInt())
            titleView.textSize = 15f

            subView.text = if (isOwned) "✓ Куплено / Экипировано" else item.description
            subView.setTextColor(if (isOwned) 0xFF34D399.toInt() else 0xFF9CA3AF.toInt())
            subView.textSize = 12f

            card.setOnClickListener {
                if (isOwned) {
                    Toast.makeText(this, "Предмет уже экипирован", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                if (profile.coins >= item.price) {
                    val newCoins = profile.coins - item.price
                    val updated = when (item.type) {
                        "WEAPON" -> profile.copy(coins = newCoins, equippedWeapon = item.id)
                        "COLOR" -> profile.copy(
                            coins = newCoins,
                            nicknameColor = when (item.id) {
                                "color_gold" -> "#E5B94C"
                                "color_ruby" -> "#F87171"
                                "color_emerald" -> "#34D399"
                                else -> "#F3F4F6"
                            }
                        )
                        else -> profile
                    }
                    ProfileRepository.saveFullProfile(this, updated)
                    renderUi()
                    Toast.makeText(this, "Приобретено: ${item.title}", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Недостаточно монет синдиката", Toast.LENGTH_SHORT).show()
                }
            }

            shopItemsContainer.addView(card)
        }

        // Render Achievements
        achievementsContainer.removeAllViews()
        val achievements = listOf(
            AchievementDef("ach_first", "Первый ночной выход", "Сыграть свою первую партию в Мафию", "Бронза", profile.totalGames >= 1),
            AchievementDef("ach_wins_3", "Холодный расчёт", "Одержать 3 победы за любую из сторон", "Серебро", profile.wins >= 3),
            AchievementDef("ach_wins_10", "Хозяин стола", "Одержать 10 побед в партиях синдиката", "Золото", profile.wins >= 10),
            AchievementDef("ach_veteran", "Ветеран Ночи", "Провести более 20 матчей в игре", "Золото", profile.totalGames >= 20)
        )

        for (ach in achievements) {
            val card = createCard(inflater, achievementsContainer)
            val titleView = card.findViewById<TextView>(android.R.id.text1)
            val subView = card.findViewById<TextView>(android.R.id.text2)

            val badge = when (ach.tier) {
                "Золото" -> "🏆 [ЗОЛОТО]"
                "Серебро" -> "🥈 [СЕРЕБРО]"
                else -> "🥉 [БРОНЗА]"
            }

            titleView.text = "$badge ${ach.title}"
            titleView.setTextColor(if (ach.isUnlocked) 0xFFE5B94C.toInt() else 0xFFF3F4F6.toInt())
            titleView.textSize = 14f

            subView.text = "${ach.description} · ${if (ach.isUnlocked) "Открыто ✓" else "В процессе..."}"
            subView.setTextColor(if (ach.isUnlocked) 0xFF34D399.toInt() else 0xFF9CA3AF.toInt())
            subView.textSize = 12f

            achievementsContainer.addView(card)
        }
    }

    private fun createCard(inflater: LayoutInflater, parent: LinearLayout): MaterialCardView {
        val wrapper = MaterialCardView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 10
            }
            radius = 14f * resources.displayMetrics.density
            setCardBackgroundColor(0xFF17191F.toInt())
            strokeWidth = (1f * resources.displayMetrics.density).toInt()
            strokeColor = 0xFF2B2F3A.toInt()
        }

        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (14f * resources.displayMetrics.density).toInt()
            setPadding(pad, pad, pad, pad)
        }

        val title = TextView(this).apply {
            id = android.R.id.text1
            setTextColor(0xFFF3F4F6.toInt())
            textSize = 14f
        }
        val sub = TextView(this).apply {
            id = android.R.id.text2
            setTextColor(0xFF9CA3AF.toInt())
            textSize = 12f
            setPadding(0, 4, 0, 0)
        }

        inner.addView(title)
        inner.addView(sub)
        wrapper.addView(inner)
        return wrapper
    }
}
