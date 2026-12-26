/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.privacy

import android.util.Log
import androidx.activity.ComponentActivity
import com.byteflipper.everbook.domain.privacy.PrivacyConsentManager
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

class AdMobPrivacyConsentManager @Inject constructor() : PrivacyConsentManager {
    private val _privacyOptionsRequired = MutableStateFlow(false)

    override val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired

    // All formats share this singleton. Only one UMP form may be active per activity.
    private val pending = mutableMapOf<ComponentActivity, MutableList<() -> Unit>>()

    override fun requestConsentIfNeeded(
        activity: ComponentActivity,
        onConsentUpdated: () -> Unit
    ) {
        if (activity.isFinishing || activity.isDestroyed) return
        pending[activity]?.let {
            it.add(onConsentUpdated)
            return
        }
        pending[activity] = mutableListOf(onConsentUpdated)
        fun finish() {
            val callbacks = pending.remove(activity) ?: return
            if (activity.isFinishing || activity.isDestroyed) return
            updatePrivacyOptionsRequirement(activity)
            callbacks.forEach { it() }
        }

        val consentInformation = UserMessagingPlatform.getConsentInformation(activity)
        consentInformation.requestConsentInfoUpdate(
            activity,
            consentRequestParameters(),
            {
                if (activity.isFinishing || activity.isDestroyed) {
                    finish()
                    return@requestConsentInfoUpdate
                }
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                    formError?.let {
                        Log.w(TAG, "Consent form failed: ${it.errorCode} ${it.message}")
                    }
                    finish()
                }
            },
            { requestError ->
                Log.w(TAG, "Consent info update failed: ${requestError.errorCode} ${requestError.message}")
                finish()
            }
        )
    }

    override fun refreshPrivacyOptionsRequirement(
        activity: ComponentActivity,
        onComplete: () -> Unit
    ) {
        val consentInformation = UserMessagingPlatform.getConsentInformation(activity)

        consentInformation.requestConsentInfoUpdate(
            activity,
            consentRequestParameters(),
            {
                updatePrivacyOptionsRequirement(activity)
                onComplete()
            },
            { requestError ->
                Log.w(TAG, "Consent info update failed: ${requestError.errorCode} ${requestError.message}")
                updatePrivacyOptionsRequirement(activity)
                onComplete()
            }
        )
    }

    override fun showPrivacyOptions(
        activity: ComponentActivity,
        onComplete: (errorMessage: String?) -> Unit
    ) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
            updatePrivacyOptionsRequirement(activity)
            onComplete(formError?.message)
        }
    }

    override fun canRequestAds(activity: ComponentActivity): Boolean {
        return UserMessagingPlatform.getConsentInformation(activity).canRequestAds()
    }

    private fun consentRequestParameters(): ConsentRequestParameters {
        return ConsentRequestParameters.Builder()
            .setTagForUnderAgeOfConsent(false)
            .build()
    }

    private fun updatePrivacyOptionsRequirement(activity: ComponentActivity) {
        _privacyOptionsRequired.value = UserMessagingPlatform
            .getConsentInformation(activity)
            .privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }

    // Unity's AdMob adapter (4.19.0.1+) reads TCF directly. Purpose 1 alone
    // does not represent the user's consent for an individual vendor.
    private companion object {
        const val TAG = "PrivacyConsent"
    }
}
