package com.coolioboard.app.audio

/** Why shared playback isn't active right now, shown verbatim to the user. */
enum class LocalOnlyReason {
    USER_SELECTED,
    NO_ROOT,
    NO_REMOTE_SUBMIX_ON_THIS_DEVICE,
    PERMISSION_REFUSED_BY_PLATFORM
}

sealed interface AudioRouteState {

    /** Always available, on every headset and OS version. */
    data class LocalOnly(val reason: LocalOnlyReason) : AudioRouteState

    /**
     * Root Audio Bridge is wired up (permission granted, remote-submix
     * capture path exists) but nobody has confirmed a second player actually
     * hears it yet. Audio still only plays locally in this state — Coolio
     * Board never claims "Shared" before a human confirms it.
     */
    data object AwaitingVerification : AudioRouteState

    /**
     * A person ran the two-player test in Settings and confirmed another
     * player heard a sound for the named game/app. This is a self-report
     * about one specific game and configuration, not a platform guarantee,
     * and is shown to the user as such.
     */
    data class Verified(val gameLabel: String, val verifiedAtMillis: Long) : AudioRouteState
}
