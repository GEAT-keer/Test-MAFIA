package com.mafia.game.ui.common

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.view.MotionEvent
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator

object MafiaMotion {

    fun bindOnlinePulse(view: View, isOnline: Boolean) {
        (view.tag as? ObjectAnimator)?.cancel()
        view.tag = null

        if (!isOnline) {
            view.alpha = 0.6f
            view.scaleX = 1f
            view.scaleY = 1f
            return
        }

        view.alpha = 1f
        val pulse = ObjectAnimator.ofPropertyValuesHolder(
            view,
            PropertyValuesHolder.ofFloat(View.ALPHA, 1f, 0.35f, 1f),
            PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.25f, 1f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.25f, 1f)
        ).apply {
            duration = 1300
            interpolator = AccelerateDecelerateInterpolator()
            repeatCount = ObjectAnimator.INFINITE
        }

        view.tag = pulse
        if (view.isAttachedToWindow) {
            pulse.start()
        }
    }

    fun bindGoldenPulseGlow(view: View) {
        (view.tag as? ObjectAnimator)?.cancel()

        val pulse = ObjectAnimator.ofPropertyValuesHolder(
            view,
            PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.025f, 1f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.025f, 1f)
        ).apply {
            duration = 1600
            interpolator = AccelerateDecelerateInterpolator()
            repeatCount = ObjectAnimator.INFINITE
        }

        view.tag = pulse
        if (view.isAttachedToWindow) {
            pulse.start()
        }
    }

    fun bindLogoBreathing(view: View) {
        val anim = ObjectAnimator.ofPropertyValuesHolder(
            view,
            PropertyValuesHolder.ofFloat(View.ROTATION, -3f, 3f, -3f),
            PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.05f, 1f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.05f, 1f)
        ).apply {
            duration = 3200
            interpolator = AccelerateDecelerateInterpolator()
            repeatCount = ObjectAnimator.INFINITE
        }
        if (view.isAttachedToWindow) {
            anim.start()
        }
    }

    fun applyClickEffect(view: View) {
        view.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate()
                        .scaleX(0.96f)
                        .scaleY(0.96f)
                        .duration = 90
                    v.animate().start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .duration = 120
                    v.animate().start()
                }
            }
            false
        }
    }

    fun fadeInSlide(view: View, delayMillis: Long = 0) {
        view.alpha = 0f
        view.translationY = 16f * view.resources.displayMetrics.density
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setStartDelay(delayMillis)
            .setDuration(320)
            .setInterpolator(AccelerateDecelerateInterpolator())
            .start()
    }

    fun popIn(view: View) {
        view.scaleX = 0.8f
        view.scaleY = 0.8f
        view.alpha = 0f
        view.animate()
            .scaleX(1f)
            .scaleY(1f)
            .alpha(1f)
            .setDuration(250)
            .setInterpolator(AccelerateDecelerateInterpolator())
            .start()
    }
}
