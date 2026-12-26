/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.ads

import android.graphics.Color
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RatingBar
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.ads.AdFormat
import com.byteflipper.everbook.domain.ads.AdSessionController
import com.byteflipper.everbook.domain.config.RemoteFeatureConfig
import com.byteflipper.everbook.domain.config.ReaderNativeAdConfig
import com.byteflipper.everbook.domain.distribution.ReaderInlineContentController
import com.byteflipper.everbook.domain.distribution.ReaderInlineContentMode
import com.byteflipper.everbook.domain.distribution.ReaderInlineContentPlacement
import com.byteflipper.everbook.domain.distribution.ReaderInlineContentState
import com.byteflipper.everbook.domain.distribution.ReaderInlineSession
import com.byteflipper.everbook.domain.distribution.ReaderInlineStyle
import com.byteflipper.everbook.domain.distribution.nextInlinePosition
import com.byteflipper.everbook.domain.privacy.PrivacyConsentManager
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.VideoOptions
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.gms.ads.nativead.NativeAdView
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

class AdMobNativeReaderAdManager @Inject constructor(
    private val adSessionController: AdSessionController,
    private val remoteFeatureConfig: RemoteFeatureConfig,
    private val privacyConsentManager: PrivacyConsentManager
) : ReaderInlineContentController {
    private val _state = MutableStateFlow(ReaderInlineContentState())

    private var adsEnabled = false
    private var config = ReaderNativeAdConfig()
    private var textSessionStartUnit: Int? = null
    private var textLastBreakUnit: Int? = null
    private val session = ReaderInlineSession()
    private var pdfSessionStartPage: Int? = null
    private var pdfLastBreakPage: Int? = null
    private var generation = 0L
    private var loading = false
    private var nextLoadAttemptAtElapsed = 0L
    private var nextBreakId = 0L
    private var pendingAdId = 0L
    private var pendingNativeAdMode: ReaderInlineContentMode? = null
    private var pendingNativeAd: NativeAd? = null
    private var configurationJob: Job? = null
    private val inlineAds = linkedMapOf<Long, NativeAd>()
    private val inlineAdModes = linkedMapOf<Long, ReaderInlineContentMode>()

    override val state: StateFlow<ReaderInlineContentState> = _state

    override fun configure(activity: ComponentActivity) {
        configurationJob?.cancel()
        configurationJob = activity.lifecycleScope.launch {
            combine(
                remoteFeatureConfig.adsEnabled,
                remoteFeatureConfig.readerNativeAdConfig,
                remoteFeatureConfig.adSessionConfig
            ) { adsEnabled, nativeAdConfig, adSessionConfig ->
                adSessionController.configure(adSessionConfig)
                adsEnabled to nativeAdConfig
            }.collectLatest { (adsEnabled, nativeAdConfig) ->
                this@AdMobNativeReaderAdManager.adsEnabled =
                    adsEnabled && nativeAdConfig.enabled
                this@AdMobNativeReaderAdManager.config = nativeAdConfig

                if (!this@AdMobNativeReaderAdManager.adsEnabled) {
                    clearAd()
                    _state.value = ReaderInlineContentState()
                    return@collectLatest
                }

                privacyConsentManager.requestConsentIfNeeded(activity) {}
            }
        }
    }

    override fun onReaderProgress(
        activity: ComponentActivity,
        mode: ReaderInlineContentMode,
        progressUnit: Int,
        visibleEndProgressUnit: Int,
        lastProgressUnit: Int,
        readerAvailableForInlineContent: Boolean
    ) {
        if (!adsEnabled || maxPerSession(mode) <= session.count(mode)) return
        if (!privacyConsentManager.canRequestAds(activity)) return
        if (!readerAvailableForInlineContent) return

        session.pending(mode)?.let { pending ->
            // A jump can skip the placement entirely. Retire it only after scrolling past it.
            if (progressUnit <= pending.progressUnit) return
            session.discard(mode)
            inlineAds.remove(pending.id)?.destroy()
            inlineAdModes.remove(pending.id)
            _state.value = _state.value.copy(
                placements = _state.value.placements.filterNot { it.id == pending.id }
            )
        }
        ensureSessionStart(mode, progressUnit)

        val eligibilityProgressUnit = eligibilityProgressUnit(
            mode = mode,
            progressUnit = progressUnit,
            visibleEndProgressUnit = visibleEndProgressUnit
        )
        val baseUnit = lastBreakUnit(mode) ?: sessionStartUnit(mode) ?: eligibilityProgressUnit
        val minProgressUnits = minProgressUnits(mode)
        val progressDelta = (eligibilityProgressUnit - baseUnit).coerceAtLeast(0)

        if (progressDelta >= preloadProgressUnits(minProgressUnits)) {
            initializeAndLoad(activity, mode)
        }

        if (
            progressDelta >= minProgressUnits &&
            pendingNativeAd != null &&
            pendingNativeAdMode == mode &&
            adSessionController.canShow(AdFormat.READER_NATIVE)
        ) {
            val breakProgressUnit = futureBreakProgressUnit(
                mode = mode,
                progressUnit = progressUnit,
                visibleEndProgressUnit = visibleEndProgressUnit,
                lastProgressUnit = lastProgressUnit
            ) ?: return
            val breakId = pendingAdId
            val ad = pendingNativeAd ?: return

            pendingNativeAd = null
            pendingNativeAdMode = null
            inlineAds[breakId] = ad
            inlineAdModes[breakId] = mode
            val placement = ReaderInlineContentPlacement(breakId, mode, breakProgressUnit)
            session.reserve(placement)
            _state.value = _state.value.copy(placements = _state.value.placements + placement)
            setLastBreakUnit(mode, breakProgressUnit)
        }
    }

    override fun createView(activity: ComponentActivity, placementId: Long, style: ReaderInlineStyle): View? {
        if (!adsEnabled || !privacyConsentManager.canRequestAds(activity)) return null
        val ad = inlineAds[placementId] ?: return null
        val mode = inlineAdModes[placementId] ?: return null

        return when (mode) {
            ReaderInlineContentMode.TEXT -> createTextNativeAdView(activity, ad, style)
            ReaderInlineContentMode.PDF -> createPdfNativeAdView(activity, ad, style)
        }
    }

    private fun createTextNativeAdView(
        activity: ComponentActivity,
        ad: NativeAd,
        style: ReaderInlineStyle
    ): View {
        val context = activity
        val density = context.resources.displayMetrics.density
        val colors = NativeAdColors(style.foreground, style.secondary, style.secondary)
        val adView = NativeAdView(context).apply {
            setBackgroundColor(Color.TRANSPARENT)
        }
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                (16 * density).toInt(),
                (14 * density).toInt(),
                (16 * density).toInt(),
                (14 * density).toInt()
            )
        }
        val label = TextView(context).apply {
            text = context.getString(R.string.native_ad_label)
            textSize = 12f
            setTextColor(colors.muted)
        }
        val mediaView = MediaView(context).apply {
            visibility = if (ad.mediaContent != null) View.VISIBLE else View.GONE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (style.mediaHeightDp(ReaderInlineContentMode.TEXT) * density).toInt()
            ).apply {
                topMargin = (8 * density).toInt()
                bottomMargin = (10 * density).toInt()
            }
        }
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val icon = ImageView(context).apply {
            val iconDrawable = ad.icon?.drawable
            visibility = if (iconDrawable == null) View.GONE else View.VISIBLE
            setImageDrawable(iconDrawable)
            layoutParams = LinearLayout.LayoutParams(
                (40 * density).toInt(),
                (40 * density).toInt()
            ).apply {
                rightMargin = (10 * density).toInt()
            }
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        val headline = TextView(context).apply {
            text = ad.headline.orEmpty()
            textSize = 16f
            setTextColor(colors.primary)
            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
        }
        val advertiser = TextView(context).apply {
            text = ad.advertiser.orEmpty()
            textSize = 12f
            setTextColor(colors.muted)
            visibility = if (ad.advertiser.isNullOrBlank()) View.GONE else View.VISIBLE
        }
        val body = TextView(context).apply {
            text = ad.body.orEmpty()
            textSize = 14f
            setTextColor(colors.secondary)
            visibility = if (ad.body.isNullOrBlank()) View.GONE else View.VISIBLE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (8 * density).toInt()
            }
        }
        val callToAction = Button(context).apply {
            text = ad.callToAction.orEmpty()
            visibility = if (ad.callToAction.isNullOrBlank()) View.GONE else View.VISIBLE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (12 * density).toInt()
            }
        }
        val assetRow = createNativeAdAssetRow(
            activity = activity,
            ad = ad,
            colors = colors
        )

        container.addView(label)
        container.addView(mediaView)
        header.addView(icon)
        header.addView(headline)
        container.addView(header)
        container.addView(advertiser)
        assetRow?.let { container.addView(it) }
        container.addView(body)
        container.addView(callToAction)

        adView.addView(container)
        adView.mediaView = mediaView
        adView.iconView = icon
        adView.headlineView = headline
        adView.advertiserView = advertiser
        adView.bodyView = body
        adView.callToActionView = callToAction
        assetRow?.let { row ->
            adView.starRatingView = row.findViewWithTag(STAR_RATING_TAG)
            adView.storeView = row.findViewWithTag(STORE_TAG)
            adView.priceView = row.findViewWithTag(PRICE_TAG)
        }
        adView.setNativeAd(ad)

        return adView
    }

    private fun createPdfNativeAdView(
        activity: ComponentActivity,
        ad: NativeAd,
        style: ReaderInlineStyle
    ): View {
        val context = activity
        val density = context.resources.displayMetrics.density
        val colors = NativeAdColors(style.foreground, style.secondary, style.secondary)
        val adView = NativeAdView(context).apply {
            setBackgroundColor(Color.TRANSPARENT)
        }
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                (20 * density).toInt(),
                (20 * density).toInt(),
                (20 * density).toInt(),
                (20 * density).toInt()
            )
        }
        val label = TextView(context).apply {
            text = context.getString(R.string.native_ad_label)
            textSize = 12f
            setTextColor(colors.muted)
        }
        val mediaView = MediaView(context).apply {
            visibility = if (ad.mediaContent != null) View.VISIBLE else View.GONE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (style.mediaHeightDp(ReaderInlineContentMode.PDF) * density).toInt()
            ).apply {
                topMargin = (12 * density).toInt()
                bottomMargin = (14 * density).toInt()
            }
        }
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val icon = ImageView(context).apply {
            val iconDrawable = ad.icon?.drawable
            visibility = if (iconDrawable == null) View.GONE else View.VISIBLE
            setImageDrawable(iconDrawable)
            layoutParams = LinearLayout.LayoutParams(
                (48 * density).toInt(),
                (48 * density).toInt()
            ).apply {
                rightMargin = (12 * density).toInt()
            }
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        val titleColumn = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
        }
        val headline = TextView(context).apply {
            text = ad.headline.orEmpty()
            textSize = 18f
            setTextColor(colors.primary)
        }
        val advertiser = TextView(context).apply {
            text = ad.advertiser.orEmpty()
            textSize = 12f
            setTextColor(colors.muted)
            visibility = if (ad.advertiser.isNullOrBlank()) View.GONE else View.VISIBLE
        }
        val assetRow = createNativeAdAssetRow(
            activity = activity,
            ad = ad,
            colors = colors
        )
        val body = TextView(context).apply {
            text = ad.body.orEmpty()
            textSize = 14f
            setTextColor(colors.secondary)
            visibility = if (ad.body.isNullOrBlank()) View.GONE else View.VISIBLE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (12 * density).toInt()
            }
        }
        val callToAction = Button(context).apply {
            text = ad.callToAction.orEmpty()
            visibility = if (ad.callToAction.isNullOrBlank()) View.GONE else View.VISIBLE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (16 * density).toInt()
            }
        }

        titleColumn.addView(headline)
        titleColumn.addView(advertiser)
        header.addView(icon)
        header.addView(titleColumn)
        container.addView(label)
        container.addView(mediaView)
        container.addView(header)
        assetRow?.let { container.addView(it) }
        container.addView(body)
        container.addView(callToAction)

        adView.addView(container)
        adView.mediaView = mediaView
        adView.iconView = icon
        adView.headlineView = headline
        adView.advertiserView = advertiser
        adView.bodyView = body
        adView.callToActionView = callToAction
        assetRow?.let { row ->
            adView.starRatingView = row.findViewWithTag(STAR_RATING_TAG)
            adView.storeView = row.findViewWithTag(STORE_TAG)
            adView.priceView = row.findViewWithTag(PRICE_TAG)
        }
        adView.setNativeAd(ad)

        return adView
    }

    private fun createNativeAdAssetRow(
        activity: ComponentActivity,
        ad: NativeAd,
        colors: NativeAdColors
    ): LinearLayout? {
        val context = activity
        val density = context.resources.displayMetrics.density
        val hasStarRating = ad.starRating != null
        val hasStore = !ad.store.isNullOrBlank()
        val hasPrice = !ad.price.isNullOrBlank()
        if (!hasStarRating && !hasStore && !hasPrice) return null

        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (8 * density).toInt()
            }

            if (hasStarRating) {
                addView(
                    RatingBar(
                        context,
                        null,
                        android.R.attr.ratingBarStyleSmall
                    ).apply {
                        tag = STAR_RATING_TAG
                        rating = ad.starRating?.toFloat() ?: 0f
                        setIsIndicator(true)
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply {
                            rightMargin = (10 * density).toInt()
                        }
                    }
                )
            }
            if (hasStore) {
                addView(
                    TextView(context).apply {
                        tag = STORE_TAG
                        text = ad.store.orEmpty()
                        textSize = 12f
                        setTextColor(colors.muted)
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply {
                            rightMargin = (10 * density).toInt()
                        }
                    }
                )
            }
            if (hasPrice) {
                addView(
                    TextView(context).apply {
                        tag = PRICE_TAG
                        text = ad.price.orEmpty()
                        textSize = 12f
                        setTextColor(colors.muted)
                    }
                )
            }
        }
    }

    override fun resetSession() {
        textSessionStartUnit = null
        textLastBreakUnit = null
        session.reset()
        pdfSessionStartPage = null
        pdfLastBreakPage = null
        _state.value = ReaderInlineContentState()
        clearAd()
    }

    private fun load(activity: ComponentActivity, mode: ReaderInlineContentMode) {
        if (!adsEnabled || loading || activity.isDestroyed || activity.isFinishing ||
            !privacyConsentManager.canRequestAds(activity)
        ) return
        if (SystemClock.elapsedRealtime() < nextLoadAttemptAtElapsed) return
        if (pendingNativeAd != null) {
            if (pendingNativeAdMode == mode) return

            pendingNativeAd?.destroy()
            pendingNativeAd = null
            pendingNativeAdMode = null
        }

        val adUnitId = activity.getString(
            when (mode) {
                ReaderInlineContentMode.TEXT -> R.string.admob_native_reader_text_unit_id
                ReaderInlineContentMode.PDF -> R.string.admob_native_reader_pdf_unit_id
            }
        )
        if (adUnitId.isBlank()) return

        val request = generation
        val adId = nextBreakId++
        loading = true
        AdLoader.Builder(activity, adUnitId)
            .forNativeAd { ad ->
                if (request != generation) {
                    ad.destroy()
                    return@forNativeAd
                }
                loading = false
                if (!adsEnabled || activity.isDestroyed || activity.isFinishing ||
                    !privacyConsentManager.canRequestAds(activity)
                ) {
                    ad.destroy()
                    return@forNativeAd
                }
                pendingNativeAd?.destroy()
                pendingAdId = adId
                pendingNativeAdMode = mode
                pendingNativeAd = ad
                nextLoadAttemptAtElapsed = 0L
            }
            .withNativeAdOptions(
                NativeAdOptions.Builder()
                    .setMediaAspectRatio(NativeAdOptions.NATIVE_MEDIA_ASPECT_RATIO_LANDSCAPE)
                    .setVideoOptions(
                        VideoOptions.Builder()
                            .setStartMuted(true)
                            .build()
                    )
                    .build()
            )
            .withAdListener(
                object : AdListener() {
                    override fun onAdImpression() {
                        if (request != generation || !session.confirm(mode, adId)) return
                        adSessionController.recordShown(AdFormat.READER_NATIVE)
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        if (request != generation) return
                        loading = false
                        nextLoadAttemptAtElapsed = SystemClock.elapsedRealtime() + LOAD_RETRY_DELAY_MS
                        Log.w(TAG, "Native reader ad failed: ${error.code} ${error.message}")
                    }
                }
            )
            .build()
            .loadAd(AdRequest.Builder().build())
    }

    private fun initializeAndLoad(activity: ComponentActivity, mode: ReaderInlineContentMode) {
        if (loading) return
        AdMobInitializer.whenReady(activity, this) { load(activity, mode) }
    }

    private fun eligibilityProgressUnit(
        mode: ReaderInlineContentMode,
        progressUnit: Int,
        visibleEndProgressUnit: Int
    ): Int {
        return when (mode) {
            ReaderInlineContentMode.TEXT -> visibleEndProgressUnit.coerceAtLeast(progressUnit)
            ReaderInlineContentMode.PDF -> progressUnit
        }
    }

    private fun futureBreakProgressUnit(
        mode: ReaderInlineContentMode,
        progressUnit: Int,
        visibleEndProgressUnit: Int,
        lastProgressUnit: Int
    ): Int? {
        val endGuardUnits = when (mode) {
            ReaderInlineContentMode.TEXT -> config.textEndGuardUnits
            ReaderInlineContentMode.PDF -> config.pdfEndGuardPages
        }
        val lookaheadUnits = when (mode) {
            ReaderInlineContentMode.TEXT -> config.textLookaheadUnits
            ReaderInlineContentMode.PDF -> config.pdfLookaheadPages
        }
        val visibleEndUnit = visibleEndProgressUnit.coerceAtLeast(progressUnit)
        return nextInlinePosition(visibleEndUnit, lastProgressUnit, lookaheadUnits, endGuardUnits)
    }

    private fun clearAd() {
        generation++
        session.clearPending()
        AdMobInitializer.cancel(this)
        loading = false
        nextLoadAttemptAtElapsed = 0L
        pendingNativeAd?.destroy()
        pendingNativeAdMode = null
        pendingNativeAd = null
        inlineAds.values.forEach { it.destroy() }
        inlineAds.clear()
        inlineAdModes.clear()
    }

    private fun ensureSessionStart(mode: ReaderInlineContentMode, progressUnit: Int) {
        when (mode) {
            ReaderInlineContentMode.TEXT -> {
                if (textSessionStartUnit == null) textSessionStartUnit = progressUnit
            }

            ReaderInlineContentMode.PDF -> {
                if (pdfSessionStartPage == null) pdfSessionStartPage = progressUnit
            }
        }
    }

    private fun sessionStartUnit(mode: ReaderInlineContentMode): Int? {
        return when (mode) {
            ReaderInlineContentMode.TEXT -> textSessionStartUnit
            ReaderInlineContentMode.PDF -> pdfSessionStartPage
        }
    }

    private fun lastBreakUnit(mode: ReaderInlineContentMode): Int? {
        return when (mode) {
            ReaderInlineContentMode.TEXT -> textLastBreakUnit
            ReaderInlineContentMode.PDF -> pdfLastBreakPage
        }
    }

    private fun setLastBreakUnit(mode: ReaderInlineContentMode, progressUnit: Int) {
        when (mode) {
            ReaderInlineContentMode.TEXT -> textLastBreakUnit = progressUnit
            ReaderInlineContentMode.PDF -> pdfLastBreakPage = progressUnit
        }
    }

    private fun minProgressUnits(mode: ReaderInlineContentMode): Int {
        return when (mode) {
            ReaderInlineContentMode.TEXT -> if (session.count(mode) == 0) {
                config.textFirstMinUnits
            } else {
                config.textNextMinUnits
            }

            ReaderInlineContentMode.PDF -> if (session.count(mode) == 0) {
                config.pdfFirstMinPages
            } else {
                config.pdfNextMinPages
            }
        }
    }

    private fun preloadProgressUnits(minProgressUnits: Int): Int {
        return (minProgressUnits * PRELOAD_PROGRESS_FRACTION)
            .toInt()
            .coerceAtLeast(1)
    }

    private fun maxPerSession(mode: ReaderInlineContentMode): Int {
        return when (mode) {
            ReaderInlineContentMode.TEXT -> config.textMaxPerSession
            ReaderInlineContentMode.PDF -> config.pdfMaxPerSession
        }
    }

    companion object {
        private const val TAG = "NativeReaderAds"
        private const val STAR_RATING_TAG = "native_ad_star_rating"
        private const val STORE_TAG = "native_ad_store"
        private const val PRICE_TAG = "native_ad_price"
        private const val PRELOAD_PROGRESS_FRACTION = 0.75f
        private const val LOAD_RETRY_DELAY_MS = 60_000L
    }
}

private data class NativeAdColors(
    val primary: Int,
    val secondary: Int,
    val muted: Int
)
