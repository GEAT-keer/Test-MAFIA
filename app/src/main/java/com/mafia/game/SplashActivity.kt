package com.mafia.game

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.mafia.game.data.repository.ProfileRepository
import com.mafia.game.databinding.ActivitySplashBinding

class SplashActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySplashBinding

    private val splashHandler = Handler(Looper.getMainLooper())

    private val navigateRunnable = Runnable {
        navigateNext()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        splashHandler.postDelayed(navigateRunnable, 1600L)
    }

    private fun navigateNext() {
        if (isFinishing || isDestroyed) return

        val profile = ProfileRepository.loadProfile(this)

        val destination = if (!profile.isRegistered || profile.nickname.isBlank()) {
            RegistrationActivity::class.java
        } else {
            MainActivity::class.java
        }

        startActivity(Intent(this, destination))
        finish()
    }

    override fun onDestroy() {
        splashHandler.removeCallbacks(navigateRunnable)
        super.onDestroy()
    }
}
