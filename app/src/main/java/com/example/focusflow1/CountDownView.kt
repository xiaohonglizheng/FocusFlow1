package com.example.focusflow1

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import kotlinx.coroutines.*

class CountDownView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var totalTime: Long = 25 * 60 * 1000 // 总时长（毫秒）
    private var remainingTime: Long = totalTime // 剩余时长
    private var isRunning = false
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var countDownJob: Job? = null

    // 画笔配置
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.TRANSPARENT
        style = Paint.Style.FILL
        setShadowLayer(8f, 0f, 5f, Color.parseColor("#80000000"))
    }
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#80333333")
        style = Paint.Style.FILL
    }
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

        // 1. 绘制透明背景圆（带下方阴影）
        canvas.drawCircle(centerX, centerY, radius, bgPaint)

        // 2. 绘制“已走过时间”的扇形（顺时针推进，半透灰覆盖）
        val progress = remainingTime.toFloat() / totalTime
        val passedAngle = 360f * (1 - progress)
        canvas.drawArc(
            centerX - radius, centerY - radius,
            centerX + radius, centerY + radius,
            90f,
            -passedAngle,
            true,
            progressPaint
        )

        // 3. 绘制时间文字（支持小时+分钟）
        val hours = (remainingTime / 1000 / 3600).toString().padStart(2, '0')
        val minutes = ((remainingTime / 1000 % 3600) / 60).toString().padStart(2, '0')
        val seconds = (remainingTime / 1000 % 60).toString().padStart(2, '0')
        val timeText = if (hours == "00") "$minutes:$seconds" else "$hours:$minutes:$seconds"
        canvas.drawText(timeText, centerX, centerY + textPaint.textSize / 3, textPaint)
    }

    // 【支持小时+分钟设置总时长】
    fun setTotalTime(hours: Int, minutes: Int) {
        totalTime = (hours * 3600 + minutes * 60) * 1000L
        remainingTime = totalTime
        invalidate()
    }

    // 外部更新剩余时间
    fun updateRemainingTime(time: Long) {
        remainingTime = time
        invalidate()
    }

    // 停止并重置倒计时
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