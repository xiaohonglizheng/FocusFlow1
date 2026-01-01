package com.example.focusflow1

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.media.MediaPlayer
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

class AudioPlayService : Service() {
    // Binder用于Activity和Service通信
    private val binder = LocalBinder()
    // MediaPlayer实例
    private var mediaPlayer: MediaPlayer? = null
    // 当前选中的音频类型（0=雨声，1=林涛）
    private var soundType = 0

    // 通知栏相关常量
    private val CHANNEL_ID = "AudioPlayService_Channel"
    private val NOTIFICATION_ID = 1001

    inner class LocalBinder : Binder() {
        fun getService(): AudioPlayService = this@AudioPlayService
    }

    override fun onCreate() {
        super.onCreate()
        // 创建通知渠道（Android 8.0+必需）
        createNotificationChannel()
    }

    // 初始化并播放音频
    fun initAndPlaySound(type: Int) {
        soundType = type
        // 停止之前的播放
        mediaPlayer?.stop()
        mediaPlayer?.release()

        // 根据类型初始化MediaPlayer
        mediaPlayer = when (type) {
            0 -> MediaPlayer.create(this, R.raw.rain) // 雨声
            1 -> MediaPlayer.create(this, R.raw.forest) // 林涛
            else -> MediaPlayer.create(this, R.raw.rain)
        }
        // 设置循环播放
        mediaPlayer?.isLooping = true
        // 开始播放
        mediaPlayer?.start()

        // 启动为前台Service（显示通知栏）
        startForeground(NOTIFICATION_ID, createNotification())
    }

    // 暂停音频
    fun pauseSound() {
        mediaPlayer?.pause()
    }

    // 继续播放音频
    fun resumeSound() {
        if (mediaPlayer?.isPlaying == false) {
            mediaPlayer?.start()
        }
    }

    // 停止音频
    fun stopSound() {
        mediaPlayer?.stop()
        mediaPlayer?.release()
        mediaPlayer = null
        // 停止前台Service（移除通知栏）
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf() // 停止Service
    }

    // 创建通知渠道
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "白噪音播放",
                NotificationManager.IMPORTANCE_LOW // 低优先级，不打扰用户
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    // 创建通知栏
    private fun createNotification(): Notification {
        // 点击通知栏回到MainActivity
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("专注中")
            .setContentText("正在播放${if (soundType == 0) "雨声" else "林涛"}白噪音")
            .setSmallIcon(R.mipmap.ic_launcher) // 用APP图标
            .setContentIntent(pendingIntent)
            .setOngoing(true) // 不可手动关闭
            .build()
    }

    override fun onBind(intent: Intent): IBinder {
        return binder
    }

    override fun onDestroy() {
        super.onDestroy()
        // 销毁时释放MediaPlayer
        mediaPlayer?.release()
        mediaPlayer = null
    }
}