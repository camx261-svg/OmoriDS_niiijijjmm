package com.omorids

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import java.util.Locale
import kotlin.math.abs

/**
 * Reads the Thor's controller in the Activity and feeds it to the page as a standard
 * W3C gamepad (window.__dsPad, see nwshim.js). The game then uses its own gamepad
 * mapping and rebinding exactly as on PC. Events are consumed so WebView never turns
 * them into focus moves, clicks or "back".
 */
class Pad(private val push: (String) -> Unit) {

    private var keyMask = 0
    private var hatMask = 0
    private val axes = FloatArray(4)
    private var lt = 0f
    private var rt = 0f
    private var last = ""

    fun onKey(ev: KeyEvent): Boolean {
        val b = buttonFor(if (ev.keyCode == KeyEvent.KEYCODE_BACK) KeyEvent.KEYCODE_BUTTON_B else ev.keyCode)
        if (b < 0) return false
        when (ev.action) {
            KeyEvent.ACTION_DOWN -> keyMask = keyMask or (1 shl b)
            KeyEvent.ACTION_UP -> keyMask = keyMask and (1 shl b).inv()
        }
        flush()
        return true
    }

    fun onMotion(ev: MotionEvent): Boolean {
        val src = ev.source
        if (src and InputDevice.SOURCE_JOYSTICK != InputDevice.SOURCE_JOYSTICK &&
            src and InputDevice.SOURCE_GAMEPAD != InputDevice.SOURCE_GAMEPAD) return false
        if (ev.action != MotionEvent.ACTION_MOVE) return false
        axes[0] = dz(ev.getAxisValue(MotionEvent.AXIS_X))
        axes[1] = dz(ev.getAxisValue(MotionEvent.AXIS_Y))
        axes[2] = dz(ev.getAxisValue(MotionEvent.AXIS_Z))
        axes[3] = dz(ev.getAxisValue(MotionEvent.AXIS_RZ))
        val hx = ev.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hy = ev.getAxisValue(MotionEvent.AXIS_HAT_Y)
        hatMask = 0
        if (hy < -0.5f) hatMask = hatMask or (1 shl 12)
        if (hy > 0.5f) hatMask = hatMask or (1 shl 13)
        if (hx < -0.5f) hatMask = hatMask or (1 shl 14)
        if (hx > 0.5f) hatMask = hatMask or (1 shl 15)
        lt = maxOf(ev.getAxisValue(MotionEvent.AXIS_LTRIGGER), ev.getAxisValue(MotionEvent.AXIS_BRAKE))
        rt = maxOf(ev.getAxisValue(MotionEvent.AXIS_RTRIGGER), ev.getAxisValue(MotionEvent.AXIS_GAS))
        flush()
        return true
    }

    /** Release everything (e.g. when the app loses focus) so no button sticks. */
    fun reset() {
        keyMask = 0; hatMask = 0; axes.fill(0f); lt = 0f; rt = 0f
        flush()
    }

    private fun flush() {
        var mask = keyMask or hatMask
        if (lt > 0.5f) mask = mask or (1 shl 6)
        if (rt > 0.5f) mask = mask or (1 shl 7)
        val js = String.format(Locale.US, "window.__dsPad&&__dsPad.set(%d,[%.2f,%.2f,%.2f,%.2f],%.2f,%.2f)",
            mask, axes[0], axes[1], axes[2], axes[3], lt, rt)
        if (js != last) { last = js; push(js) }
    }

    private fun dz(v: Float) = if (abs(v) < 0.15f) 0f else v

    companion object {
        /** Android keycode -> W3C "standard" gamepad button index. */
        fun buttonFor(code: Int): Int = when (code) {
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER -> 0
            KeyEvent.KEYCODE_BUTTON_B -> 1
            KeyEvent.KEYCODE_BUTTON_X -> 2
            KeyEvent.KEYCODE_BUTTON_Y -> 3
            KeyEvent.KEYCODE_BUTTON_L1 -> 4
            KeyEvent.KEYCODE_BUTTON_R1 -> 5
            KeyEvent.KEYCODE_BUTTON_L2 -> 6
            KeyEvent.KEYCODE_BUTTON_R2 -> 7
            KeyEvent.KEYCODE_BUTTON_SELECT -> 8
            KeyEvent.KEYCODE_BUTTON_START -> 9
            KeyEvent.KEYCODE_BUTTON_THUMBL -> 10
            KeyEvent.KEYCODE_BUTTON_THUMBR -> 11
            KeyEvent.KEYCODE_DPAD_UP -> 12
            KeyEvent.KEYCODE_DPAD_DOWN -> 13
            KeyEvent.KEYCODE_DPAD_LEFT -> 14
            KeyEvent.KEYCODE_DPAD_RIGHT -> 15
            KeyEvent.KEYCODE_BUTTON_MODE -> 16
            else -> -1
        }
    }
}
