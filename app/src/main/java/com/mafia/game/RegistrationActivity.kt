package com.mafia.game

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.mafia.game.data.repository.ProfileRepository
import com.mafia.game.databinding.ActivityRegistrationBinding

class RegistrationActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegistrationBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegistrationBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val existingProfile = ProfileRepository.loadProfile(this)
        if (existingProfile.nickname.isNotBlank()) {
            binding.etNickname.setText(existingProfile.nickname)
        }
        binding.cbRememberMe.isChecked = existingProfile.isRegistered

        binding.btnLogin.setOnClickListener {
            val nickname = binding.etNickname.text?.toString()?.trim().orEmpty()
            if (nickname.isEmpty()) {
                binding.tilNickname.error = getString(R.string.error_empty_nickname)
                return@setOnClickListener
            }
            binding.tilNickname.error = null

            val updatedProfile = existingProfile.copy(
                nickname = nickname,
                playStyle = existingProfile.playStyle.ifBlank { "Хладнокровный стратег" },
                isRegistered = binding.cbRememberMe.isChecked
            )
            ProfileRepository.saveProfile(this, updatedProfile)

            val intent = Intent(this, MainActivity::class.java).apply {
                putExtra(EXTRA_REGISTERED_NICKNAME, nickname)
            }
            startActivity(intent)
            finish()
        }
    }

    companion object {
        const val EXTRA_REGISTERED_NICKNAME = "extra_registered_nickname"
    }
}