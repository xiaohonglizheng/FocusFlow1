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
    private var totalTime: Long = 25 * 60 * 1000 // 修正：25分钟=25×60×1000毫秒（初始值正确，需保证计算逻辑一致）
    private var remainingTime: Long = totalTime // 剩余时长
    private var isCounting = false // 是否正在计时
    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var countDownJob: Job? = null

    // 标记计时器是否已启动（用于区分“未开始”和“已暂停”）
    private var isTimerStarted = false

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

    // 初始化并播放声音（核心修复：时间单位换算）
    fun initAndPlaySound(type: Int, totalHours: Int, totalMinutes: Int) {
        // 先释放可能存在的资源
        releaseMediaPlayer()

        soundType = type
        // 修复：(小时×60 + 分钟) → 总分钟数 → 转秒 ×60 → 转毫秒 ×1000
        totalTime = (totalHours * 60L + totalMinutes) * 60 * 1000L
        remainingTime = totalTime
        isTimerStarted = true
        isCounting = true
        saveTimerState()

        // 初始化并播放音频
        mediaPlayer = when (type) {
            0 -> MediaPlayer.create(this, R.raw.rain)
            1 -> MediaPlayer.create(this, R.raw.forest)
            else -> MediaPlayer.create(this, R.raw.rain)
        }.apply {
            isLooping = true
            start()
        }

        startCountDown()
        startForeground(NOTIFICATION_ID, createNotification())
    }

    // 计时逻辑（每秒减1000毫秒=1秒，逻辑正确）
    private fun startCountDown() {
        countDownJob?.cancel()
        countDownJob = scope.launch {
            while (isCounting && remainingTime > 0) {
                delay(1000)
                remainingTime -= 1000 // 每次减少1秒，逻辑正确
                if (remainingTime < 0) remainingTime = 0
                saveTimerState()
                sendTimerUpdateBroadcast()
                updateNotification()
            }
            if (remainingTime <= 0) {
                stopCountDownAndSound()
                isCounting = false
                saveTimerState()
            }
        }
    }

    // 恢复计时和声音
    fun resumeCountDownAndSound() {
        if (!isCounting && remainingTime > 0 && isTimerStarted) {
            isCounting = true
            mediaPlayer?.start() ?: run {
                // 当MediaPlayer为空时重新创建
                mediaPlayer = when (soundType) {
                    0 -> MediaPlayer.create(this, R.raw.rain)
                    1 -> MediaPlayer.create(this, R.raw.forest)
                    else -> MediaPlayer.create(this, R.raw.rain)
                }.apply {
                    isLooping = true
                    start()
                }
            }
            startCountDown()
        }
    }

    // 暂停计时和声音
    fun pauseCountDownAndSound() {
        if (isCounting) {
            isCounting = false
            countDownJob?.cancel()
            mediaPlayer?.pause()
            saveTimerState()
            updateNotification()
        }
    }

    // 停止计时和声音
    fun stopCountDownAndSound() {
        countDownJob?.cancel()
        countDownJob = null
        releaseMediaPlayer()
        remainingTime = 0
        isTimerStarted = false
        isCounting = false
        saveTimerState()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    // 释放MediaPlayer资源
    private fun releaseMediaPlayer() {
        mediaPlayer?.apply {
            if (isPlaying) stop()
            release()
        }
        mediaPlayer = null
    }

    // 持久化存储
    private fun saveTimerState() {
        sp.edit()
            .putLong("totalTime", totalTime)
            .putLong("remainingTime", remainingTime)
            .putBoolean("isCounting", isCounting)
            .putBoolean("isTimerStarted", isTimerStarted)
            .putInt("soundType", soundType)
            .apply()
    }

    private fun restoreTimerState() {
        totalTime = sp.getLong("totalTime", 25 * 60 * 60 * 1000L) // 修正初始值
        remainingTime = sp.getLong("remainingTime", totalTime)
        isCounting = sp.getBoolean("isCounting", false)
        isTimerStarted = sp.getBoolean("isTimerStarted", false)
        soundType = sp.getInt("soundType", 0)

        if (isCounting && remainingTime > 0 && isTimerStarted) {
            mediaPlayer = when (soundType) {
                0 -> MediaPlayer.create(this, R.raw.rain)
                1 -> MediaPlayer.create(this, R.raw.forest)
                else -> MediaPlayer.create(this, R.raw.rain)
            }.apply {
                isLooping = true
                start()
            }
            startCountDown()
            startForeground(NOTIFICATION_ID, createNotification())
        }
    }

    // 广播更新
    private fun sendTimerUpdateBroadcast() {
        val intent = Intent("com.example.focusflow1.TIMER_UPDATE")
        intent.putExtra("remainingTime", remainingTime)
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
            val channel = NotificationChannel(
                CHANNEL_ID,
                "白噪音播放",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setSound(null, null) // 移除通知声音
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    // 创建通知
    private fun createNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        // 时间格式化（毫秒→时:分:秒，逻辑正确）
        val hours = (remainingTime / 1000 / 3600).toString().padStart(2, '0')
        val minutes = ((remainingTime / 1000 % 3600) / 60).toString().padStart(2, '0')
        val seconds = (remainingTime / 1000 % 60).toString().padStart(2, '0')
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("专注中")
            .setContentText("剩余时间：$hours:$minutes:$seconds | 播放${if (soundType == 0) "雨声" else "林涛"}")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setSound(null) // 确保没有通知声音
            .build()
    }

    // 提供MainActivity需要的方法
    fun getRemainingTime(): Long = remainingTime
    fun isTimerRunning(): Boolean = isCounting
    fun hasTimerStarted(): Boolean = isTimerStarted

    override fun onBind(intent: Intent): IBinder {
        return binder
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        releaseMediaPlayer()
        scope.cancel()
    }
}