package com.example.data.notifications

/**
 * Tracks the currently open in-app ride chat modal so foreground push notifications
 * are suppressed while the user is actively reading that conversation.
 */
object ActiveChatTracker {
    @Volatile
    private var openRideId: String? = null

    fun setOpenChat(rideId: String?) {
        openRideId = rideId?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun isViewingChat(rideId: String?): Boolean {
        val target = rideId?.trim().orEmpty()
        return target.isNotEmpty() && openRideId == target
    }
}
