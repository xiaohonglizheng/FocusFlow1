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
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel
import androidx.localbroadcastmanager.content.LocalBroadcastManager

class AudioPlayService : Service() {
    private val binder = LocalBinder()
    private var mediaPlayer: MediaPlayer? = null
    private var soundType = 0

    // 计时相关（支持小时+分钟）
    private var totalTime: Long = 25 * 60 * 1000 // 总时长（毫秒）
    private var remainingTime: Long = totalTime // 剩余时长
    private var isCounting = false // 是否正在计时
    private var startTimeStamp: Long = 0 // 开始计时的时间戳
    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var countDownJob: Job? = null

    // SharedPreferences（持久化存储）
    private val sp by lazy {
        getSharedPreferences("FocusFlowTimer", MODE_PRIVATE)
    }

    // 通知栏常量
    private val CHANNEL_ID = "AudioPlayService_Channel"
    private val NOTIFICATION_ID = 1001

    inner class LocalBinder : Binder() {
        fun getService(): AudioPlayService = this@AudioPlayService
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        restoreTimerState()
    }

    // 【修正：支持小时+分钟的总时长】
    fun initAndPlaySound(type: Int, totalHours: Int, totalMinutes: Int) {
        soundType = type
        totalTime = (totalHours * 3600 + totalMinutes * 60) * 1000L // 小时转秒+分钟转秒 → 转毫秒
        remainingTime = totalTime
        startTimeStamp = SystemClock.elapsedRealtime()
        isCounting = true
        saveTimerState()

        // 播放音频
        mediaPlayer?.stop()
        mediaPlayer?.release()
        mediaPlayer = when (type) {
            0 -> MediaPlayer.create(this, R.raw.rain)
            1 -> MediaPlayer.create(this, R.raw.forest)
            else -> MediaPlayer.create(this, R.raw.rain)
        }
        mediaPlayer?.isLooping = true
        mediaPlayer?.start()

        startCountDown()
        startForeground(NOTIFICATION_ID, createNotification())
    }

    // 计时逻辑
    private fun startCountDown() {
        countDownJob?.cancel()
        countDownJob = scope.launch {
            while (isCounting && remainingTime > 0) {
                delay(1000)
                val elapsedTime = SystemClock.elapsedRealtime() - startTimeStamp
                remainingTime = totalTime - elapsedTime
                if (remainingTime < 0) remainingTime = 0
                saveTimerState()
                sendTimerUpdateBroadcast()
            }
            if (remainingTime <= 0) {
                stopCountDownAndSound()
                isCounting = false
                saveTimerState()
            }
        }
    }

    // 【修正：方法名和MainActivity调用一致】
    fun resumeCountDownAndSound() {
        if (!isCounting && remainingTime > 0) {
            isCounting = true
            startTimeStamp = SystemClock.elapsedRealtime() - (totalTime - remainingTime)
            mediaPlayer?.start()
            startCountDown()
            updateNotification()
        }
    }

    // 【修正：方法名和MainActivity调用一致】
    fun pauseCountDownAndSound() {
        isCounting = false
        countDownJob?.cancel()
        mediaPlayer?.pause()
        saveTimerState()
        updateNotification()
    }

    // 【修正：方法名和MainActivity调用一致】
    fun stopCountDownAndSound() {
        isCounting = false
        countDownJob?.cancel()
        mediaPlayer?.stop()
        mediaPlayer?.release()
        mediaPlayer = null
        remainingTime = totalTime
        saveTimerState()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    // 持久化存储
    private fun saveTimerState() {
        sp.edit()
            .putLong("totalTime", totalTime)
            .putLong("remainingTime", remainingTime)
            .putBoolean("isCounting", isCounting)
            .putLong("startTimeStamp", startTimeStamp)
            .putInt("soundType", soundType)
            .apply()
    }

    private fun restoreTimerState() {
        totalTime = sp.getLong("totalTime", 25 * 60 * 1000)
        remainingTime = sp.getLong("remainingTime", totalTime)
        isCounting = sp.getBoolean("isCounting", false)
        startTimeStamp = sp.getLong("startTimeStamp", 0)
        soundType = sp.getInt("soundType", 0)

        if (isCounting && remainingTime > 0) {
            mediaPlayer = when (soundType) {
                0 -> MediaPlayer.create(this, R.raw.rain)
                1 -> MediaPlayer.create(this, R.raw.forest)
                else -> MediaPlayer.create(this, R.raw.rain)
            }
            mediaPlayer?.isLooping = true
            mediaPlayer?.start()
            startCountDown()
            startForeground(NOTIFICATION_ID, createNotification())
        }
    }

    // 广播更新
    private fun sendTimerUpdateBroadcast() {
        val intent = Intent("com.example.focusflow1.TIMER_UPDATE")
        intent.putExtra("remainingTime", remainingTime)
        // 改用LocalBroadcast发送
        LocalBroadcastManager.getInstance(this).sendBroadcast(intent)
    }

    // 更新通知
    private fun updateNotification() {
        val notification = createNotification()
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, notification)
    }

    // 创建通知渠道
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "白噪音播放", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    // 创建通知
    private fun createNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val hours = (remainingTime / 1000 / 3600).toString().padStart(2, '0')
        val minutes = ((remainingTime / 1000 % 3600) / 60).toString().padStart(2, '0')
        val seconds = (remainingTime / 1000 % 60).toString().padStart(2, '0')
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("专注中")
            .setContentText("剩余时间：$hours:$minutes:$seconds | 播放${if (soundType == 0) "雨声" else "林涛"}")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    // 【修正：提供MainActivity需要的方法】
    fun getRemainingTime(): Long = remainingTime
    fun isTimerRunning(): Boolean = isCounting

    override fun onBind(intent: Intent): IBinder {
        return binder
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        mediaPlayer?.release()
        scope.cancel()
    }
}