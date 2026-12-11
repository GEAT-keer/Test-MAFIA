package com.mafia.game.ui.notifications

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.appbar.MaterialToolbar
import com.mafia.game.R
import com.mafia.game.data.repository.ClubsRepository
import com.mafia.game.ui.base.BaseActivity

class NotificationsActivity : BaseActivity() {

    private lateinit var notifListContainer: LinearLayout
    private lateinit var tvEmptyNotif: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_notifications)

        applySymmetricInsets(
            rootView = findViewById(R.id.rootNotifLayout),
            topBarView = findViewById(R.id.appBarLayout),
            contentView = findViewById(R.id.contentContainer)
        )

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        toolbar.setNavigationOnClickListener { finish() }

        notifListContainer = findViewById(R.id.notifListContainer)
        tvEmptyNotif = findViewById(R.id.tvEmptyNotif)

        renderNotifications()
    }

    private fun renderNotifications() {
        notifListContainer.removeAllViews()
        val list = ClubsRepository.getNotifications()

        if (list.isEmpty()) {
            tvEmptyNotif.visibility = View.VISIBLE
            return
        }

        tvEmptyNotif.visibility = View.GONE
        val inflater = LayoutInflater.from(this)

        for (notif in list) {
            val itemView = inflater.inflate(R.layout.item_notification, notifListContainer, false)
            itemView.findViewById<TextView>(R.id.tvNotifTitle).text = notif.title
            itemView.findViewById<TextView>(R.id.tvNotifTime).text = notif.timestampLabel
            itemView.findViewById<TextView>(R.id.tvNotifBody).text = notif.body
            notifListContainer.addView(itemView)
        }
    }
}
