/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.ads

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.ads.AdFormat
import com.byteflipper.everbook.domain.ads.AdSessionController
import com.byteflipper.everbook.domain.config.RemoteFeatureConfig
import com.byteflipper.everbook.domain.distribution.ReaderEntryActionController
import com.byteflipper.everbook.domain.privacy.PrivacyConsentManager
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

class AdMobInterstitialAdManager @Inject constructor(
    private val adSessionController: AdSessionController,
    private val remoteFeatureConfig: RemoteFeatureConfig,
    private val privacyConsentManager: PrivacyConsentManager
) : ReaderEntryActionController {
    private var adsEnabled = false
    private var showInterval = 4
    private var readerEntriesSinceLastShown = 0
    private var generation = 0L
    private var isLoading = false
    private var interstitialAd: InterstitialAd? = null

    override fun configure(activity: ComponentActivity) {
        activity.lifecycleScope.launch {
            combine(
                remoteFeatureConfig.adsEnabled,
                remoteFeatureConfig.readerEntryInterstitialAdsEnabled,
                remoteFeatureConfig.readerEntryInterstitialShowInterval,
                remoteFeatureConfig.adSessionConfig
            ) { adsEnabled, readerEntryInterstitialAdsEnabled, showInterval, adSessionConfig ->
                adSessionController.configure(adSessionConfig)
                Triple(
                    adsEnabled && readerEntryInterstitialAdsEnabled,
                    showInterval,
                    adSessionConfig
                )
            }
                .collectLatest { (enabled, showInterval, _) ->
                    configureAds(
                        activity = activity,
                        enabled = enabled,
                        showInterval = showInterval
                    )
                }
        }
    }

    private fun configureAds(
        activity: ComponentActivity,
        enabled: Boolean,
        showInterval: Int
    ) {
        adsEnabled = enabled
        this.showInterval = showInterval.coerceAtLeast(1)
        readerEntriesSinceLastShown = readerEntriesSinceLastShown.coerceAtMost(
            this.showInterval
        )

        if (!enabled) {
            generation++
            AdMobInitializer.cancel(this)
            isLoading = false
            interstitialAd = null
            readerEntriesSinceLastShown = 0
            return
        }

        privacyConsentManager.requestConsentIfNeeded(activity) {
            if (privacyConsentManager.canRequestAds(activity)) {
                load(activity)
            } else {
                interstitialAd = null
            }
        }
    }

    override fun onReaderEntered(activity: ComponentActivity) {
        if (!adsEnabled || !privacyConsentManager.canRequestAds(activity)) return

        readerEntriesSinceLastShown += 1
        if (readerEntriesSinceLastShown < showInterval) {
            load(activity)
            return
        }

        val ad = interstitialAd
        if (ad == null) {
            load(activity)
            return
        }

        if (!adSessionController.canShow(AdFormat.INTERSTITIAL)) {
            load(activity)
            return
        }

        interstitialAd = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                readerEntriesSinceLastShown = 0
                adSessionController.recordShown(AdFormat.INTERSTITIAL)
            }

            override fun onAdDismissedFullScreenContent() {
                load(activity)
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                Log.w(TAG, "Interstitial failed to show: ${adError.code} ${adError.message}")
                load(activity)
            }
        }
        ad.show(activity)
    }

    private fun load(activity: ComponentActivity) {
        if (!adsEnabled || isLoading || interstitialAd != null) return

        if (activity.isDestroyed || activity.isFinishing || !privacyConsentManager.canRequestAds(activity)) return
        if (!AdMobInitializer.ready) {
            AdMobInitializer.whenReady(activity, this) { load(activity) }
            return
        }
        val request = generation
        isLoading = true
        InterstitialAd.load(
            activity,
            activity.getString(R.string.admob_interstitial_unit_id),
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    if (request != generation) return
                    isLoading = false
                    if (!adsEnabled || activity.isDestroyed || !privacyConsentManager.canRequestAds(activity)) return
                    interstitialAd = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    if (request != generation) return
                    isLoading = false
                    interstitialAd = null
                    Log.w(TAG, "Interstitial failed to load: ${error.code} ${error.message}")
                }
            }
        )
    }

    companion object {
        private const val TAG = "InterstitialAds"
    }
}
