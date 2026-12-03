package com.example.ads

/**
 * Pure, deterministic cooldown tracker enforcing AdMob policy-safe interstitial frequency:
 * - At least [minIntervalMs] (90 seconds) elapsed since last interstitial (or app startup)
 * - At least [minActions] (3) natural completed actions since last interstitial
 */
class InterstitialCooldownTracker(
    private val minIntervalMs: Long = 90_000L,
    private val minActions: Int = 3,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private var lastShownTimestampMs: Long = clock()
    private var completedActionsSinceLastAd: Int = 0

    @Synchronized
    fun recordCompletedAction() {
        completedActionsSinceLastAd += 1
    }

    @Synchronized
    fun isCooldownSatisfied(): Boolean {
        val elapsed = clock() - lastShownTimestampMs
        return completedActionsSinceLastAd >= minActions && elapsed >= minIntervalMs
    }

    @Synchronized
    fun markInterstitialShown() {
        completedActionsSinceLastAd = 0
        lastShownTimestampMs = clock()
    }

    @Synchronized
    fun currentActionCount(): Int = completedActionsSinceLastAd
}
