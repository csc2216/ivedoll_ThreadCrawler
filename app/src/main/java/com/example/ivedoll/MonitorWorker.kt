package com.example.ivedoll

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Worker
import androidx.work.WorkerParameters

class MonitorWorker(private val context: Context, workerParams: WorkerParameters) :
    Worker(context, workerParams) {

    override fun doWork(): Result {
        val crawler = ThreadsCrawler()

        // 🌟 這裡把你想要監控的帳號名稱 (不用加 @) 通通寫進來
        val targetAccounts = listOf("hgmusic_taiwan", "kmonstar_hsinchu", "kmonstar_taichung")

        // 🌟 關鍵字清單：這裡的 "ive" 已經包含大小寫 (IVE, Ive)。如果未來想加 aespa 就補在後面
        val targetKeywords = listOf("ive")

        val prefs = context.getSharedPreferences("ThreadsPrefs", Context.MODE_PRIVATE)
        val notifiedIds = prefs.getStringSet("NOTIFIED_IDS", mutableSetOf()) ?: mutableSetOf()
        val newIdsToSave = mutableSetOf<String>()
        newIdsToSave.addAll(notifiedIds)

        // 使用迴圈，一個帳號一個帳號去巡邏
        for (account in targetAccounts) {
            val posts = crawler.fetchTargetPosts(account, targetKeywords)

            if (posts.isNotEmpty()) {
                for (post in posts) {
                    if (!notifiedIds.contains(post.id)) {
                        sendNotification(post)
                        newIdsToSave.add(post.id)
                    }
                }
            }
        }

        prefs.edit().putStringSet("NOTIFIED_IDS", newIdsToSave).apply()
        return Result.success()
    }

    private fun sendNotification(post: ThreadsCrawler.PostInfo) {
        val channelId = "threads_monitor_channel"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId, "Threads 監控通知", NotificationManager.IMPORTANCE_HIGH
            )
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }

        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.threads.net/@${post.username}/post/${post.id}"))
        val pendingIntent = PendingIntent.getActivity(context, post.id.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE)

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("發現 ${post.username} 包含關鍵字的新貼文！")
            .setContentText(post.text)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            NotificationManagerCompat.from(context).notify(post.id.hashCode(), notification)
        }
    }
}
