package com.mafia.game.data.repository

import com.google.firebase.auth.FirebaseAuth

object AuthRepository {

    private val auth: FirebaseAuth by lazy {
        FirebaseAuth.getInstance()
    }

    fun signIn(onComplete: (Result<String>) -> Unit) {
        val currentUser = auth.currentUser
        if (currentUser != null) {
            onComplete(Result.success(currentUser.uid))
            return
        }

        auth.signInAnonymously()
            .addOnSuccessListener { result ->
                val uid = result.user?.uid
                if (!uid.isNullOrBlank()) {
                    onComplete(Result.success(uid))
                } else {
                    onComplete(Result.failure(IllegalStateException("Не удалось получить UID игрока")))
                }
            }
            .addOnFailureListener { error ->
                onComplete(Result.failure(error))
            }
    }
}