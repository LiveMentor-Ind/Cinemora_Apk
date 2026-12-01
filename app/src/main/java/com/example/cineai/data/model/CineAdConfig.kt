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

    // "BOTH" | "DIRECT_ONLY" | "VAST_ONLY"
    @get:PropertyName("adSourceMode")
    val adSourceMode: String = "BOTH",

    // "AUTO_AGE" | "BOTH" | "ALL_AGES_ONLY" | "ADULTS_ONLY"
    @get:PropertyName("adAudienceMode")
    val adAudienceMode: String = "AUTO_AGE",

    @get:PropertyName("vastTagAllAges")
    val vastTagAllAges: String = "",

    @get:PropertyName("vastTag18Plus")
    val vastTag18Plus: String = "",

    @get:PropertyName("enableMidRoll")
    val enableMidRoll: Boolean = false,

    @get:PropertyName("midRollIntervalMinutes")
    val midRollIntervalMinutes: Int = 20,

    @get:PropertyName("sponsorAds")
    val sponsorAds: List<CineSponsorAd> = emptyList()
)
