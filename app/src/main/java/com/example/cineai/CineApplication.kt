package com.example.cineai

import android.app.Application
import android.util.Log
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.cineai.data.CineContainer

/**
 * Base Application class for Cinemora.
 * Provides global unhandled exception trapping to eliminate system force-close popups,
 * initializes offline-first persistence cache, and provides an optimized Coil ImageLoader
 * with bounded memory/disk caching and hardware acceleration.
 */
class CineApplication : Application(), ImageLoaderFactory {
    companion object {
        var instance: CineApplication? = null
            private set
    }

    override fun onCreate() {
        super.onCreate()
        instance = this

        // Set global uncaught exception handler to prevent OS force-close popups
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Log.e("CineApplication", "Uncaught exception on thread ${thread.name}: ${throwable.message}", throwable)
            if (throwable is OutOfMemoryError) {
                defaultHandler?.uncaughtException(thread, throwable)
            } else {
                // Non-fatal exception shielding to avoid OS force-close crashes
                Log.w("CineApplication", "Shielded non-fatal exception: ${throwable.localizedMessage}")
            }
        }

        // Initialize Firestore offline-first cache
        try {
            CineContainer.initFirestorePersistence()
        } catch (e: Exception) {
            Log.w("CineApplication", "Firestore cache initialization note: ${e.message}")
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .strongReferencesEnabled(true)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("cine_image_cache"))
                    .maxSizeBytes(250L * 1024 * 1024)
                    .build()
            }
            .crossfade(true)
            .respectCacheHeaders(false)
            .allowHardware(true)
            .build()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        try {
            coil.Coil.imageLoader(this).memoryCache?.clear()
        } catch (_: Exception) {}
    }
}
