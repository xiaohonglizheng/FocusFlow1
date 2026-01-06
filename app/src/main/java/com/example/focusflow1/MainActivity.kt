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
import androidx.localbroadcastmanager.content.LocalBroadcastManager // 新增导入

class MainActivity : AppCompatActivity(), View.OnClickListener {
    private lateinit var binding: ActivityMainBinding
    private var selectedSoundType = 0
    private var audioService: AudioPlayService? = null
    private var isServiceBound = false

    // 广播接收器（改用LocalBroadcast）
    private val timerUpdateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val remainingTime = intent?.getLongExtra("remainingTime", 25 * 60 * 1000L) ?: 25 * 60 * 1000L
            binding.countDownView.updateRemainingTime(remainingTime)
        }
    }

    // 服务连接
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

        // 初始化倒计时
        binding.countDownView.setTotalTime(0, 25)

        // Spinner事件
        binding.soundSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                selectedSoundType = position
                val bgResId = if (position == 0) R.drawable.bg_rain else R.drawable.bg_forest
                binding.root.setBackgroundResource(bgResId)
                Toast.makeText(this@MainActivity, "已选择：${parent?.getItemAtPosition(position)}", Toast.LENGTH_SHORT).show()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        // 绑定按钮
        binding.startBtn.setOnClickListener(this)
        binding.pauseBtn.setOnClickListener(this)
        binding.stopBtn.setOnClickListener(this)

        // 启动服务
        initAudioService()

        // 【核心修改】用LocalBroadcastManager注册广播（无标记要求）
        LocalBroadcastManager.getInstance(this).registerReceiver(
            timerUpdateReceiver,
            IntentFilter("com.example.focusflow1.TIMER_UPDATE")
        )
    }

    // 初始化音频服务
    private fun initAudioService() {
        val serviceIntent = Intent(this, AudioPlayService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
        bindService(serviceIntent, serviceConnection, Context.BIND_AUTO_CREATE)
    }

    // 读取输入时间
    private fun getInputTime(): Pair<Int, Int> {
        val hourStr = binding.timerHourEt.text.toString().trim()
        val minuteStr = binding.timerMinuteEt.text.toString().trim()

        val hours = hourStr.takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
        val minutes = minuteStr.takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 25

        if (hours * 60 + minutes < 1 || minutes >= 60) {
            Toast.makeText(this, "请输入有效时长（分钟1-59）", Toast.LENGTH_SHORT).show()
            return Pair(0, 25)
        }
        return Pair(hours, minutes)
    }

    // 恢复UI状态
    private fun restoreUIState() {
        audioService?.let {
            binding.countDownView.updateRemainingTime(it.getRemainingTime())
            val isRunning = it.isTimerRunning()
            binding.startBtn.isEnabled = !isRunning
            binding.pauseBtn.isEnabled = isRunning
            binding.stopBtn.isEnabled = isRunning
        }
    }

    // 按钮点击
    override fun onClick(v: View?) {
        val service = audioService ?: run {
            Toast.makeText(this, "服务未就绪", Toast.LENGTH_SHORT).show()
            return
        }
        val (hours, minutes) = getInputTime()

        when (v?.id) {
            R.id.startBtn -> {
                binding.countDownView.setTotalTime(hours, minutes)
                if (service.isTimerRunning()) {
                    service.resumeCountDownAndSound()
                    Toast.makeText(this, "恢复计时", Toast.LENGTH_SHORT).show()
                } else {
                    service.initAndPlaySound(selectedSoundType, hours, minutes)
                    Toast.makeText(this, "开始${hours}小时${minutes}分钟专注", Toast.LENGTH_SHORT).show()
                }
                binding.startBtn.isEnabled = false
                binding.pauseBtn.isEnabled = true
                binding.stopBtn.isEnabled = true
            }
            R.id.pauseBtn -> {
                service.pauseCountDownAndSound()
                binding.startBtn.isEnabled = true
                binding.pauseBtn.isEnabled = false
                Toast.makeText(this, "暂停计时", Toast.LENGTH_SHORT).show()
            }
            R.id.stopBtn -> {
                service.stopCountDownAndSound()
                binding.countDownView.setTotalTime(hours, minutes)
                binding.countDownView.stopCountDown()
                binding.startBtn.isEnabled = true
                binding.pauseBtn.isEnabled = false
                binding.stopBtn.isEnabled = false
                Toast.makeText(this, "结束计时", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 重新注册LocalBroadcast
        LocalBroadcastManager.getInstance(this).registerReceiver(
            timerUpdateReceiver,
            IntentFilter("com.example.focusflow1.TIMER_UPDATE")
        )
        if (isServiceBound) restoreUIState()
    }

    override fun onPause() {
        super.onPause()
        // 注销LocalBroadcast
        LocalBroadcastManager.getInstance(this).unregisterReceiver(timerUpdateReceiver)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isServiceBound) unbindService(serviceConnection)
        audioService = null
        // 最终注销广播
        LocalBroadcastManager.getInstance(this).unregisterReceiver(timerUpdateReceiver)
    }
}