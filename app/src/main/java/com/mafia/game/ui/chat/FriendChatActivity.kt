package com.mafia.game.ui.chat

import android.os.Bundle
import android.provider.Settings
import android.widget.EditText
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.firebase.database.ValueEventListener
import com.mafia.game.R
import com.mafia.game.data.repository.ChatRepository
import com.mafia.game.data.repository.ProfileRepository
import com.mafia.game.ui.base.BaseActivity

class FriendChatActivity : BaseActivity() {

    companion object {
        const val EXTRA_FRIEND_TAG = "extra_friend_tag"
        const val EXTRA_FRIEND_NAME = "extra_friend_name"
    }

    private lateinit var rvChatMessages: RecyclerView
    private lateinit var etMessageInput: EditText
    private lateinit var btnSend: MaterialButton

    private var chatListener: ValueEventListener? = null
    private var targetKey: String = ""
    private var senderId: String = ""
    private var senderName: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_friend_chat)

        applySymmetricInsets(
            rootView = findViewById(R.id.rootFriendChatLayout),
            topBarView = findViewById(R.id.appBarLayout),
            contentView = findViewById(R.id.contentContainer)
        )

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        toolbar.setNavigationOnClickListener { finish() }

        val friendTag = intent.getStringExtra(EXTRA_FRIEND_TAG).orEmpty()
        val friendName = intent.getStringExtra(EXTRA_FRIEND_NAME).orEmpty()

        if (friendTag.isBlank()) {
            finish()
            return
        }

        toolbar.title = "Чат с $friendName ($friendTag)"
        senderId = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID) ?: "guest"
        senderName = ProfileRepository.loadProfile(this).nickname.ifBlank { "Игрок" }

        val sortedPair = listOf(senderId, friendTag).sorted()
        targetKey = "DM_${sortedPair[0]}_${sortedPair[1]}"

        rvChatMessages = findViewById(R.id.rvChatMessages)
        etMessageInput = findViewById(R.id.etMessageInput)
        btnSend = findViewById(R.id.btnSend)

        val layoutManager = LinearLayoutManager(this).apply {
            stackFromEnd = true
        }
        rvChatMessages.layoutManager = layoutManager

        btnSend.setOnClickListener {
            val text = etMessageInput.text?.toString().orEmpty()
            if (text.isBlank()) return@setOnClickListener

            ChatRepository.sendMessage(
                targetKey = targetKey,
                senderId = senderId,
                senderName = senderName,
                text = text
            ) { result ->
                runOnUiThread {
                    result.onSuccess {
                        etMessageInput.text?.clear()
                    }.onFailure { err ->
                        Toast.makeText(this, err.message ?: "Ошибка отправки", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        chatListener = ChatRepository.observeChat(
            targetKey = targetKey,
            onMessagesChanged = { list ->
                runOnUiThread {
                    rvChatMessages.adapter = ChatAdapter(senderId, list)
                    if (list.isNotEmpty()) {
                        rvChatMessages.scrollToPosition(list.size - 1)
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

    override fun onDestroy() {
        chatListener?.let {
            ChatRepository.removeChatListener(targetKey, it)
        }
        super.onDestroy()
    }
}
