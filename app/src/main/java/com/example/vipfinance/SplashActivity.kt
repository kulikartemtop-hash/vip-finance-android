package com.example.vipfinance

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class SplashActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.rgb(9, 10, 15)
        window.navigationBarColor = Color.rgb(9, 10, 15)

        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()

        val root = FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.rgb(9, 10, 15),
                    Color.rgb(20, 18, 28),
                    Color.rgb(34, 27, 18)
                )
            )
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            alpha = 0f
            scaleX = 0.92f
            scaleY = 0.92f
        }

        val badge = TextView(this).apply {
            text = "PRIVATE WEALTH • EDITION"
            setTextColor(Color.rgb(212, 175, 55))
            textSize = 11f
            letterSpacing = 0.22f
            gravity = Gravity.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        container.addView(badge, LinearLayout.LayoutParams(-2, -2).apply {
            bottomMargin = dp(20)
        })

        val icon = ImageView(this).apply {
            setImageResource(R.drawable.vip_finance_icon)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
        }
        container.addView(icon, LinearLayout.LayoutParams(dp(170), dp(170)).apply {
            bottomMargin = dp(22)
        })

        val title = TextView(this).apply {
            text = "VIP Finance"
            setTextColor(Color.rgb(248, 245, 238))
            textSize = 31f
            gravity = Gravity.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        container.addView(title, LinearLayout.LayoutParams(-2, -2).apply {
            bottomMargin = dp(8)
        })

        val subtitle = TextView(this).apply {
            text = "Капитал под безупречным контролем"
            setTextColor(Color.argb(190, 224, 214, 192))
            textSize = 14f
            gravity = Gravity.CENTER
        }
        container.addView(subtitle, LinearLayout.LayoutParams(-2, -2))

        root.addView(container, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER).apply {
            leftMargin = dp(24)
            rightMargin = dp(24)
        })

        setContentView(root)

        container.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(550L)
            .setInterpolator(DecelerateInterpolator())
            .start()

        Handler(Looper.getMainLooper()).postDelayed({
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }, 1150L)
    }
}
