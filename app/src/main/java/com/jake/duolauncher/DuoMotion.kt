package com.jake.duolauncher

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import kotlin.math.abs
import kotlin.math.sign

/**
 * 苹果动画逻辑统一预设（2026-12-24 全网学习结论落地）：
 * 大页面克制不过冲、小元素 Q 弹、松手速度投影、边界橡皮筋。
 * 参数为工程反推（非官方数值），真机微调。
 */
object DuoMotion {
    /** 切页/大面板：约 0.42s、几乎不过冲。 */
    fun <T> page() = spring<T>(dampingRatio = 0.92f, stiffness = 190f)
    /** 卡片点按：轻微过冲。 */
    fun <T> card() = spring<T>(dampingRatio = 0.72f, stiffness = 260f)
    /** 按钮/圆点/Dock 图标：Q 弹。 */
    fun <T> jelly() = spring<T>(dampingRatio = 0.58f, stiffness = 320f)
    /** 弹窗/文件夹展开。 */
    fun <T> pop() = spring<T>(dampingRatio = 0.78f, stiffness = 240f)

    /** 橡皮筋：越界阻力递增，display = sign*(1-1/(|dx|*0.55/width+1))*width */
    fun rubberBand(dx: Float, width: Float): Float {
        if (width <= 0f) return dx
        val a = abs(dx)
        return sign(dx) * (1f - 1f / (a * 0.55f / width + 1f)) * width
    }

    /** 松手速度投影判定切页：projected = dx + vx*0.22 */
    fun projected(dx: Float, velocityX: Float): Float = dx + velocityX * 0.22f
}
