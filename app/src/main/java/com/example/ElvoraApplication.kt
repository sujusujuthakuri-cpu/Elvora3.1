package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.google.firebase.FirebaseApp

class ElvoraApplication : Application(), ImageLoaderFactory {
  override fun onCreate() {
    super.onCreate()
    runCatching {
      if (FirebaseApp.getApps(this).isEmpty()) {
        FirebaseApp.initializeApp(this)
      }
    }
  }

  override fun newImageLoader(): ImageLoader {
    return ImageLoader.Builder(this)
      .memoryCache {
        MemoryCache.Builder(this)
          .maxSizePercent(0.22)
          .build()
      }
      .diskCache {
        DiskCache.Builder()
          .directory(cacheDir.resolve("elvora_image_cache"))
          .maxSizeBytes(50L * 1024L * 1024L)
          .build()
      }
      .crossfade(120)
      .respectCacheHeaders(false)
      .build()
  }
}
