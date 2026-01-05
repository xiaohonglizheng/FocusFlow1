package com.example.focusflow1

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.view.View
import android.widget.AdapterView
import android.widget.Toast
import com.example.focusflow1.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity(), View.OnClickListener {
    private lateinit var binding: ActivityMainBinding
    private var selectedSoundType = 0
    // Service相关
    private var audioService: AudioPlayService? = null
    private var isServiceBound = false

    // Service连接回调
    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(className: ComponentName, service: IBinder) {
            val binder = service as AudioPlayService.LocalBinder
            audioService = binder.getService()
            isServiceBound = true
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

        // 1. 设置倒计时时长（25分钟）
        binding.countDownView.setTotalTime(25)

        // 2. 绑定Spinner选择事件
        binding.soundSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                selectedSoundType = position
                // 新增：根据选择的白噪音类型切换背景
                val bgResId = if (position == 0) {
                    R.drawable.bg_rain // 雨声对应雨声背景
                } else {
                    R.drawable.bg_forest // 林涛对应林涛背景
                }
                // 设置布局根节点的背景
                binding.root.setBackgroundResource(bgResId)

                Toast.makeText(this@MainActivity, "选择了：${parent?.getItemAtPosition(position)}", Toast.LENGTH_SHORT).show()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        // 3. 绑定按钮点击事件
        binding.startBtn.setOnClickListener(this)
        binding.pauseBtn.setOnClickListener(this)
        binding.stopBtn.setOnClickListener(this)

        // 4. 绑定Service
        val intent = Intent(this, AudioPlayService::class.java)
        bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
    }

    override fun onClick(v: View?) {
        when (v?.id) {
            R.id.startBtn -> {
                // 开始倒计时
                binding.countDownView.startCountDown()
                // 播放白噪音
                audioService?.initAndPlaySound(selectedSoundType)
                // 更新按钮状态
                binding.startBtn.isEnabled = false
                binding.pauseBtn.isEnabled = true
                binding.stopBtn.isEnabled = true
                Toast.makeText(this, "开始专注！播放${getSoundName(selectedSoundType)}", Toast.LENGTH_SHORT).show()
            }
            R.id.pauseBtn -> {
                // 暂停倒计时
                binding.countDownView.pauseCountDown()
                // 暂停音频
                audioService?.pauseSound()
                // 更新按钮状态
                binding.startBtn.isEnabled = true
                binding.pauseBtn.isEnabled = false
                Toast.makeText(this, "暂停专注", Toast.LENGTH_SHORT).show()
            }
            R.id.stopBtn -> {
                // 停止并重置倒计时
                binding.countDownView.stopCountDown()
                // 停止音频
                audioService?.stopSound()
                // 更新按钮状态
                binding.startBtn.isEnabled = true
                binding.pauseBtn.isEnabled = false
                binding.stopBtn.isEnabled = false
                Toast.makeText(this, "结束专注", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 根据类型获取白噪音名称
    private fun getSoundName(type: Int): String {
        return if (type == 0) "雨声" else "林涛"
    }

    override fun onDestroy() {
        super.onDestroy()
        // 解绑Service
        if (isServiceBound) {
            unbindService(serviceConnection)
            isServiceBound = false
        }
    }
}