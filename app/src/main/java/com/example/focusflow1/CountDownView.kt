package com.example.focusflow1

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import kotlinx.coroutines.*

class CountDownView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var totalTime: Long = 25 * 60 * 1000
    private var remainingTime: Long = totalTime
    private var isRunning = false
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var countDownJob: Job? = null

    // 【核心修改：画笔样式】
    // 1. 背景圆：透明+阴影
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.TRANSPARENT // 完全透明
        style = Paint.Style.FILL
        // 阴影配置（x偏移、y偏移、模糊半径、阴影颜色）
        setShadowLayer(10f, 0f, 0f, Color.parseColor("#80000000"))
    }
    // 2. 进度圆：半透灰（覆盖背景图）
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#80333333") // 50%透明度的灰黑色
        style = Paint.Style.FILL
    }
    // 3. 文字：白色+描边（增强可读性）
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 60f
        textAlign = Paint.Align.CENTER
        strokeWidth = 3f
        style = Paint.Style.FILL_AND_STROKE
    }

    private var centerX = 0f
    private var centerY = 0f
    private var radius = 0f

    init {
        if (isInEditMode) {
            remainingTime = totalTime
            invalidate()
        }
        // 开启硬件加速（确保阴影正常显示）
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        centerX = w / 2f
        centerY = h / 2f
        radius = minOf(w, h) / 2f * 0.8f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (radius <= 0) return

        // 1. 绘制透明背景圆（带阴影）
        canvas.drawCircle(centerX, centerY, radius, bgPaint)

        // 2. 绘制进度扇形（半透灰）
        val progress = remainingTime.toFloat() / totalTime
        val sweepAngle = 360f * progress
        // 进度从-90度开始（顶部），绘制扇形覆盖未流逝的时间
        canvas.drawArc(
            centerX - radius, centerY - radius,
            centerX + radius, centerY + radius,
            -90f, sweepAngle, true, progressPaint
        )

        // 3. 绘制时间文字
        val minutes = (remainingTime / 1000 / 60).toString().padStart(2, '0')
        val seconds = (remainingTime / 1000 % 60).toString().padStart(2, '0')
        canvas.drawText("$minutes:$seconds", centerX, centerY + textPaint.textSize / 3, textPaint)
    }

    fun setTotalTime(minutes: Int) {
        totalTime = minutes * 60 * 1000L
        remainingTime = totalTime
        invalidate()
    }

    fun startCountDown() {
        if (isRunning) return
        isRunning = true
        countDownJob = scope.launch {
            while (remainingTime > 0 && isRunning) {
                delay(1000)
                remainingTime -= 1000
                invalidate()
            }
            isRunning = remainingTime <= 0
        }
    }

    fun pauseCountDown() {
        isRunning = false
        countDownJob?.cancel()
    }

    fun stopCountDown() {
        isRunning = false
        countDownJob?.cancel()
        remainingTime = totalTime
        invalidate()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        scope.cancel()
    }
}