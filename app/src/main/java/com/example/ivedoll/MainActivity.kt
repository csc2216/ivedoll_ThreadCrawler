package com.example.ivedoll

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (!isGranted) {
            Toast.makeText(this, "請允許通知權限，否則無法收到通知！", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(50, 50, 50, 50)
        }

        val infoText = TextView(this).apply {
            text = "正在監控帳號：\n@hgmusic_taiwan\n@kmonstar_hsinchu\n@kmonstar_taichung\n\n關鍵字：ive\n頻率：每 2 小時檢查一次"
            textSize = 16f
            setPadding(0, 0, 0, 50)
        }

        val startButton = Button(this).apply {
            text = "啟動兩小時背景監控"
            setOnClickListener {
                startMonitoring()
            }
        }

        val testButton = Button(this).apply {
            text = "立即測試抓取 (巡邏所有帳號)"
            setOnClickListener {
                infoText.text = "🔍 正在巡邏所有帳號，請稍候..."

                Thread {
                    try {
                        val crawler = ThreadsCrawler()

                        // 🌟 這裡同步設定測試用的帳號與關鍵字清單
                        val targetAccounts = listOf("hgmusic_taiwan", "kmonstar_hsinchu", "kmonstar_taichung")
                        val targetKeywords = listOf("ive")

                        var allPostsText = ""
                        var totalFound = 0

                        // 把每個帳號抓到的結果串聯起來顯示在畫面上
                        for (account in targetAccounts) {
                            val posts = crawler.fetchTargetPosts(account, targetKeywords)
                            if (posts.isNotEmpty()) {
                                totalFound += posts.size
                                allPostsText += "\n\n==== @$account 找到 ${posts.size} 篇 ====\n"
                                for ((index, post) in posts.withIndex()) {
                                    allPostsText += "--- 第 ${index + 1} 篇 ---\n${post.text}\n"
                                }
                            }
                        }

                        runOnUiThread {
                            if (totalFound > 0) {
                                infoText.text = "✅ 巡邏完畢！總共找到 $totalFound 篇符合條件的貼文：$allPostsText"
                                Toast.makeText(this@MainActivity, "成功！", Toast.LENGTH_SHORT).show()
                            } else {
                                infoText.text = "❌ 巡邏完畢！這三個帳號的最新貼文都沒有你的關鍵字。"
                            }
                        }
                    } catch (e: Exception) {
                        runOnUiThread {
                            infoText.text = "⚠️ 發生系統錯誤：\n${e.message}"
                        }
                    }
                }.start()
            }
        }

        val forceNotifyButton = Button(this).apply {
            text = "⚡ 立即觸發推播測試 (強制叫醒小精靈)"
            setOnClickListener {
                val prefs = getSharedPreferences("ThreadsPrefs", Context.MODE_PRIVATE)
                prefs.edit().clear().apply()
                val workRequest = OneTimeWorkRequestBuilder<MonitorWorker>().build()
                WorkManager.getInstance(this@MainActivity).enqueue(workRequest)
                Toast.makeText(this@MainActivity, "已洗去記憶並強制觸發！請稍候 3~5 秒看通知", Toast.LENGTH_LONG).show()
            }
        }

        layout.addView(infoText)
        layout.addView(startButton)
        layout.addView(testButton)
        layout.addView(forceNotifyButton)
        setContentView(layout)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun startMonitoring() {
        val constraints = androidx.work.Constraints.Builder()
            .setRequiredNetworkType(androidx.work.NetworkType.CONNECTED)
            .build()

        val workRequest = PeriodicWorkRequestBuilder<MonitorWorker>(2, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "ThreadsMonitorTask",
            androidx.work.ExistingPeriodicWorkPolicy.REPLACE,
            workRequest
        )

        Toast.makeText(this, "✅ 兩小時定時器已穩固設定！即使重開機或滑掉 App 也會繼續執行", Toast.LENGTH_LONG).show()
    }
}
