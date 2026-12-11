package com.mafia.game.ui.friends

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.textfield.TextInputEditText
import com.mafia.game.R
import com.mafia.game.ui.base.BaseActivity
import com.mafia.game.ui.common.MafiaMotion

data class FriendItem(
    val tag: String,
    val nickname: String,
    val isOnline: Boolean,
    val games: Int,
    val wins: Int,
    val favRole: String
)

class FriendsActivity : BaseActivity() {

    private val friends = mutableListOf<FriendItem>()

    private lateinit var adapter: FriendsAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_friends)

        applySymmetricInsets(
            rootView = findViewById(R.id.rootFriendsLayout),
            topBarView = findViewById(R.id.appBarLayout),
            contentView = findViewById(R.id.contentContainer)
        )

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        toolbar.setNavigationOnClickListener { finish() }

        val etFriendTag = findViewById<TextInputEditText>(R.id.etFriendTag)
        val btnAddFriend = findViewById<Button>(R.id.btnAddFriend)
        val rvFriends = findViewById<RecyclerView>(R.id.rvFriends)

        rvFriends.layoutManager = LinearLayoutManager(this)
        adapter = FriendsAdapter(
            items = friends,
            onCreateRoomWithFriend = { friend ->
                Toast.makeText(
                    this,
                    "Приглашение отправлено ${friend.nickname} (${friend.tag})",
                    Toast.LENGTH_LONG
                ).show()
            }
        )
        rvFriends.adapter = adapter

        btnAddFriend.setOnClickListener {
            val raw = etFriendTag.text?.toString()?.trim()?.uppercase().orEmpty()
            if (raw.isEmpty()) {
                etFriendTag.error = "Введите тег, например #39F8CE"
                return@setOnClickListener
            }
            val normalizedTag = if (raw.startsWith("#")) raw else "#$raw"

            if (friends.any { it.tag.equals(normalizedTag, ignoreCase = true) }) {
                Toast.makeText(this, "Игрок $normalizedTag уже в списке друзей", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            friends.add(
                0,
                FriendItem(
                    tag = normalizedTag,
                    nickname = "Игрок ${normalizedTag.takeLast(4)}",
                    isOnline = true,
                    games = 0,
                    wins = 0,
                    favRole = "Мирный житель"
                )
            )
            adapter.notifyItemInserted(0)
            rvFriends.scrollToPosition(0)
            etFriendTag.text?.clear()
            Toast.makeText(this, "Добавлен друг $normalizedTag", Toast.LENGTH_SHORT).show()
        }
    }

    private class FriendsAdapter(
        private val items: List<FriendItem>,
        private val onCreateRoomWithFriend: (FriendItem) -> Unit
    ) : RecyclerView.Adapter<FriendsAdapter.FriendViewHolder>() {

        class FriendViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val tvFriendName: TextView = view.findViewById(R.id.tvFriendName)
            val tvFriendMeta: TextView = view.findViewById(R.id.tvFriendMeta)
            val vFriendStatusDot: View = view.findViewById(R.id.vFriendStatusDot)
            val btnInviteRoom: Button = view.findViewById(R.id.btnInviteRoom)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FriendViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_friend, parent, false)
            return FriendViewHolder(view)
        }

        override fun onBindViewHolder(holder: FriendViewHolder, position: Int) {
            val item = items[position]
            val winrate = if (item.games == 0) 0 else ((item.wins.toFloat() / item.games) * 100).toInt()
            val statusText = if (item.isOnline) "В сети" else "Не в сети"

            holder.tvFriendName.text = item.nickname
            holder.tvFriendMeta.text = "${item.tag} · $statusText · Винрейт $winrate%"
            holder.vFriendStatusDot.setBackgroundResource(
                if (item.isOnline) R.drawable.bg_status_dot_online else R.drawable.bg_status_dot_offline
            )
            MafiaMotion.bindOnlinePulse(holder.vFriendStatusDot, item.isOnline)
            MafiaMotion.applyClickEffect(holder.itemView)

            holder.btnInviteRoom.setOnClickListener { onCreateRoomWithFriend(item) }
        }

        override fun getItemCount(): Int = items.size
    }
}
