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

    // 画笔配置
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.TRANSPARENT // 计时器背景完全透明
        style = Paint.Style.FILL
        // 阴影：仅在下方显示（y偏移5f），不影响内部
        setShadowLayer(8f, 0f, 5f, Color.parseColor("#80000000"))
    }
    // 已走过区域的半透灰画笔
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#80333333") // 50%透明度灰黑色
        style = Paint.Style.FILL
    }
    // 文字画笔（白色+描边）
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
        // 开启软件渲染（确保阴影正常显示）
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
        val passedAngle = 360f * (1 - progress) // 已走过的角度
        // 起始角度：顶部（90°），顺时针绘制（负角度）
        canvas.drawArc(
            centerX - radius, centerY - radius,
            centerX + radius, centerY + radius,
            90f,
            -passedAngle,
            true,
            progressPaint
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