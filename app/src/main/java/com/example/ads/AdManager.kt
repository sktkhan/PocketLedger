package com.example.ads

import android.app.Activity
import android.content.Context
import com.example.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

class AdManager(private val appContext: Context) {

    private val isMobileAdsInitialized = AtomicBoolean(false)
    private val isLoadingInterstitial = AtomicBoolean(false)
    private var interstitialAd: InterstitialAd? = null

    val cooldownTracker = InterstitialCooldownTracker()

    private val _canRequestAds = MutableStateFlow(false)
    val canRequestAds: StateFlow<Boolean> = _canRequestAds.asStateFlow()

    private val _isPrivacyOptionsRequired = MutableStateFlow(false)
    val isPrivacyOptionsRequired: StateFlow<Boolean> = _isPrivacyOptionsRequired.asStateFlow()

    fun gatherConsentAndInitialize(activity: Activity) {
        val params = ConsentRequestParameters.Builder()
            .setTagForUnderAgeOfConsent(false)
            .build()

        val consentInformation = UserMessagingPlatform.getConsentInformation(activity)
        _canRequestAds.value = consentInformation.canRequestAds()
        _isPrivacyOptionsRequired.value =
            consentInformation.privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

        if (consentInformation.canRequestAds()) {
            initializeMobileAdsOnce(activity)
        }

        consentInformation.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                    val canRequest = consentInformation.canRequestAds()
                    _canRequestAds.value = canRequest
                    _isPrivacyOptionsRequired.value =
                        consentInformation.privacyOptionsRequirementStatus ==
                            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
                    if (canRequest) {
                        initializeMobileAdsOnce(activity)
                    }
                }
            },
            {
                // Offline or transient UMP update failure: never block offline app usage
                val canRequest = consentInformation.canRequestAds()
                _canRequestAds.value = canRequest
                if (canRequest) {
                    initializeMobileAdsOnce(activity)
                }
            }
        )
    }

    fun showPrivacyOptionsForm(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) {
            val consentInformation = UserMessagingPlatform.getConsentInformation(activity)
            _canRequestAds.value = consentInformation.canRequestAds()
            _isPrivacyOptionsRequired.value =
                consentInformation.privacyOptionsRequirementStatus ==
                    ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        }
    }

    private fun initializeMobileAdsOnce(context: Context) {
        if (isMobileAdsInitialized.compareAndSet(false, true)) {
            MobileAds.initialize(context.applicationContext) {
                preloadInterstitial()
            }
        } else if (interstitialAd == null) {
            preloadInterstitial()
        }
    }

    fun preloadInterstitial() {
        if (!_canRequestAds.value) return
        if (interstitialAd != null || !isLoadingInterstitial.compareAndSet(false, true)) return

        val adRequest = AdRequest.Builder().build()
        InterstitialAd.load(
            appContext,
            BuildConfig.INTERSTITIAL_AD_UNIT_ID,
            adRequest,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    isLoadingInterstitial.set(false)
                    interstitialAd = ad
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    isLoadingInterstitial.set(false)
                    interstitialAd = null
                }
            }
        )
    }

    /**
     * Records a natural completed user action (saving transaction, saving ledger entry, or
     * completing a PDF/CSV export) and displays a preloaded interstitial ONLY if both cooldown
     * conditions pass (>= 90 seconds elapsed AND >= 3 completed actions since last interstitial).
     */
    fun onCompletedNaturalAction(activity: Activity?) {
        cooldownTracker.recordCompletedAction()
        if (!_canRequestAds.value || activity == null || activity.isFinishing || activity.isDestroyed) {
            return
        }
        if (!cooldownTracker.isCooldownSatisfied()) {
            return
        }
        val ad = interstitialAd
        if (ad == null) {
            preloadInterstitial()
            return
        }

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitialAd = null
                preloadInterstitial()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                interstitialAd = null
                preloadInterstitial()
            }

            override fun onAdShowedFullScreenContent() {
                cooldownTracker.markInterstitialShown()
            }
        }
        cooldownTracker.markInterstitialShown()
        interstitialAd = null
        ad.show(activity)
    }
}
