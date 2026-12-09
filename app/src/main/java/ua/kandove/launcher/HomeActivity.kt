package ua.kandove.launcher

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat

class HomeActivity : Activity() {

    private lateinit var itemsContainer: LinearLayout
    private val holdHandler = Handler(Looper.getMainLooper())
    private var holdTriggered = false

    private val openAdminRunnable = Runnable {
        holdTriggered = true
        vibrateConfirm()
        startActivity(Intent(this, AdminActivity::class.java))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLightSystemBars()
        setContentView(buildUi())
    }

    override fun onResume() {
        super.onResume()
        configureLightSystemBars()
        renderHomeItems()
    }

    override fun onPause() {
        holdHandler.removeCallbacks(openAdminRunnable)
        super.onPause()
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        // Ignore back press on Home screen so grandma never exits unexpectedly
    }

    private fun configureLightSystemBars() {
        window.statusBarColor = Color.WHITE
        window.navigationBarColor = Color.WHITE
        WindowCompat.setDecorFitsSystemWindows(window, true)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = true
        controller.isAppearanceLightNavigationBars = true
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildUi(): View {
        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.WHITE)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Scrollable list of favorite apps & shortcuts (no clock, no date, no swipe gestures)
        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            isFillViewport = true
        }

        itemsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(24), dp(56), dp(24), dp(36))
        }
        scroll.addView(itemsContainer)
        root.addView(scroll)

        // Top-right button: activates ONLY after holding continuously for 3 seconds
        val adminBtn = TextView(this).apply {
            text = "⋮"
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#9E9E9E"))
            gravity = Gravity.CENTER
            val size = dp(52)
            layoutParams = FrameLayout.LayoutParams(size, size, Gravity.TOP or Gravity.END).apply {
                topMargin = dp(4)
                marginEnd = dp(4)
            }
            setOnTouchListener { v, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        holdTriggered = false
                        (v as TextView).setTextColor(Color.parseColor("#111111"))
                        holdHandler.removeCallbacks(openAdminRunnable)
                        holdHandler.postDelayed(openAdminRunnable, 3_000L)
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val outOfBounds = event.x < -dp(16) || event.y < -dp(16) ||
                            event.x > v.width + dp(16) || event.y > v.height + dp(16)
                        if (outOfBounds) {
                            holdHandler.removeCallbacks(openAdminRunnable)
                            (v as TextView).setTextColor(Color.parseColor("#9E9E9E"))
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        holdHandler.removeCallbacks(openAdminRunnable)
                        (v as TextView).setTextColor(Color.parseColor("#9E9E9E"))
                        true
                    }
                    else -> false
                }
            }
        }
        root.addView(adminBtn)

        return root
    }

    private fun renderHomeItems() {
        itemsContainer.removeAllViews()
        val items = HomeStore.loadItems(this)
        val fontSizeSp = HomeStore.getFontSizeSp(this).toFloat()

        if (items.isEmpty()) {
            val hint = TextView(this).apply {
                text = getString(R.string.home_empty_hint)
                textSize = 18f
                setTextColor(Color.parseColor("#616161"))
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(12), dp(12), dp(12))
            }
            itemsContainer.addView(hint)
            return
        }

        for (item in items) {
            val row = TextView(this).apply {
                text = item.label
                textSize = fontSizeSp
                setTypeface(null, Typeface.NORMAL)
                setTextColor(Color.parseColor("#111111"))
                setPadding(dp(8), dp(14), dp(8), dp(14))
                minHeight = dp(56)
                gravity = Gravity.CENTER_VERTICAL
                setOnClickListener {
                    val ok = HomeStore.launchItem(this@HomeActivity, item)
                    if (!ok) {
                        val msg = if (item.type == ItemType.SHORTCUT) {
                            getString(R.string.toast_shortcut_needs_default)
                        } else {
                            getString(R.string.toast_launch_error, item.label)
                        }
                        Toast.makeText(this@HomeActivity, msg, Toast.LENGTH_LONG).show()
                    }
                }
            }
            itemsContainer.addView(
                row,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }
    }

    private fun vibrateConfirm() {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            vibrator.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (_: Exception) {
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
