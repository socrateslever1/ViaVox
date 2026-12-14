package com.example.viavox.car

/**
 * Pins the CICOM the driver was in when Android Auto opened and watches
 * for leaving it. Exit needs consecutive fixes outside the pinned area so
 * GPS jitter on the border does not trigger a false warning; re-entering
 * re-arms the warning. The pin only moves when the driver asks for it.
 */
internal class CarCicomAreaWatch(
    private val outsideFixesToWarn: Int = 3
) {
    sealed interface Event {
        data class Pinned(val number: Int) : Event
        data class Exited(val pinned: Int, val current: Int?) : Event
        data class Reentered(val pinned: Int) : Event
    }

    var pinned: Int? = null
        private set
    var current: Int? = null
        private set
    var outside: Boolean = false
        private set

    private var outsideStreak = 0
    private var warned = false

    /** Feed the CICOM containing the latest fix (null = outside all sectors). */
    fun onFix(currentNumber: Int?): Event? {
        current = currentNumber
        val pin = pinned
        if (pin == null) {
            if (currentNumber == null) return null
            pinned = currentNumber
            outside = false
            return Event.Pinned(currentNumber)
        }
        if (currentNumber == pin) {
            outsideStreak = 0
            outside = false
            if (warned) {
                warned = false
                return Event.Reentered(pin)
            }
            return null
        }
        outsideStreak++
        if (outsideStreak >= outsideFixesToWarn && !warned) {
            warned = true
            outside = true
            return Event.Exited(pin, currentNumber)
        }
        return null
    }

    /** Move the pin to where the driver is now (explicit action in the car). */
    fun repin(): Event? {
        val now = current ?: return null
        pinned = now
        outsideStreak = 0
        warned = false
        outside = false
        return Event.Pinned(now)
    }
}
