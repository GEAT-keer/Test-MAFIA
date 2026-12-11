package com.mafia.game.ui.rules

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.appbar.MaterialToolbar
import com.mafia.game.R
import com.mafia.game.ui.base.BaseActivity

data class RoleRuleItem(
    val title: String,
    val team: String,
    val details: String
)

class RulesActivity : BaseActivity() {

    private lateinit var rolesAccordionContainer: LinearLayout

    private val roles = listOf(
        RoleRuleItem(
            title = "Дон Мафии",
            team = "Команда: Мафия (Тёмная сторона)",
            details = "• Ночное действие: Возглавляет мафиозный клан, принимает окончательное решение о ночном выстреле или может искать Комиссара.\n• Цель: Уничтожить всех мирных жителей и занять город.\n• Совет: Действуйте скрытно в первые дни, создавайте видимость мирного защитника на дневных голосованиях."
        ),
        RoleRuleItem(
            title = "Мафия",
            team = "Команда: Мафия (Тёмная сторона)",
            details = "• Ночное действие: Помогает Дону в ночных устранениях мирных игроков.\n• Цель: Синхронно голосовать с Доном и защищать его от подозрений днем.\n• Совет: Поддерживайте аргументы Дона, но не сливайтесь с ним полностью, чтобы не вызывать подозрений у Комиссара."
        ),
        RoleRuleItem(
            title = "Комиссар (Детектив)",
            team = "Команда: Мирные жители (Светлая сторона)",
            details = "• Ночное действие: Проверяет одного из игроков на причастность к мафии.\n• Цель: Найти всю мафию и убедить город проголосовать против них.\n• Совет: Не раскрывайте свою роль слишком рано, иначе мафия устранит вас первой же ночью."
        ),
        RoleRuleItem(
            title = "Доктор",
            team = "Команда: Мирные жители (Светлая сторона)",
            details = "• Ночное действие: Выбирает игрока (включая себя), которого будет лечить этой ночью от покушения мафии.\n• Цель: Сохранять ключевых игроков и Комиссара в живых.\n• Совет: Старайтесь предугадать, кого именно попытается атаковать мафия в текущем раунде."
        ),
        RoleRuleItem(
            title = "Мирный житель",
            team = "Команда: Мирные жители (Светлая сторона)",
            details = "• Ночное действие: Спит и набирается сил для дневного обсуждения.\n• Цель: Вычислить мафию по речам, поведению и логике голосования.\n• Ваша сила в единстве и активном голосовании на дневном суде."
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_rules)

        applySymmetricInsets(
            rootView = findViewById(R.id.rootRulesLayout),
            topBarView = findViewById(R.id.appBarLayout),
            contentView = findViewById(R.id.contentContainer)
        )

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        toolbar.setNavigationOnClickListener { finish() }

        rolesAccordionContainer = findViewById(R.id.rolesAccordionContainer)
        renderAccordion()
    }

    private fun renderAccordion() {
        rolesAccordionContainer.removeAllViews()
        val inflater = LayoutInflater.from(this)

        for (role in roles) {
            val cardView = inflater.inflate(R.layout.item_role_accordion, rolesAccordionContainer, false)
            val tvTitle = cardView.findViewById<TextView>(R.id.tvRoleTitle)
            val tvTeam = cardView.findViewById<TextView>(R.id.tvRoleTeam)
            val tvDesc = cardView.findViewById<TextView>(R.id.tvRoleDescription)
            val ivArrow = cardView.findViewById<ImageView>(R.id.ivArrow)
            val headerLayout = cardView.findViewById<LinearLayout>(R.id.headerLayout)

            tvTitle.text = role.title
            tvTeam.text = role.team
            tvDesc.text = role.details

            var isExpanded = false
            headerLayout.setOnClickListener {
                isExpanded = !isExpanded
                tvDesc.visibility = if (isExpanded) View.VISIBLE else View.GONE
                ivArrow.rotation = if (isExpanded) 90f else 0f
            }

            rolesAccordionContainer.addView(cardView)
        }
    }
}
