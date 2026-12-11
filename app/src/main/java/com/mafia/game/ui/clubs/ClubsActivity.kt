package com.mafia.game.ui.clubs

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.ChipGroup
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.database.ValueEventListener
import com.mafia.game.R
import com.mafia.game.data.repository.ClubsRepository
import com.mafia.game.data.repository.MafiaClub
import com.mafia.game.ui.base.BaseActivity
import java.util.Calendar
import java.util.Locale

class ClubsActivity : BaseActivity() {

    private lateinit var groupClubSelection: View
    private lateinit var groupCreateClubForm: View
    private lateinit var groupJoinClubForm: View
    private lateinit var groupActiveClubCard: View

    private lateinit var etJoinClubCode: TextInputEditText
    private lateinit var etClubName: TextInputEditText
    private lateinit var etClubMotto: TextInputEditText
    private lateinit var chipGroupEmblem: ChipGroup
    private lateinit var chipGroupVibe: ChipGroup
    private lateinit var tvMaxMembersLabel: TextView
    private lateinit var sliderMaxMembers: Slider
    private lateinit var switchAutoSplit: MaterialSwitch

    private lateinit var tvActiveClubTitle: TextView
    private lateinit var tvActiveClubMeta: TextView
    private lateinit var tvActiveClubMotto: TextView
    private lateinit var tvActiveClubTables: TextView
    private lateinit var tvScheduledGame: TextView
    private lateinit var etEventNote: TextInputEditText
    private lateinit var btnPickDate: MaterialButton
    private lateinit var btnPickTime: MaterialButton

    private var selectedDateText: String = ""
    private var selectedTimeText: String = "20:30"
    private var activeClubListener: ValueEventListener? = null
    private var observedCode: String? = null
    private var currentActiveClub: MafiaClub? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private var resetCreateButtonRunnable: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_clubs)

        applySymmetricInsets(
            rootView = findViewById(R.id.rootClubsLayout),
            topBarView = findViewById(R.id.appBarLayout),
            contentView = findViewById(R.id.contentContainer)
        )

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        toolbar.setNavigationOnClickListener { finish() }

        initDefaultDate()
        bindViews()
        setupListeners()
        renderAll()
        syncActiveClubListener()
    }

    override fun onResume() {
        super.onResume()
        renderAll()
        syncActiveClubListener()
    }

    override fun onDestroy() {
        resetCreateButtonRunnable?.let { mainHandler.removeCallbacks(it) }
        observedCode?.let { code ->
            activeClubListener?.let { ClubsRepository.removeClubListener(code, it) }
        }
        activeClubListener = null
        super.onDestroy()
    }

    private fun syncActiveClubListener() {
        val code = currentActiveClub?.code
            ?: ClubsRepository.getActiveClub()?.code
            ?: ClubsRepository.getSavedActiveClubCode(this)

        if (code == observedCode && activeClubListener != null) return

        observedCode?.let { prevCode ->
            activeClubListener?.let { ClubsRepository.removeClubListener(prevCode, it) }
        }
        activeClubListener = null
        observedCode = code

        if (!code.isNullOrBlank()) {
            val uid = ClubsRepository.resolvePlayerUid(this)
            activeClubListener = ClubsRepository.observeClub(
                code = code,
                currentUid = uid,
                onUpdate = { updated ->
                    runOnUiThread {
                        if (updated != null) {
                            currentActiveClub = updated
                            renderAll(updated)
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
    }

    private fun initDefaultDate() {
        val cal = Calendar.getInstance()
        selectedDateText = String.format(
            Locale.getDefault(),
            "%02d.%02d.%04d",
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.YEAR)
        )
    }

    private fun bindViews() {
        groupClubSelection = findViewById(R.id.groupClubSelection)
        groupCreateClubForm = findViewById(R.id.groupCreateClubForm)
        groupJoinClubForm = findViewById(R.id.groupJoinClubForm)
        groupActiveClubCard = findViewById(R.id.groupActiveClubCard)

        etJoinClubCode = findViewById(R.id.etJoinClubCode)
        etClubName = findViewById(R.id.etClubName)
        etClubMotto = findViewById(R.id.etClubMotto)
        chipGroupEmblem = findViewById(R.id.chipGroupEmblem)
        chipGroupVibe = findViewById(R.id.chipGroupVibe)
        tvMaxMembersLabel = findViewById(R.id.tvMaxMembersLabel)
        sliderMaxMembers = findViewById(R.id.sliderMaxMembers)
        switchAutoSplit = findViewById(R.id.switchAutoSplit)

        tvActiveClubTitle = findViewById(R.id.tvActiveClubTitle)
        tvActiveClubMeta = findViewById(R.id.tvActiveClubMeta)
        tvActiveClubMotto = findViewById(R.id.tvActiveClubMotto)
        tvActiveClubTables = findViewById(R.id.tvActiveClubTables)
        tvScheduledGame = findViewById(R.id.tvScheduledGame)
        etEventNote = findViewById(R.id.etEventNote)
        btnPickDate = findViewById(R.id.btnPickDate)
        btnPickTime = findViewById(R.id.btnPickTime)
    }

    private fun setupListeners() {
        sliderMaxMembers.addOnChangeListener { _, value, _ ->
            val cap = value.toInt()
            tvMaxMembersLabel.text = "Лимит участников: $cap чел. (макс. 30)"
        }

        findViewById<MaterialButton>(R.id.btnShowCreateForm).setOnClickListener {
            groupClubSelection.visibility = View.GONE
            groupJoinClubForm.visibility = View.GONE
            groupCreateClubForm.visibility = View.VISIBLE
        }

        findViewById<MaterialButton>(R.id.btnShowJoinForm).setOnClickListener {
            groupClubSelection.visibility = View.GONE
            groupCreateClubForm.visibility = View.GONE
            groupJoinClubForm.visibility = View.VISIBLE
        }

        findViewById<MaterialButton>(R.id.btnBackFromCreate).setOnClickListener {
            groupCreateClubForm.visibility = View.GONE
            groupClubSelection.visibility = View.VISIBLE
        }

        findViewById<MaterialButton>(R.id.btnBackFromJoin).setOnClickListener {
            groupJoinClubForm.visibility = View.GONE
            groupClubSelection.visibility = View.VISIBLE
        }

        findViewById<MaterialButton>(R.id.btnJoinClub).setOnClickListener {
            val code = etJoinClubCode.text?.toString().orEmpty()
            ClubsRepository.joinClubByCode(this, code) { result ->
                runOnUiThread {
                    result.onSuccess { club ->
                        currentActiveClub = club
                        etJoinClubCode.text?.clear()
                        etJoinClubCode.error = null
                        renderAll(club)
                        syncActiveClubListener()
                        Toast.makeText(this, "Вы вступили в «${club.name}»", Toast.LENGTH_SHORT).show()
                    }.onFailure { err ->
                        val msg = err.message ?: "Ошибка входа в сообщество"
                        etJoinClubCode.error = msg
                        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        val btnCreateClub = findViewById<MaterialButton>(R.id.btnCreateClub)
        btnCreateClub.setOnClickListener {
            val name = etClubName.text?.toString().orEmpty().trim()
            if (name.length < 3) {
                val msg = "Название клуба — минимум 3 символа"
                etClubName.error = msg
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            etClubName.error = null

            val motto = etClubMotto.text?.toString().orEmpty()
            val emblem = when (chipGroupEmblem.checkedChipId) {
                R.id.chipEmblemRing -> "Перстень Клуба"
                R.id.chipEmblemAce -> "Чёрный Туз"
                else -> "Герб Донов"
            }
            val vibe = when (chipGroupVibe.checkedChipId) {
                R.id.chipVibeBluff -> "Жёсткий блеф"
                R.id.chipVibeSpeed -> "Турнирный ритм"
                else -> "Классический нуар"
            }
            val maxMembers = sliderMaxMembers.value.toInt()
            val autoSplit = switchAutoSplit.isChecked
            val preferredTableSize = if (maxMembers >= 16) 12 else 8

            btnCreateClub.isEnabled = false
            resetCreateButtonRunnable?.let { mainHandler.removeCallbacks(it) }
            val fallbackRunnable = Runnable {
                btnCreateClub.isEnabled = true
            }
            resetCreateButtonRunnable = fallbackRunnable
            mainHandler.postDelayed(fallbackRunnable, 3500L)

            ClubsRepository.createClub(
                context = this,
                name = name,
                motto = motto,
                emblemTitle = emblem,
                vibeTitle = vibe,
                maxMembers = maxMembers,
                autoSplitTables = autoSplit,
                preferredTableSize = preferredTableSize
            ) { result ->
                runOnUiThread {
                    resetCreateButtonRunnable?.let { mainHandler.removeCallbacks(it) }
                    btnCreateClub.isEnabled = true
                    result.onSuccess { club ->
                        currentActiveClub = club
                        etClubName.text?.clear()
                        etClubMotto.text?.clear()
                        etClubName.error = null
                        copyCodeToClipboard(club.code)

                        groupCreateClubForm.visibility = View.GONE
                        groupJoinClubForm.visibility = View.GONE
                        groupClubSelection.visibility = View.GONE
                        groupActiveClubCard.visibility = View.VISIBLE

                        renderAll(club)
                        syncActiveClubListener()

                        Toast.makeText(
                            this,
                            "Клуб «${club.name}» создан! Код ${club.code} скопирован",
                            Toast.LENGTH_LONG
                        ).show()
                    }.onFailure { err ->
                        val msg = err.message ?: "Не удалось создать сообщество"
                        etClubName.error = msg
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }

        btnPickDate.setOnClickListener {
            val cal = Calendar.getInstance()
            DatePickerDialog(
                this,
                { _, year, month, dayOfMonth ->
                    selectedDateText = String.format(
                        Locale.getDefault(),
                        "%02d.%02d.%04d",
                        dayOfMonth,
                        month + 1,
                        year
                    )
                    btnPickDate.text = selectedDateText
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

        btnPickTime.setOnClickListener {
            val cal = Calendar.getInstance()
            TimePickerDialog(
                this,
                { _, hourOfDay, minute ->
                    selectedTimeText = String.format(
                        Locale.getDefault(),
                        "%02d:%02d",
                        hourOfDay,
                        minute
                    )
                    btnPickTime.text = selectedTimeText
                },
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE),
                true
            ).show()
        }

        findViewById<MaterialButton>(R.id.btnNotifyClubGame).setOnClickListener {
            val active = currentActiveClub ?: ClubsRepository.getActiveClub() ?: return@setOnClickListener
            val note = etEventNote.text?.toString().orEmpty()
            ClubsRepository.scheduleGameEvent(
                clubCode = active.code,
                dateText = selectedDateText,
                timeText = selectedTimeText,
                note = note
            ) { res ->
                runOnUiThread {
                    res.onSuccess { updated ->
                        currentActiveClub = updated
                        etEventNote.text?.clear()
                        renderAll(updated)
                        Toast.makeText(
                            this,
                            "Игра назначена на $selectedDateText в $selectedTimeText — уведомление добавлено",
                            Toast.LENGTH_LONG
                        ).show()
                    }.onFailure { err ->
                        Toast.makeText(this, err.message ?: "Ошибка расписания", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        findViewById<MaterialButton>(R.id.btnOpenClubDetails).setOnClickListener {
            val activeCode = currentActiveClub?.code
                ?: ClubsRepository.getActiveClub()?.code
                ?: ClubsRepository.getSavedActiveClubCode(this)

            val intent = Intent(this, ClubDetailsActivity::class.java).apply {
                if (!activeCode.isNullOrBlank()) {
                    putExtra(ClubDetailsActivity.EXTRA_CLUB_CODE, activeCode)
                }
            }
            startActivity(intent)
        }

        findViewById<MaterialButton>(R.id.btnLeaveClub).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Выход из сообщества")
                .setMessage("Вы уверены, что хотите выйти из текущего клуба? Вы освободите слот участника.")
                .setPositiveButton("Выйти") { _, _ ->
                    ClubsRepository.leaveActiveClub(this) {
                        runOnUiThread {
                            currentActiveClub = null
                            observedCode = null
                            syncActiveClubListener()
                            renderAll()
                            Toast.makeText(this, "Вы покинули сообщество", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                .setNegativeButton("Отмена", null)
                .show()
        }
    }

    private fun renderAll(forcedClub: MafiaClub? = null) {
        btnPickDate.text = selectedDateText
        btnPickTime.text = selectedTimeText

        val active = forcedClub ?: currentActiveClub ?: ClubsRepository.getActiveClub()
        if (active != null) {
            currentActiveClub = active
            groupClubSelection.visibility = View.GONE
            groupCreateClubForm.visibility = View.GONE
            groupJoinClubForm.visibility = View.GONE
            groupActiveClubCard.visibility = View.VISIBLE

            val realCount = active.members.size.coerceAtLeast(1)
            tvActiveClubTitle.text = active.name
            val roleLabel = if (active.isOwner) "Глава клуба" else "Участник"
            tvActiveClubMeta.text =
                "Код: ${active.code} · $realCount/${active.maxMembers} чел. · ${active.emblemTitle} · $roleLabel"
            tvActiveClubMotto.text = "«${active.motto}» · Атмосфера: ${active.vibeTitle}"
            tvActiveClubTables.text = ClubsRepository.tablesSummary(active)

            val evt = active.scheduledEvent
            tvScheduledGame.text = if (evt != null) {
                "Запланировано: ${evt.dateText} в ${evt.timeText} — ${evt.note}"
            } else {
                "Ближайшая игра не назначена"
            }
        } else {
            groupActiveClubCard.visibility = View.GONE
            if (groupCreateClubForm.visibility != View.VISIBLE && groupJoinClubForm.visibility != View.VISIBLE) {
                groupClubSelection.visibility = View.VISIBLE
            }
        }
    }

    private fun copyCodeToClipboard(code: String) {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Mafia Club Code", code))
    }
}