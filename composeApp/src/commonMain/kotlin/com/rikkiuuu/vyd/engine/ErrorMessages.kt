package com.rikkiuuu.vyd.engine

import com.rikkiuuu.vyd.model.FriendlyError

enum class FailureKind {
    OutdatedEngine,
    NoInternet,
    Unsupported,
    LoginRequired,
    BlockedBySite,
    Unavailable,
    NoSpace,
    SaveFailed,
    Unknown,
}

/** Marker the platform engine puts at the start of its message when saving the file failed. */
const val SAVE_FAILED_MARKER = "vyd_save_failed"

object ErrorMessages {
    fun classify(raw: String): FailureKind {
        val m = raw.lowercase()
        return when {
            "no space left" in m -> FailureKind.NoSpace
            SAVE_FAILED_MARKER in m -> FailureKind.SaveFailed
            has(m, "unable to resolve host", "network is unreachable", "temporary failure in name resolution",
                "no address associated", "failed to connect", "timed out", "connection reset",
                "unable to connect") -> FailureKind.NoInternet
            "unsupported url" in m -> FailureKind.Unsupported
            has(m, "private video", "login required", "members-only", "members only",
                "confirm your age", "age-restricted", "this video is private") -> FailureKind.LoginRequired
            has(m, "http error 429", "too many requests", "sign in to confirm") -> FailureKind.BlockedBySite
            has(m, "video unavailable", "has been removed", "not available in your country",
                "this video is not available", "no longer available") -> FailureKind.Unavailable
            has(m, "unable to extract", "nsig extraction failed", "http error 403", "http error 410",
                "unable to download webpage", "requested format is not available",
                "unable to download video data") -> FailureKind.OutdatedEngine
            else -> FailureKind.Unknown
        }
    }

    fun friendly(kind: FailureKind, afterUpdate: Boolean = false): FriendlyError = when (kind) {
        FailureKind.OutdatedEngine -> FriendlyError(
            "Couldn't download this link",
            if (afterUpdate) {
                "The website changed how it works. Vyd updated the downloader but it still didn't work. A fix may need a little more time. Try again later."
            } else {
                "The website changed how it works and the downloader needs an update. Check for updates in Settings, then try again."
            },
        )
        FailureKind.NoInternet -> FriendlyError("No connection", "Check your internet connection and try again.")
        FailureKind.Unsupported -> FriendlyError("Link not supported", "Vyd can't download from this link. Make sure it is the address of a single video.")
        FailureKind.LoginRequired -> FriendlyError("This video needs a sign-in", "It is private, members-only or age-restricted, so Vyd can't download it.")
        FailureKind.BlockedBySite -> FriendlyError("The website said no", "It is blocking downloads right now. Wait a few minutes and try again.")
        FailureKind.Unavailable -> FriendlyError("Video not available", "It may have been removed, or it isn't available in your country.")
        FailureKind.NoSpace -> FriendlyError("Not enough space", "Free up some storage on your phone and try again.")
        FailureKind.SaveFailed -> FriendlyError("Couldn't save the file", "Vyd downloaded it but couldn't save it to your phone. Check that there is free storage and try again.")
        FailureKind.Unknown -> FriendlyError("Couldn't download this link", "Something went wrong. Try again, or check for updates in Settings.")
    }

    private fun has(text: String, vararg needles: String) = needles.any { it in text }
}
