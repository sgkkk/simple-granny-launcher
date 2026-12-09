package ua.kandove.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat

class AdminActivity : Activity() {

    private enum class Tab { HOME, APPS, SHORTCUTS }

    private var currentTab = Tab.APPS
    private lateinit var tabHomeBtn: Button
    private lateinit var tabAppsBtn: Button
    private lateinit var tabShortcutsBtn: Button
    private lateinit var listContainer: LinearLayout

    private var installedApps: List<LauncherActivityInfo> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLightSystemBars()
        loadInstalledApps()
        setContentView(buildUi())
        renderCurrentTab()
    }

    override fun onResume() {
        super.onResume()
        configureLightSystemBars()
        loadInstalledApps()
        renderCurrentTab()
    }

    private fun configureLightSystemBars() {
        window.statusBarColor = Color.WHITE
        window.navigationBarColor = Color.WHITE
        WindowCompat.setDecorFitsSystemWindows(window, true)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = true
        controller.isAppearanceLightNavigationBars = true
    }

    private fun loadInstalledApps() {
        val launcherApps = getSystemService(LauncherApps::class.java) ?: return
        installedApps = launcherApps.getActivityList(null, Process.myUserHandle())
            .filter { it.applicationInfo.packageName != packageName }
            .sortedBy { it.label.toString().lowercase() }
    }

    private fun buildUi(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Top bar with Title + Settings button
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(12), dp(12), dp(10))
            setBackgroundColor(Color.parseColor("#F5F5F5"))
        }
        val title = TextView(this).apply {
            text = getString(R.string.admin_title)
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#111111"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val settingsBtn = makeSmallButton(
            getString(R.string.btn_settings),
            Color.parseColor("#212121"),
            Color.WHITE
        ).apply {
            setOnClickListener { showSettingsDialog() }
        }
        topBar.addView(title)
        topBar.addView(settingsBtn)
        root.addView(topBar)

        // Tabs row
        val tabsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setBackgroundColor(Color.parseColor("#F5F5F5"))
        }
        tabHomeBtn = makeTabButton("").apply {
            setOnClickListener {
                currentTab = Tab.HOME
                renderCurrentTab()
            }
        }
        tabAppsBtn = makeTabButton(getString(R.string.tab_apps)).apply {
            setOnClickListener {
                currentTab = Tab.APPS
                renderCurrentTab()
            }
        }
        tabShortcutsBtn = makeTabButton(getString(R.string.tab_shortcuts)).apply {
            setOnClickListener {
                currentTab = Tab.SHORTCUTS
                renderCurrentTab()
            }
        }

        val tabParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = dp(6)
        }
        tabsRow.addView(tabHomeBtn, tabParams)
        tabsRow.addView(tabAppsBtn, tabParams)
        tabsRow.addView(
            tabShortcutsBtn,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        root.addView(tabsRow)

        // Divider
        root.addView(View(this).apply {
            setBackgroundColor(Color.parseColor("#E0E0E0"))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
        })

        // Scrollable list
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(24))
        }
        scroll.addView(listContainer)
        root.addView(scroll)

        return root
    }

    private fun renderCurrentTab() {
        val homeItems = HomeStore.loadItems(this)
        tabHomeBtn.text = getString(R.string.tab_home, homeItems.size)

        styleTab(tabHomeBtn, currentTab == Tab.HOME)
        styleTab(tabAppsBtn, currentTab == Tab.APPS)
        styleTab(tabShortcutsBtn, currentTab == Tab.SHORTCUTS)

        listContainer.removeAllViews()
        when (currentTab) {
            Tab.HOME -> renderHomeTab(homeItems)
            Tab.APPS -> renderAppsTab(homeItems)
            Tab.SHORTCUTS -> renderShortcutsTab(homeItems)
        }
    }

    private fun renderHomeTab(homeItems: List<HomeItem>) {
        if (homeItems.isEmpty()) {
            listContainer.addView(makeEmptyText(getString(R.string.home_tab_empty)))
            return
        }
        for (item in homeItems) {
            val row = makeCardRow()
            val labelView = TextView(this).apply {
                text = item.label
                textSize = 17f
                setTextColor(Color.parseColor("#111111"))
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { HomeStore.launchItem(this@AdminActivity, item) }
            }
            val upBtn = makeIconButton("▲") {
                HomeStore.moveItem(this, item.id, -1)
                renderCurrentTab()
            }
            val downBtn = makeIconButton("▼") {
                HomeStore.moveItem(this, item.id, +1)
                renderCurrentTab()
            }
            val renameBtn = makeIconButton("✎") {
                showRenameDialog(item)
            }
            val delBtn = makeIconButton("✕", Color.parseColor("#C62828")) {
                HomeStore.removeItemById(this, item.id)
                renderCurrentTab()
            }
            row.addView(labelView)
            row.addView(upBtn)
            row.addView(downBtn)
            row.addView(renameBtn)
            row.addView(delBtn)
            listContainer.addView(row, rowMarginParams())
        }
    }

    private fun renderAppsTab(homeItems: List<HomeItem>) {
        for (app in installedApps) {
            val pkg = app.applicationInfo.packageName
            val cls = app.componentName.className
            val label = app.label.toString()
            val isOnHome = homeItems.any {
                it.type == ItemType.APP && it.packageName == pkg && it.className == cls
            }

            val row = makeCardRow()
            val nameView = TextView(this).apply {
                text = label
                textSize = 17f
                setTextColor(Color.parseColor("#111111"))
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    val tempItem = HomeItem("tmp", ItemType.APP, label, pkg, cls)
                    HomeStore.launchItem(this@AdminActivity, tempItem)
                }
            }
            val toggleBtn = makeSmallButton(
                label = if (isOnHome) getString(R.string.btn_on_home) else getString(R.string.btn_add_to_home),
                bgColor = if (isOnHome) Color.parseColor("#2E7D32") else Color.parseColor("#E0E0E0"),
                textColor = if (isOnHome) Color.WHITE else Color.parseColor("#111111")
            ).apply {
                setOnClickListener {
                    if (isOnHome) {
                        HomeStore.removeApp(this@AdminActivity, pkg, cls)
                    } else {
                        HomeStore.addApp(this@AdminActivity, label, pkg, cls)
                    }
                    renderCurrentTab()
                }
            }
            row.addView(nameView)
            row.addView(toggleBtn)
            listContainer.addView(row, rowMarginParams())
        }
    }

    private fun renderShortcutsTab(homeItems: List<HomeItem>) {
        val shortcuts = homeItems.filter { it.type == ItemType.SHORTCUT }
        if (shortcuts.isEmpty()) {
            listContainer.addView(makeEmptyText(getString(R.string.shortcuts_tab_empty)))
            return
        }
        for (item in shortcuts) {
            val row = makeCardRow()
            val nameView = TextView(this).apply {
                text = item.label
                textSize = 17f
                setTextColor(Color.parseColor("#111111"))
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val openBtn = makeSmallButton(
                getString(R.string.btn_open),
                Color.parseColor("#1565C0"),
                Color.WHITE
            ).apply {
                setOnClickListener {
                    if (!HomeStore.launchItem(this@AdminActivity, item)) {
                        Toast.makeText(
                            this@AdminActivity,
                            getString(R.string.toast_shortcut_needs_default),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
            val renameBtn = makeIconButton("✎") { showRenameDialog(item) }
            val delBtn = makeIconButton("✕", Color.parseColor("#C62828")) {
                HomeStore.removeItemById(this, item.id)
                renderCurrentTab()
            }
            row.addView(nameView)
            row.addView(openBtn)
            row.addView(renameBtn)
            row.addView(delBtn)
            listContainer.addView(row, rowMarginParams())
        }
    }

    private fun showRenameDialog(item: HomeItem) {
        val input = EditText(this).apply {
            setText(item.label)
            setSelection(item.label.length)
        }
        val wrap = LinearLayout(this).apply {
            setPadding(dp(20), dp(12), dp(20), dp(4))
            addView(input, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.dialog_rename_title))
            .setView(wrap)
            .setPositiveButton(getString(R.string.btn_save)) { _, _ ->
                HomeStore.renameItem(this, item.id, input.text.toString())
                renderCurrentTab()
            }
            .setNegativeButton(getString(R.string.btn_cancel), null)
            .show()
    }

    private fun showSettingsDialog() {
        val currentSize = HomeStore.getFontSizeSp(this)

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(12))
        }

        val sizeLabel = TextView(this).apply {
            text = getString(R.string.settings_font_size, currentSize)
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#111111"))
        }
        val preview = TextView(this).apply {
            text = getString(R.string.settings_preview_text)
            textSize = currentSize.toFloat()
            setTextColor(Color.parseColor("#111111"))
            setPadding(0, dp(10), 0, dp(14))
        }
        val seekBar = SeekBar(this).apply {
            max = HomeStore.MAX_FONT_SP - HomeStore.MIN_FONT_SP
            progress = currentSize - HomeStore.MIN_FONT_SP
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    val sp = HomeStore.MIN_FONT_SP + progress
                    sizeLabel.text = getString(R.string.settings_font_size, sp)
                    preview.textSize = sp.toFloat()
                    HomeStore.setFontSizeSp(this@AdminActivity, sp)
                }

                override fun onStartTrackingTouch(sb: SeekBar?) = Unit
                override fun onStopTrackingTouch(sb: SeekBar?) = Unit
            })
        }

        val defaultHomeBtn = makeSmallButton(
            getString(R.string.settings_default_launcher),
            Color.parseColor("#1565C0"),
            Color.WHITE
        ).apply {
            setOnClickListener {
                try {
                    startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                } catch (_: Exception) {
                }
            }
        }

        container.addView(sizeLabel)
        container.addView(seekBar)
        container.addView(preview)
        container.addView(
            defaultHomeBtn,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            }
        )

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.settings_title))
            .setView(container)
            .setPositiveButton(getString(R.string.btn_close), null)
            .show()
    }

    private fun makeTabButton(label: String): Button {
        return Button(this).apply {
            text = label
            textSize = 13f
            isAllCaps = false
            setPadding(dp(6), dp(8), dp(6), dp(8))
            minimumHeight = dp(40)
        }
    }

    private fun styleTab(btn: Button, active: Boolean) {
        btn.setTextColor(if (active) Color.WHITE else Color.parseColor("#333333"))
        btn.background = GradientDrawable().apply {
            setColor(if (active) Color.parseColor("#111111") else Color.parseColor("#E0E0E0"))
            cornerRadius = dp(8).toFloat()
        }
    }

    private fun makeCardRow(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(10), dp(10))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F7F7F7"))
                cornerRadius = dp(8).toFloat()
            }
        }
    }

    private fun makeSmallButton(label: String, bgColor: Int, textColor: Int): Button {
        return Button(this).apply {
            text = label
            textSize = 13f
            isAllCaps = false
            setTextColor(textColor)
            setPadding(dp(10), dp(6), dp(10), dp(6))
            minimumHeight = dp(38)
            minimumWidth = 0
            background = GradientDrawable().apply {
                setColor(bgColor)
                cornerRadius = dp(6).toFloat()
            }
        }
    }

    private fun makeIconButton(
        symbol: String,
        textColor: Int = Color.parseColor("#212121"),
        onClick: () -> Unit
    ): Button {
        return Button(this).apply {
            text = symbol
            textSize = 15f
            isAllCaps = false
            setTextColor(textColor)
            setPadding(dp(6), dp(4), dp(6), dp(4))
            minimumHeight = dp(38)
            minimumWidth = dp(38)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E8E8E8"))
                cornerRadius = dp(6).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply {
                marginStart = dp(4)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun makeEmptyText(message: String): TextView {
        return TextView(this).apply {
            text = message
            textSize = 15f
            setTextColor(Color.parseColor("#616161"))
            setPadding(dp(8), dp(16), dp(8), dp(16))
        }
    }

    private fun rowMarginParams(): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(8)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
