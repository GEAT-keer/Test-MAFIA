package com.mafia.game.ui.view

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.mafia.game.R

class MafiaLoadingOverlay(private val activity: Activity) {

    private var overlayView: View? = null
    private var tvMessage: TextView? = null
    private val handler = Handler(Looper.getMainLooper())
    private var messageRunnable: Runnable? = null

    private val phrases = listOf(
        "Тасуем колоду карт…",
        "Собираем игровой стол…",
        "Проверяем связь с синдикатом…",
        "Раздаем секретные роли…",
        "Ночь опускается на город…"
    )

    fun show(customMessage: String? = null) {
        if (overlayView == null) {
            val root = activity.findViewById<ViewGroup>(android.R.id.content)
            overlayView = LayoutInflater.from(activity).inflate(R.layout.layout_mafia_loading_overlay, root, false)
            tvMessage = overlayView?.findViewById(R.id.tvLoadingMessage)
            root.addView(overlayView)
        }

        val view = overlayView ?: return
        tvMessage?.text = customMessage ?: phrases.random()

        view.alpha = 0f
        view.visibility = View.VISIBLE
        view.animate().alpha(1f).duration = 200

        if (customMessage == null) {
            messageRunnable?.let { handler.removeCallbacks(it) }
            messageRunnable = object : Runnable {
                override fun run() {
                    if (view.visibility == View.VISIBLE) {
                        tvMessage?.text = phrases.random()
                        handler.postDelayed(this, 1800)
                    }
                }
            }
            handler.postDelayed(messageRunnable!!, 1800)
        }
    }

    fun hide() {
        messageRunnable?.let { handler.removeCallbacks(it) }
        val view = overlayView ?: return
        view.animate()
            .alpha(0f)
            .duration = 200
        view.postDelayed({
            view.visibility = View.GONE
        }, 200)
    }

    fun destroy() {
        messageRunnable?.let { handler.removeCallbacks(it) }
        overlayView?.let { view ->
            (view.parent as? ViewGroup)?.removeView(view)
        }
        overlayView = null
        tvMessage = null
    }
}
