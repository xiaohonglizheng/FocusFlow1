package com.example.focusflow1

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.Toast
import com.example.focusflow1.databinding.ActivityMainBinding // ViewBinding自动生成的类

class MainActivity : AppCompatActivity(), View.OnClickListener {

    // ViewBinding实例
    private lateinit var binding: ActivityMainBinding
    private var selectedSoundType = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 初始化ViewBinding
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // 1. 设置倒计时时长（25分钟）
        binding.countDownView.setTotalTime(25)

        // 2. 绑定Spinner选择事件
        binding.soundSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                selectedSoundType = position
                Toast.makeText(this@MainActivity, "选择了：${parent?.getItemAtPosition(position)}", Toast.LENGTH_SHORT).show()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        // 3. 绑定按钮点击事件
        binding.startBtn.setOnClickListener(this)
        binding.pauseBtn.setOnClickListener(this)
        binding.stopBtn.setOnClickListener(this)
    }

    override fun onClick(v: View?) {
        when (v?.id) {
            R.id.startBtn -> {
                binding.countDownView.startCountDown()
                binding.startBtn.isEnabled = false
                binding.pauseBtn.isEnabled = true
                binding.stopBtn.isEnabled = true
            }
            R.id.pauseBtn -> {
                binding.countDownView.pauseCountDown()
                binding.startBtn.isEnabled = true
                binding.pauseBtn.isEnabled = false
            }
            R.id.stopBtn -> {
                binding.countDownView.stopCountDown()
                binding.startBtn.isEnabled = true
                binding.pauseBtn.isEnabled = false
                binding.stopBtn.isEnabled = false
            }
        }
    }

    private fun getSoundName(type: Int): String {
        return if (type == 0) "雨声" else "林涛"
    }
}