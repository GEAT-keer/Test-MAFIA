package com.mafia.game.ui.about

import android.os.Bundle
import com.google.android.material.appbar.MaterialToolbar
import com.mafia.game.R
import com.mafia.game.ui.base.BaseActivity

class AboutActivity : BaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_about)

        applySymmetricInsets(
            rootView = findViewById(R.id.rootAboutLayout),
            topBarView = findViewById(R.id.appBarLayout),
            contentView = findViewById(R.id.contentContainer)
        )

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        toolbar.setNavigationOnClickListener { finish() }
    }
}
