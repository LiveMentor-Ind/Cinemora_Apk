package com.example.cineai.data.model

import com.google.firebase.firestore.PropertyName
import kotlinx.serialization.Serializable

@Serializable
data class AppUpdateAnnouncement(
    @get:PropertyName("isUpdateActive")
    val isUpdateActive: Boolean = false,
    val versionName: String = "v1.1.0",
    val title: String = "New Version Launched!",
    val message: String = "A new version of Cinemora is available. Please download the new version for the best experience.",
    val downloadUrl: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)
