package com.mafia.game.ui.base

import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.mafia.game.R

open class BaseActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
    }

    protected fun applySymmetricInsets(
        rootView: View,
        topBarView: View? = null,
        contentView: View? = null,
        horizontalPaddingPx: Int = resources.getDimensionPixelSize(R.dimen.screen_padding_horizontal),
        topPaddingPx: Int = resources.getDimensionPixelSize(R.dimen.screen_padding_top),
        bottomPaddingPx: Int = resources.getDimensionPixelSize(R.dimen.screen_padding_bottom)
    ) {
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { _, windowInsets ->
            val bars: Insets = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )

            if (topBarView != null) {
                topBarView.updatePadding(
                    left = bars.left,
                    top = bars.top,
                    right = bars.right,
                    bottom = 0
                )
                contentView?.updatePadding(
                    left = bars.left + horizontalPaddingPx,
                    top = topPaddingPx,
                    right = bars.right + horizontalPaddingPx,
                    bottom = bars.bottom + bottomPaddingPx
                )
            } else {
                contentView?.updatePadding(
                    left = bars.left + horizontalPaddingPx,
                    top = bars.top + topPaddingPx,
                    right = bars.right + horizontalPaddingPx,
                    bottom = bars.bottom + bottomPaddingPx
                )
            }

            windowInsets
        }
        ViewCompat.requestApplyInsets(rootView)
    }
}