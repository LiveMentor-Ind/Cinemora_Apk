package com.example.cineai.data

import com.example.cineai.data.repository.AuthRepository
import com.example.cineai.data.repository.FilmRepository
import com.example.cineai.data.repository.InteractionRepository
import com.example.cineai.data.repository.QualifiedViewManager
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings

object CineContainer {

    fun initFirestorePersistence() {
        try {
            val settings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(
                    PersistentCacheSettings.newBuilder()
                        .setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                        .build()
                )
                .build()
            FirebaseFirestore.getInstance().firestoreSettings = settings
        } catch (_: Exception) {
            // Already initialized or running in unit tests
        }
    }

    val filmRepository by lazy {
        initFirestorePersistence()
        FilmRepository()
    }
    val authRepository by lazy {
        initFirestorePersistence()
        AuthRepository()
    }
    val interactionRepository by lazy {
        initFirestorePersistence()
        InteractionRepository(filmRepository = filmRepository)
    }
    val qualifiedViewManager by lazy {
        QualifiedViewManager(
            firestore = try { FirebaseFirestore.getInstance() } catch (_: Exception) { null },
            filmRepository = filmRepository,
            interactionRepository = interactionRepository
        )
    }

    fun getAnonymousDeviceId(): String {
        return try {
            val ctx = com.example.cineai.CineApplication.instance
            val prefs = ctx?.getSharedPreferences("cinemora_device_identity", android.content.Context.MODE_PRIVATE)
            var id = prefs?.getString("device_id", null)
            if (id.isNullOrBlank()) {
                id = "device_" + java.util.UUID.randomUUID().toString().take(12)
                prefs?.edit()?.putString("device_id", id)?.apply()
            }
            id
        } catch (_: Exception) {
            "device_" + java.util.UUID.randomUUID().toString().take(12)
        }
    }
}
