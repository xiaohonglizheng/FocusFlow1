package com.example.focusflow1

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.os.IBinder
import android.view.View
import android.widget.AdapterView
import android.widget.Toast
import com.example.focusflow1.databinding.ActivityMainBinding
import android.os.Build
import androidx.localbroadcastmanager.content.LocalBroadcastManager

class MainActivity : AppCompatActivity(), View.OnClickListener {
    private lateinit var binding: ActivityMainBinding
    private var selectedSoundType = 0
    private var audioService: AudioPlayService? = null
    private var isServiceBound = false
    // 记录用户输入的原始时长（用于重新开始）
    private var inputHours = 0
    private var inputMinutes = 25

    private val timerUpdateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val remainingTime = intent?.getLongExtra("remainingTime", 25 * 60 * 1000L) ?: 25 * 60 * 1000L
            binding.countDownView.updateRemainingTime(remainingTime)
        }
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(className: ComponentName, service: IBinder) {
            val binder = service as AudioPlayService.LocalBinder
            audioService = binder.getService()
            isServiceBound = true
            restoreUIState()
        }

        override fun onServiceDisconnected(arg0: ComponentName) {
            isServiceBound = false
            audioService = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // 初始化倒计时（默认25分钟）
        binding.countDownView.setTotalTime(inputHours, inputMinutes)

        // 初始化按钮文本
        binding.startBtn.text = "开始专注"
        binding.pauseBtn.text = "暂停"
        binding.stopBtn.text = "结束"

        // Spinner事件 - 切换音效类型和背景
        binding.soundSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                selectedSoundType = position
                val bgResId = if (position == 0) R.drawable.bg_rain else R.drawable.bg_forest
                binding.root.setBackgroundResource(bgResId)
                Toast.makeText(this@MainActivity, "已选择：${parent?.getItemAtPosition(position)}", Toast.LENGTH_SHORT).show()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        // 绑定按钮点击事件
        binding.startBtn.setOnClickListener(this)
        binding.pauseBtn.setOnClickListener(this)
        binding.stopBtn.setOnClickListener(this)

        // 启动并绑定音频服务
        initAudioService()

        // 注册计时器更新广播
        LocalBroadcastManager.getInstance(this).registerReceiver(
            timerUpdateReceiver,
            IntentFilter("com.example.focusflow1.TIMER_UPDATE")
        )
    }

    /**
     * 初始化音频服务（启动+绑定）
     */
    private fun initAudioService() {
        val serviceIntent = Intent(this, AudioPlayService::class.java)
        // 启动服务（保证后台运行）
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
        // 绑定服务
        bindService(serviceIntent, serviceConnection, Context.BIND_AUTO_CREATE)
    }

    /**
     * 读取并校验用户输入的时间（小时+分钟）
     * @return 校验后的小时和分钟 Pair，无效则返回null
     */
    private fun getInputTime(): Pair<Int, Int>? {
        val hourStr = binding.timerHourEt.text.toString().trim()
        val minuteStr = binding.timerMinuteEt.text.toString().trim()

        // 转换为数字，空值/非数字处理
        val hours = hourStr.toIntOrNull() ?: 0
        val minutes = minuteStr.toIntOrNull() ?: -1

        // 校验规则：总时长>0，分钟在1-59之间
        if (minutes < 1 || minutes >= 60 || (hours == 0 && minutes < 1)) {
            Toast.makeText(this, "请输入有效时长（分钟1-59，总时长≥1分钟）", Toast.LENGTH_SHORT).show()
            return null // 无效输入返回null
        }
        // 记录用户输入的原始时长
        inputHours = hours
        inputMinutes = minutes
        return Pair(hours, minutes)
    }

    /**
     * 恢复UI状态（从Service读取当前状态，更新按钮文本和可用性）
     */
    private fun restoreUIState() {
        audioService?.let { service ->
            // 更新倒计时显示
            binding.countDownView.updateRemainingTime(service.getRemainingTime())
            // 获取计时器运行状态
            val isRunning = service.isTimerRunning()
            val isPaused = !isRunning && service.getRemainingTime() > 0 && service.hasTimerStarted()

            // 更新按钮文本和可用性
            if (isRunning) {
                // 正在运行：开始→重新开始，暂停可用，结束可用
                binding.startBtn.text = "重新开始"
                binding.startBtn.isEnabled = true // 重新开始可点击
                binding.pauseBtn.text = "暂停"
                binding.pauseBtn.isEnabled = true
                binding.stopBtn.isEnabled = true
            } else if (isPaused) {
                // 已暂停：开始→重新开始，暂停→继续，结束可用
                binding.startBtn.text = "重新开始"
                binding.startBtn.isEnabled = true
                binding.pauseBtn.text = "继续"
                binding.pauseBtn.isEnabled = true
                binding.stopBtn.isEnabled = true
            } else {
                // 未开始/已停止：恢复初始状态
                binding.startBtn.text = "开始专注"
                binding.startBtn.isEnabled = true
                binding.pauseBtn.text = "暂停"
                binding.pauseBtn.isEnabled = false
                binding.stopBtn.isEnabled = false
            }
        }
    }

    /**
     * 按钮点击事件处理（核心：根据按钮文本判断操作）
     */
    override fun onClick(v: View?) {
        // 检查服务是否就绪
        val service = audioService ?: run {
            Toast.makeText(this, "音频服务未就绪，请稍后重试", Toast.LENGTH_SHORT).show()
            return
        }

        when (v?.id) {
            R.id.startBtn -> handleStartOrRestartClick(service)
            R.id.pauseBtn -> handlePauseOrContinueClick(service)
            R.id.stopBtn -> handleStopClick(service)
        }
    }

    /**
     * 处理「开始专注/重新开始」按钮点击
     */
    private fun handleStartOrRestartClick(service: AudioPlayService) {
        // 先校验输入
        val timePair = getInputTime() ?: return
        val (hours, minutes) = timePair

        // 更新倒计时视图为输入的时长
        binding.countDownView.setTotalTime(hours, minutes)

        // 无论是否暂停，点击「重新开始」都重置为输入时长并启动
        service.initAndPlaySound(selectedSoundType, hours, minutes)
        Toast.makeText(this, "开始${hours}小时${minutes}分钟专注！", Toast.LENGTH_SHORT).show()

        // 更新按钮状态：开始→重新开始，暂停→暂停（可用），结束可用
        binding.startBtn.text = "重新开始"
        binding.pauseBtn.text = "暂停"
        binding.pauseBtn.isEnabled = true
        binding.stopBtn.isEnabled = true
    }

    /**
     * 处理「暂停/继续」按钮点击
     */
    private fun handlePauseOrContinueClick(service: AudioPlayService) {
        val buttonText = binding.pauseBtn.text.toString()
        if (buttonText == "暂停") {
            // 当前是暂停：执行暂停操作
            service.pauseCountDownAndSound()
            binding.pauseBtn.text = "继续"
            Toast.makeText(this, "已暂停专注", Toast.LENGTH_SHORT).show()
        } else if (buttonText == "继续") {
            // 当前是继续：执行恢复操作
            service.resumeCountDownAndSound()
            binding.pauseBtn.text = "暂停"
            Toast.makeText(this, "已恢复专注", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * 处理「结束」按钮点击
     */
    private fun handleStopClick(service: AudioPlayService) {
        // 停止计时和音效
        service.stopCountDownAndSound()
        // 重置倒计时视图为用户输入的原始时长
        binding.countDownView.setTotalTime(inputHours, inputMinutes)
        binding.countDownView.stopCountDown()
        // 恢复按钮初始状态
        binding.startBtn.text = "开始专注"
        binding.pauseBtn.text = "暂停"
        binding.pauseBtn.isEnabled = false
        binding.stopBtn.isEnabled = false
        Toast.makeText(this, "已结束专注", Toast.LENGTH_SHORT).show()
    }

    override fun onResume() {
        super.onResume()
        // 重新注册广播
        LocalBroadcastManager.getInstance(this).registerReceiver(
            timerUpdateReceiver,
            IntentFilter("com.example.focusflow1.TIMER_UPDATE")
        )
        // 恢复UI状态
        if (isServiceBound) {
            restoreUIState()
        }
    }

    override fun onPause() {
        super.onPause()
        // 注销广播，避免内存泄漏
        try {
            LocalBroadcastManager.getInstance(this).unregisterReceiver(timerUpdateReceiver)
        } catch (e: IllegalArgumentException) {
            e.printStackTrace()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // 解绑服务
        if (isServiceBound) {
            unbindService(serviceConnection)
            isServiceBound = false
        }
        // 清空服务引用
        audioService = null
        // 注销广播
        LocalBroadcastManager.getInstance(this).unregisterReceiver(timerUpdateReceiver)
    }
}