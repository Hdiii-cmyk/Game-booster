package com.gamebooster

import android.app.Activity
import android.app.ActivityManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var ramText: TextView
    private lateinit var gameList: LinearLayout
    private lateinit var dndSwitch: Switch
    private var savedFilter: Int? = null

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(32), dp(16), dp(16))
            setBackgroundColor(Color.parseColor("#121212"))
        }

        root.addView(TextView(this).apply {
            text = "Game Booster"
            textSize = 26f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
        })

        ramText = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.parseColor("#B0B0B0"))
            setPadding(0, dp(8), 0, dp(12))
        }
        root.addView(ramText)

        root.addView(Button(this).apply {
            text = "Bersihkan RAM sekarang"
            setOnClickListener {
                val n = cleanRam()
                Toast.makeText(context, "Menutup proses latar belakang: $n aplikasi", Toast.LENGTH_SHORT).show()
                updateRam()
            }
        })

        dndSwitch = Switch(this).apply {
            text = "Mode Jangan Ganggu saat main"
            setTextColor(Color.WHITE)
            setPadding(0, dp(12), 0, dp(12))
            setOnCheckedChangeListener { _, checked ->
                if (checked && !notifManager().isNotificationPolicyAccessGranted) {
                    isChecked = false
                    Toast.makeText(context, "Beri izin dulu, lalu aktifkan lagi", Toast.LENGTH_LONG).show()
                    startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                }
            }
        }
        root.addView(dndSwitch)

        root.addView(TextView(this).apply {
            text = "Ketuk game untuk boost + buka"
            textSize = 14f
            setTextColor(Color.parseColor("#80CBC4"))
            setPadding(0, dp(8), 0, dp(8))
        })

        gameList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ScrollView(this).apply { addView(gameList) })

        setContentView(root)
        loadGames()
    }

    override fun onResume() {
        super.onResume()
        updateRam()
        val nm = notifManager()
        savedFilter?.let {
            if (nm.isNotificationPolicyAccessGranted) nm.setInterruptionFilter(it)
            savedFilter = null
        }
    }

    private fun notifManager() = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun updateRam() {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val free = mi.availMem / (1024 * 1024)
        val total = mi.totalMem / (1024 * 1024)
        ramText.text = "RAM kosong: $free MB dari $total MB"
    }

    private fun launcherApps(): List<ResolveInfo> {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(i, 0)
            .filter { it.activityInfo.packageName != packageName }
    }

    private fun cleanRam(): Int {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val apps = launcherApps()
        apps.forEach { am.killBackgroundProcesses(it.activityInfo.packageName) }
        return apps.size
    }

    private fun loadGames() {
        val all = launcherApps()
        var games = all.filter {
            it.activityInfo.applicationInfo.category == ApplicationInfo.CATEGORY_GAME
        }
        var note = ""
        if (games.isEmpty()) {
            games = all
            note = "Tidak ada game terdeteksi, menampilkan semua aplikasi"
        }
        if (note.isNotEmpty()) {
            gameList.addView(TextView(this).apply {
                text = note
                setTextColor(Color.parseColor("#FFB74D"))
                setPadding(0, 0, 0, dp(8))
            })
        }
        games.sortedBy { it.loadLabel(packageManager).toString().lowercase() }.forEach { ri ->
            val pkg = ri.activityInfo.packageName
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8), dp(10), dp(8), dp(10))
                setOnClickListener { boostAndLaunch(pkg) }
            }
            row.addView(android.widget.ImageView(this).apply {
                setImageDrawable(ri.loadIcon(packageManager))
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
            })
            row.addView(TextView(this).apply {
                text = ri.loadLabel(packageManager)
                textSize = 17f
                setTextColor(Color.WHITE)
                setPadding(dp(14), 0, 0, 0)
            })
            gameList.addView(row)
        }
    }

    private fun boostAndLaunch(pkg: String) {
        cleanRam()
        val nm = notifManager()
        if (dndSwitch.isChecked && nm.isNotificationPolicyAccessGranted) {
            savedFilter = nm.currentInterruptionFilter
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        }
        val launch = packageManager.getLaunchIntentForPackage(pkg)
        if (launch != null) {
            startActivity(launch)
        } else {
            Toast.makeText(this, "Tidak bisa membuka aplikasi", Toast.LENGTH_SHORT).show()
        }
    }
}
