package com.mafia.game.network

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

object FirebaseManager {

    private const val DATABASE_URL =
        "https://mafiagame-18600-default-rtdb.asia-southeast1.firebasedatabase.app/"

    val auth: FirebaseAuth by lazy {
        FirebaseAuth.getInstance()
    }

    val database: FirebaseDatabase by lazy {
        FirebaseDatabase.getInstance(DATABASE_URL)
    }

    val rooms by lazy {
        database.getReference("rooms")
    }
}
