package com.example.focusflow1 // 必须和MainActivity同包

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import kotlinx.coroutines.* // 新增：协程的导入
import java.util.*

class CountDownView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var totalTime: Long = 25 * 60 * 1000 // 25分钟
    private var remainingTime: Long = totalTime
    private var isRunning = false
    private var countDownJob: Job? = null // 协程任务

    // 画笔
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        Color.parseColor("#CCFFFFFF") // 半透明白色
        style = Paint.Style.FILL
    }
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#AA6200EE") // 半透明紫色
        style = Paint.Style.FILL
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = 60f
        textAlign = Paint.Align.CENTER
        strokeWidth = 2f
        style = Paint.Style.FILL_AND_STROKE
    }

    private var centerX = 0f
    private var centerY = 0f
    private var radius = 0f

    // 预览适配
    init {
        if (isInEditMode) {
            remainingTime = totalTime
            invalidate()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        centerX = w / 2f
        centerY = h / 2f
        radius = minOf(w, h) / 2f * 0.8f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        // 绘制背景圆
        canvas.drawCircle(centerX, centerY, radius, bgPaint)
        // 绘制进度扇形
        val progress = remainingTime.toFloat() / totalTime
        val sweepAngle = 360f * progress
        canvas.drawArc(
            centerX - radius, centerY - radius,
            centerX + radius, centerY + radius,
            -90f, sweepAngle, true, progressPaint
        )
        // 绘制时间文本
        val minutes = (remainingTime / 1000 / 60).toString().padStart(2, '0')
        val seconds = (remainingTime / 1000 % 60).toString().padStart(2, '0')
        canvas.drawText("$minutes:$seconds", centerX, centerY + textPaint.textSize / 3, textPaint)
    }

    // 设置总时长（分钟）
    fun setTotalTime(minutes: Int) {
        totalTime = minutes * 60 * 1000L
        remainingTime = totalTime
        invalidate()
    }

    // 开始倒计时
    fun startCountDown() {
        if (isRunning) return
        isRunning = true
        countDownJob = CoroutineScope(Dispatchers.Main).launch {
            while (remainingTime > 0 && isRunning) {
                delay(1000)
                remainingTime -= 1000
                invalidate()
            }
            isRunning = remainingTime <= 0
        }
    }

    // 暂停倒计时
    fun pauseCountDown() {
        isRunning = false
        countDownJob?.cancel()
    }

    // 停止倒计时
    fun stopCountDown() {
        isRunning = false
        countDownJob?.cancel()
        remainingTime = totalTime
        invalidate()
    }
}