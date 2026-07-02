package com.example.bg_offline.engine

/**
 * Snapshot of the player's control inputs, written by the UI layer (touch /
 * on-screen buttons) and read by the simulation. Plain fields keep it cheap.
 */
class InputState {
    // Movement joystick direction, range [-1, 1] each axis (0,0 = idle).
    var moveX = 0f
    var moveY = 0f

    var firing = false
    var sprinting = false
    var aiming = false

    // One-shot edge triggers consumed by the world each frame.
    var reloadRequested = false
    var jumpRequested = false
    var switchWeaponRequested = false

    fun consumeReload(): Boolean { val r = reloadRequested; reloadRequested = false; return r }
    fun consumeJump(): Boolean { val r = jumpRequested; jumpRequested = false; return r }
    fun consumeSwitch(): Boolean { val r = switchWeaponRequested; switchWeaponRequested = false; return r }

    fun reset() {
        moveX = 0f; moveY = 0f
        firing = false; sprinting = false; aiming = false
        reloadRequested = false; jumpRequested = false; switchWeaponRequested = false
    }
}
