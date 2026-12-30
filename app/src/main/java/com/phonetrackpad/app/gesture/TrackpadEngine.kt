package com.phonetrackpad.app.gesture

import android.view.MotionEvent
import com.phonetrackpad.app.bluetooth.HidKeyCodes
import com.phonetrackpad.app.bluetooth.KeyboardReportBuilder
import com.phonetrackpad.app.bluetooth.MouseReportBuilder
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

data class TrackpadSettings(
    val sensitivity: Float = 1.15f,
    val acceleration: Float = 0.55f,
    val naturalScrolling: Boolean = true,
    val scrollSensitivity: Float = 0.08f,
    val tapToClick: Boolean = true,
    val tapMaxDurationMs: Long = 180,
    val tapMaxDistancePx: Float = 24f,
    val longPressRightClickMs: Long = 520L,
    val rightClickMode: RightClickMode = RightClickMode.TWO_FINGER_TAP,
    val doubleTapMaxDelayMs: Long = 280,
    val doubleTapMaxDistancePx: Float = 42f,
    val dragStartDelayMs: Long = 120,
    val clickIntentWindowMs: Long = 70,
    val postClickSuppressMs: Long = 45,
    val clickShelfHeightRatio: Float = 0.2f,
    val multiFingerTapMaxDurationMs: Long = 220,
    val multiFingerTapMaxDistancePx: Float = 32f,
    val swipeMinDistancePx: Float = 78f,
    val twoFingerPageSwipeMinDistancePx: Float = 128f,
    val pinchStepPx: Float = 46f,
    val swipeMaxDurationMs: Long = 750,
    val precisionFactor: Float = 0.35f
)

enum class RightClickMode {
    TWO_FINGER_TAP,
    LONG_PRESS,
    SHELF
}

sealed class TrackpadEvent {
    data class MouseReport(val report: ByteArray) : TrackpadEvent()
    data object LeftClick : TrackpadEvent()
    data object RightClick : TrackpadEvent()
    data object MiddleClick : TrackpadEvent()
    data class KeyboardShortcut(val modifiers: Int, val keys: IntArray) : TrackpadEvent()
}

/**
 * Converts multi-touch MotionEvents into HID mouse reports.
 * 1 finger: move / tap / long-press→right-click
 * 2 fingers: scroll (vertical + horizontal)
 */
class TrackpadEngine(
    var settings: TrackpadSettings = TrackpadSettings()
) {
    private enum class ClickMode {
        Idle,
        PrimedTap,
        ShelfLeftHeld,
        ShelfRightHeld,
        Dragging
    }

    private var activePointers = 0
    private var surfaceWidth = 0
    private var surfaceHeight = 0
    private var lastX = 0f
    private var lastY = 0f
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var lastGestureTime = 0L
    private var moved = false
    private var buttons = 0
    private var clickMode = ClickMode.Idle
    private var suppressMotionUntil = 0L
    private var precision = false
    private var maxPointersInGesture = 0
    private var suppressNextUp = false
    private var longPressRightClickFired = false
    private var lastTapTime = 0L
    private var lastTapX = 0f
    private var lastTapY = 0f
    private var dragCandidate = false
    private var dragging = false
    private var multiDownX = 0f
    private var multiDownY = 0f
    private var pinchReferenceSpan = 0f
    private var multiLastX = 0f
    private var multiLastY = 0f
    private var multiMoved = false
    private var swipeFired = false
    private var twoFingerPageSwipeFired = false
    private var pinchActive = false
    private var residualX = 0f
    private var residualY = 0f
    private var residualWheel = 0f
    private var residualPan = 0f
    private var smoothedVelocityX = 0f
    private var smoothedVelocityY = 0f

    var onEvent: ((TrackpadEvent) -> Unit)? = null

    fun setPrecision(enabled: Boolean) {
        precision = enabled
    }

    fun setSurfaceSize(width: Int, height: Int) {
        surfaceWidth = width
        surfaceHeight = height
    }

    fun onTouch(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                activePointers = 1
                downX = event.x
                downY = event.y
                lastX = event.x
                lastY = event.y
                downTime = event.eventTime
                lastGestureTime = event.eventTime
                moved = false
                buttons = 0
                clickMode = ClickMode.PrimedTap
                maxPointersInGesture = 1
                suppressNextUp = false
                longPressRightClickFired = false
                dragCandidate = isNearPreviousTap(event.x, event.y, event.eventTime)
                dragging = false
                multiMoved = false
                resetResiduals()
                maybeStartShelfClick(event.x, event.y)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                releaseButtons()
                activePointers = event.pointerCount
                maxPointersInGesture = maxOf(maxPointersInGesture, event.pointerCount)
                if (event.pointerCount >= 2) {
                    lastX = (event.getX(0) + event.getX(1)) / 2f
                    lastY = (event.getY(0) + event.getY(1)) / 2f
                    multiDownX = centroidX(event)
                    multiDownY = centroidY(event)
                    pinchReferenceSpan = pointerSpan(event)
                    multiLastX = multiDownX
                    multiLastY = multiDownY
                    multiMoved = false
                    swipeFired = false
                    twoFingerPageSwipeFired = false
                    pinchActive = false
                } else {
                    lastX = event.x
                    lastY = event.y
                }
                moved = true // cancel tap
                dragCandidate = false
                clickMode = ClickMode.Idle
                resetResiduals()
            }
            MotionEvent.ACTION_MOVE -> {
                if (swipeFired) {
                    // A recognized macOS shortcut owns the rest of this touch sequence.
                } else if (event.pointerCount >= 3) {
                    handleMultiFingerMove(event)
                } else if (event.pointerCount == 2) {
                    handleScroll(event)
                } else if (event.pointerCount == 1) {
                    handleSingleFingerMove(event)
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                maybeHandleMultiFingerTap(event)
                activePointers = event.pointerCount - 1
                if (activePointers == 1) {
                    // reset reference after second finger lifts
                    val idx = if (event.actionIndex == 0) 1 else 0
                    lastX = event.getX(idx)
                    lastY = event.getY(idx)
                    resetResiduals()
                }
            }
            MotionEvent.ACTION_UP -> {
                if (!suppressNextUp) {
                    handleUp(event)
                }
                activePointers = 0
            }
            MotionEvent.ACTION_CANCEL -> {
                releaseButtons()
                activePointers = 0
                clickMode = ClickMode.Idle
            }
        }
        return true
    }

    fun cancel() {
        releaseButtons()
        activePointers = 0
        suppressNextUp = false
        resetResiduals()
    }

    private fun handleSingleFingerMove(event: MotionEvent) {
        for (i in 0 until event.historySize) {
            handleMoveSample(
                x = event.getHistoricalX(0, i),
                y = event.getHistoricalY(0, i),
                eventTime = event.getHistoricalEventTime(i)
            )
        }
        handleMoveSample(event.x, event.y, event.eventTime)
    }

    private fun handleMoveSample(x: Float, y: Float, eventTime: Long) {
        if (eventTime < suppressMotionUntil && clickMode == ClickMode.PrimedTap) return

        val dx = x - lastX
        val dy = y - lastY
        lastX = x
        lastY = y
        smoothedVelocityX = smoothedVelocityX * VELOCITY_SMOOTHING + dx * (1f - VELOCITY_SMOOTHING)
        smoothedVelocityY = smoothedVelocityY * VELOCITY_SMOOTHING + dy * (1f - VELOCITY_SMOOTHING)

        val distanceFromDown = hypot(x - downX, y - downY)
        if (distanceFromDown > tapSlopPx(eventTime)) {
            moved = true
            if (clickMode == ClickMode.PrimedTap) {
                clickMode = ClickMode.Idle
            }
        }

        if (dragCandidate && !dragging &&
            (eventTime - downTime >= settings.dragStartDelayMs ||
                distanceFromDown > settings.tapMaxDistancePx)
        ) {
            dragging = true
            clickMode = ClickMode.Dragging
            buttons = MouseReportBuilder.BTN_LEFT
            emitMouse(buttons, 0, 0, 0, 0)
            onEvent?.invoke(TrackpadEvent.LeftClick)
        }

        if (dragCandidate && !dragging) return

        if (maybeFireLongPressRightClick(x, y, eventTime)) return

        val (rx, ry) = applyCurve(dx, dy)
        if (rx == 0 && ry == 0) return

        emitMouse(buttons, rx, ry, 0, 0)
    }

    private fun handleScroll(event: MotionEvent) {
        for (i in 0 until event.historySize) {
            handleScrollSample(
                x = (event.getHistoricalX(0, i) + event.getHistoricalX(1, i)) / 2f,
                y = (event.getHistoricalY(0, i) + event.getHistoricalY(1, i)) / 2f,
                span = historicalPointerSpan(event, i),
                eventTime = event.getHistoricalEventTime(i)
            )
        }
        handleScrollSample(
            x = (event.getX(0) + event.getX(1)) / 2f,
            y = (event.getY(0) + event.getY(1)) / 2f,
            span = pointerSpan(event),
            eventTime = event.eventTime
        )
    }

    private fun handleMultiFingerMove(event: MotionEvent) {
        for (i in 0 until event.historySize) {
            handleMultiFingerSample(
                x = historicalCentroidX(event, i),
                y = historicalCentroidY(event, i),
                eventTime = event.getHistoricalEventTime(i)
            )
        }
        handleMultiFingerSample(centroidX(event), centroidY(event), event.eventTime)
    }

    private fun handleMultiFingerSample(x: Float, y: Float, eventTime: Long) {
        multiLastX = x
        multiLastY = y
        lastGestureTime = eventTime
        moved = true
        if (hypot(x - multiDownX, y - multiDownY) > settings.multiFingerTapMaxDistancePx) {
            multiMoved = true
        }
        maybeHandleMacSwipe()
    }

    private fun handleScrollSample(x: Float, y: Float, span: Float, eventTime: Long) {
        val dx = x - lastX
        val dy = y - lastY
        lastX = x
        lastY = y
        multiLastX = x
        multiLastY = y
        lastGestureTime = eventTime
        moved = true
        if (hypot(x - multiDownX, y - multiDownY) > settings.multiFingerTapMaxDistancePx) {
            multiMoved = true
        }
        maybeHandlePinch(span)
        if (pinchActive) return
        maybeHandleTwoFingerPageSwipe()
        if (twoFingerPageSwipeFired) return

        val scrollSign = if (settings.naturalScrolling) 1 else -1
        val wheelFloat = residualWheel + (-dy * settings.scrollSensitivity * scrollSign)
        val panFloat = residualPan + (-dx * settings.scrollSensitivity * scrollSign)
        val wheel = wheelFloat.roundToInt()
        val pan = panFloat.roundToInt()
        residualWheel = wheelFloat - wheel
        residualPan = panFloat - pan
        if (wheel == 0 && pan == 0) return
        emitMouse(0, 0, 0, wheel, pan)
    }

    private fun maybeHandleMultiFingerTap(event: MotionEvent) {
        if (suppressNextUp) return
        if (maxPointersInGesture < 2 || event.pointerCount < 2 || multiMoved) return
        val duration = event.eventTime - downTime
        if (duration > settings.multiFingerTapMaxDurationMs) return

        when (maxPointersInGesture) {
            2 -> if (settings.rightClickMode == RightClickMode.TWO_FINGER_TAP) {
                click(MouseReportBuilder.BTN_RIGHT)
                onEvent?.invoke(TrackpadEvent.RightClick)
                suppressNextUp = true
            }
            3 -> {
                click(MouseReportBuilder.BTN_MIDDLE)
                onEvent?.invoke(TrackpadEvent.MiddleClick)
                suppressNextUp = true
            }
        }
    }

    private fun maybeHandleTwoFingerPageSwipe() {
        if (twoFingerPageSwipeFired || pinchActive || maxPointersInGesture != 2) return
        val dx = multiLastX - multiDownX
        val dy = multiLastY - multiDownY
        if (abs(dx) < settings.twoFingerPageSwipeMinDistancePx || abs(dx) < abs(dy) * 1.8f) return

        onEvent?.invoke(
            TrackpadEvent.KeyboardShortcut(
                modifiers = KeyboardReportBuilder.MOD_LGUI,
                keys = intArrayOf(
                    if (dx > 0f) HidKeyCodes.LEFT_BRACKET else HidKeyCodes.RIGHT_BRACKET
                )
            )
        )
        twoFingerPageSwipeFired = true
        suppressNextUp = true
    }

    private fun maybeHandlePinch(span: Float) {
        if (maxPointersInGesture != 2 || span <= 0f) return
        val delta = span - pinchReferenceSpan
        if (abs(delta) < settings.pinchStepPx) return

        val zoomIn = delta > 0f
        onEvent?.invoke(
            TrackpadEvent.KeyboardShortcut(
                modifiers = if (zoomIn) KeyboardReportBuilder.MOD_LGUI or KeyboardReportBuilder.MOD_LSHIFT
                else KeyboardReportBuilder.MOD_LGUI,
                keys = intArrayOf(if (zoomIn) HidKeyCodes.EQUAL else HidKeyCodes.MINUS)
            )
        )
        pinchReferenceSpan = span
        pinchActive = true
        suppressNextUp = true
    }

    private fun maybeHandleMacSwipe() {
        if (swipeFired || maxPointersInGesture < 3) return
        val duration = lastGestureTime - downTime
        if (duration > settings.swipeMaxDurationMs) return

        val dx = multiLastX - multiDownX
        val dy = multiLastY - multiDownY
        val absX = abs(dx)
        val absY = abs(dy)
        if (maxOf(absX, absY) < settings.swipeMinDistancePx) return

        val shortcut = if (maxPointersInGesture >= 4 && absX > absY) {
            TrackpadEvent.KeyboardShortcut(
                modifiers = if (dx > 0f) KeyboardReportBuilder.MOD_LGUI
                else KeyboardReportBuilder.MOD_LGUI or KeyboardReportBuilder.MOD_LSHIFT,
                keys = intArrayOf(if (dx > 0f) HidKeyCodes.TAB else HidKeyCodes.TAB)
            )
        } else if (absX > absY) {
            TrackpadEvent.KeyboardShortcut(
                modifiers = KeyboardReportBuilder.MOD_LCTRL,
                keys = intArrayOf(if (dx > 0f) HidKeyCodes.RIGHT else HidKeyCodes.LEFT)
            )
        } else {
            TrackpadEvent.KeyboardShortcut(
                modifiers = KeyboardReportBuilder.MOD_LCTRL,
                keys = intArrayOf(if (dy > 0f) HidKeyCodes.DOWN else HidKeyCodes.UP)
            )
        }
        onEvent?.invoke(shortcut)
        swipeFired = true
        suppressNextUp = true
    }

    private fun centroidX(event: MotionEvent): Float {
        var total = 0f
        for (i in 0 until event.pointerCount) total += event.getX(i)
        return total / event.pointerCount
    }

    private fun centroidY(event: MotionEvent): Float {
        var total = 0f
        for (i in 0 until event.pointerCount) total += event.getY(i)
        return total / event.pointerCount
    }

    private fun historicalCentroidX(event: MotionEvent, pos: Int): Float {
        var total = 0f
        for (i in 0 until event.pointerCount) total += event.getHistoricalX(i, pos)
        return total / event.pointerCount
    }

    private fun historicalCentroidY(event: MotionEvent, pos: Int): Float {
        var total = 0f
        for (i in 0 until event.pointerCount) total += event.getHistoricalY(i, pos)
        return total / event.pointerCount
    }

    private fun pointerSpan(event: MotionEvent): Float =
        if (event.pointerCount < 2) 0f
        else hypot(event.getX(1) - event.getX(0), event.getY(1) - event.getY(0))

    private fun historicalPointerSpan(event: MotionEvent, pos: Int): Float =
        if (event.pointerCount < 2) 0f
        else hypot(
            event.getHistoricalX(1, pos) - event.getHistoricalX(0, pos),
            event.getHistoricalY(1, pos) - event.getHistoricalY(0, pos)
        )

    private fun handleUp(event: MotionEvent) {
        val duration = event.eventTime - downTime
        val dist = hypot(event.x - downX, event.y - downY)

        if (buttons != 0) {
            buttons = 0
            emitMouse(0, 0, 0, 0, 0)
            clickMode = ClickMode.Idle
            suppressMotionUntil = event.eventTime + settings.postClickSuppressMs
            return
        }

        if (maybeFireLongPressRightClick(event.x, event.y, event.eventTime)) {
            clickMode = ClickMode.Idle
            return
        }

        if (settings.tapToClick && !moved && duration <= settings.tapMaxDurationMs &&
            dist <= tapSlopPx(event.eventTime) && event.pointerCount <= 1 &&
            clickMode == ClickMode.PrimedTap
        ) {
            click(MouseReportBuilder.BTN_LEFT)
            onEvent?.invoke(TrackpadEvent.LeftClick)
            lastTapTime = event.eventTime
            lastTapX = event.x
            lastTapY = event.y
            suppressMotionUntil = event.eventTime + settings.postClickSuppressMs
        } else if (buttons != 0) {
            buttons = 0
            emitMouse(0, 0, 0, 0, 0)
        }
        clickMode = ClickMode.Idle
    }

    private fun maybeFireLongPressRightClick(x: Float, y: Float, eventTime: Long): Boolean {
        if (longPressRightClickFired ||
            maxPointersInGesture != 1 ||
            dragCandidate ||
            buttons != 0 ||
            clickMode != ClickMode.PrimedTap ||
            settings.rightClickMode != RightClickMode.LONG_PRESS ||
            eventTime - downTime < settings.longPressRightClickMs ||
            hypot(x - downX, y - downY) > tapSlopPx(eventTime)
        ) {
            return false
        }

        longPressRightClickFired = true
        moved = true
        suppressMotionUntil = eventTime + settings.postClickSuppressMs
        click(MouseReportBuilder.BTN_RIGHT)
        onEvent?.invoke(TrackpadEvent.RightClick)
        return true
    }

    private fun releaseButtons() {
        if (buttons != 0) {
            buttons = 0
            emitMouse(0, 0, 0, 0, 0)
        }
        dragging = false
        dragCandidate = false
        clickMode = ClickMode.Idle
    }

    private fun click(button: Int) {
        emitMouse(button, 0, 0, 0, 0)
        emitMouse(0, 0, 0, 0, 0)
    }

    private fun maybeStartShelfClick(x: Float, y: Float) {
        if (settings.rightClickMode != RightClickMode.SHELF || !isInClickShelf(y)) return
        val button = if (x < surfaceWidth / 2f) MouseReportBuilder.BTN_LEFT else MouseReportBuilder.BTN_RIGHT
        buttons = button
        clickMode = if (button == MouseReportBuilder.BTN_LEFT) {
            ClickMode.ShelfLeftHeld
        } else {
            ClickMode.ShelfRightHeld
        }
        moved = true
        dragCandidate = false
        emitMouse(buttons, 0, 0, 0, 0)
        onEvent?.invoke(if (button == MouseReportBuilder.BTN_LEFT) TrackpadEvent.LeftClick else TrackpadEvent.RightClick)
    }

    private fun isInClickShelf(y: Float): Boolean =
        surfaceHeight > 0 && y >= surfaceHeight * (1f - settings.clickShelfHeightRatio)

    private fun tapSlopPx(eventTime: Long): Float {
        val duration = eventTime - downTime
        return if (duration <= settings.clickIntentWindowMs) {
            settings.tapMaxDistancePx * 1.45f
        } else {
            settings.tapMaxDistancePx
        }
    }

    private fun isNearPreviousTap(x: Float, y: Float, eventTime: Long): Boolean =
        lastTapTime != 0L &&
            eventTime - lastTapTime <= settings.doubleTapMaxDelayMs &&
            hypot(x - lastTapX, y - lastTapY) <= settings.doubleTapMaxDistancePx

    private fun applyCurve(dx: Float, dy: Float): Pair<Int, Int> {
        // Filter acceleration input, but keep raw deltas for movement so this
        // reduces jitter without adding pointer lag.
        val speed = hypot(smoothedVelocityX, smoothedVelocityY)
        val accel = 1f + settings.acceleration * (speed / 40f).coerceIn(0f, 3f)
        var factor = settings.sensitivity * accel
        if (precision) factor *= settings.precisionFactor

        val scaledX = residualX + dx * factor
        val scaledY = residualY + dy * factor
        val rx = scaledX.roundToInt()
        val ry = scaledY.roundToInt()
        residualX = scaledX - rx
        residualY = scaledY - ry

        return rx to ry
    }

    private fun resetResiduals() {
        residualX = 0f
        residualY = 0f
        residualWheel = 0f
        residualPan = 0f
        smoothedVelocityX = 0f
        smoothedVelocityY = 0f
    }

    private fun emitMouse(buttons: Int, dx: Int, dy: Int, wheel: Int, pan: Int) {
        // split large deltas into multiple reports if needed
        var remX = dx
        var remY = dy
        var remW = wheel
        var remP = pan
        do {
            val sx = remX.coerceIn(-127, 127)
            val sy = remY.coerceIn(-127, 127)
            val sw = remW.coerceIn(-127, 127)
            val sp = remP.coerceIn(-127, 127)
            val report = MouseReportBuilder.build(buttons, sx, sy, sw, sp)
            onEvent?.invoke(TrackpadEvent.MouseReport(report))
            remX -= sx
            remY -= sy
            remW -= sw
            remP -= sp
        } while (remX != 0 || remY != 0 || remW != 0 || remP != 0)
    }

    private companion object {
        const val VELOCITY_SMOOTHING = 0.7f
    }
}
