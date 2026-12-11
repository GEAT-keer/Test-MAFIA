package com.mafia.game.data.repository

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.ValueEventListener
import com.mafia.game.network.FirebaseManager

data class ChatMessage(
    val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val timestamp: Long = 0L,
    val roleBadge: String? = null
)

object ChatRepository {

    private val chatsRef: DatabaseReference by lazy {
        FirebaseManager.database.getReference("chats")
    }

    fun sendMessage(
        targetKey: String,
        senderId: String,
        senderName: String,
        text: String,
        roleBadge: String? = null,
        onComplete: (Result<Unit>) -> Unit
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            onComplete(Result.failure(IllegalArgumentException("Сообщение не может быть пустым")))
            return
        }

        val msgRef = chatsRef.child(targetKey).push()
        val msgId = msgRef.key ?: System.currentTimeMillis().toString()
        val now = System.currentTimeMillis()

        val message = ChatMessage(
            id = msgId,
            senderId = senderId,
            senderName = senderName,
            text = trimmed,
            timestamp = now,
            roleBadge = roleBadge
        )

        msgRef.setValue(message)
            .addOnSuccessListener { onComplete(Result.success(Unit)) }
            .addOnFailureListener { err -> onComplete(Result.failure(err)) }
    }

    fun observeChat(
        targetKey: String,
        onMessagesChanged: (List<ChatMessage>) -> Unit,
        onError: (String) -> Unit
    ): ValueEventListener {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = mutableListOf<ChatMessage>()
                for (child in snapshot.children) {
                    val msg = child.getValue(ChatMessage::class.java)
                    if (msg != null) {
                        list.add(msg)
                    }
                }
                list.sortBy { it.timestamp }
                onMessagesChanged(list)
            }

            override fun onCancelled(error: DatabaseError) {
                onError(error.message)
            }
        }
        chatsRef.child(targetKey).addValueEventListener(listener)
        return listener
    }

    fun removeChatListener(targetKey: String, listener: ValueEventListener) {
        chatsRef.child(targetKey).removeEventListener(listener)
    }
}
