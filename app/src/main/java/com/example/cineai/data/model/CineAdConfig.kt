package com.example.cineai.data.model

import com.google.firebase.firestore.PropertyName
import kotlinx.serialization.Serializable

@Serializable
data class CineAdConfig(
    @get:PropertyName("isAdsEnabled")
    val isAdsEnabled: Boolean = true,

    // Cinemora Dynamic In-App Video Pre-Roll Pool (100% In-App Full-Screen HD Video with countdown seconds & skip button)
    @get:PropertyName("enableDirectSponsor")
    val enableDirectSponsor: Boolean = true,

    @get:PropertyName("sponsorAds")
    val sponsorAds: List<CineSponsorAd> = emptyList()
)
