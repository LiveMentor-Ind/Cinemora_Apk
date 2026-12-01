package com.example.cineai.data.model

import com.google.firebase.firestore.PropertyName
import kotlinx.serialization.Serializable

@Serializable
data class CineSponsorAd(
    @get:PropertyName("id")
    val id: String = "",
    @get:PropertyName("title")
    val title: String = "",
    @get:PropertyName("videoUrl")
    val videoUrl: String = "",
    @get:PropertyName("targetUrl")
    val targetUrl: String = "",
    @get:PropertyName("skipSeconds")
    val skipSeconds: Int = 5,
    @get:PropertyName("enabled")
    val enabled: Boolean = true,
    // "ALL_AGES" | "ADULTS_ONLY" | "BOTH"
    @get:PropertyName("ageGroup")
    val ageGroup: String = "ALL_AGES"
)
