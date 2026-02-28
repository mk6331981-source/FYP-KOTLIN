package com.example.watchardemo.models

import java.io.Serializable

data class Product(
    val id: String,
    val name: String,
    val imageUri: String,
    val modelPath: String?,  // Local GLB file path
    val modelUrl: String?,   // Meshy download URL
    val status: ProductStatus,
    val createdAt: Long,
    val category: ProductCategory = ProductCategory.WATCH
) : Serializable

enum class ProductStatus {
    UPLOADING,      // Image uploading to Meshy
    PROCESSING,     // 3D model generating
    DOWNLOADING,    // GLB file downloading
    READY,          // Ready to use in AR
    FAILED          // Generation failed
}

enum class ProductCategory {
    WATCH,
    NECKLACE,
    RING,
    BRACELET,
    SHOES,
    GLASSES,
    OTHER
}