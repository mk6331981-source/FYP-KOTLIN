package com.example.watchardemo.utils

import com.example.watchardemo.BuildConfig

object Constants {

    // Meshy API
    const val MESHY_API_KEY = "Bearer msy_8lbhje4ieLzhNTWF90xsQETpFNr1VRyORgwP"

    // API Settings
    const val ENABLE_PBR = "true"  // Physically Based Rendering
    const val AI_MODEL = "meshy-4"  // Latest model version

    // Polling Settings
    const val POLLING_INTERVAL = 5000L  // 5 seconds
    const val MAX_POLLING_ATTEMPTS = 120  // 10 minutes max (120 * 5 sec)

    // File Settings
    const val MODELS_FOLDER = "ar_models"
    const val MAX_IMAGE_SIZE = 10 * 1024 * 1024  // 10 MB

    // SharedPreferences
    const val PREF_NAME = "WatchARPrefs"
    const val KEY_PRODUCTS = "saved_products"
    const val MAX_PRODUCTS = 9
}