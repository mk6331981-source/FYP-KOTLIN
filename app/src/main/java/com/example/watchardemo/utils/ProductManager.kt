package com.example.watchardemo.utils

import android.content.Context
import android.content.SharedPreferences
import com.example.watchardemo.models.Product
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class ProductManager(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(
        Constants.PREF_NAME,
        Context.MODE_PRIVATE
    )

    private val gson = Gson()

    // Save product
    fun saveProduct(product: Product): Boolean {
        val products = getAllProducts().toMutableList()

        // Check limit
        if (products.size >= Constants.MAX_PRODUCTS && !products.any { it.id == product.id }) {
            return false  // Max limit reached
        }

        // Update existing or add new
        val index = products.indexOfFirst { it.id == product.id }
        if (index >= 0) {
            products[index] = product
        } else {
            products.add(product)
        }

        return saveProducts(products)
    }

    // Get all products
    fun getAllProducts(): List<Product> {
        val json = prefs.getString(Constants.KEY_PRODUCTS, null) ?: return emptyList()
        val type = object : TypeToken<List<Product>>() {}.type
        return gson.fromJson(json, type)
    }

    // Get product by ID
    fun getProduct(id: String): Product? {
        return getAllProducts().find { it.id == id }
    }

    // Delete product
    fun deleteProduct(id: String): Boolean {
        val products = getAllProducts().toMutableList()
        val product = products.find { it.id == id } ?: return false

        // Delete model file
        product.modelPath?.let { FileUtils.deleteModel(it) }

        products.removeAll { it.id == id }
        return saveProducts(products)
    }

    // Get ready products (for AR)
    fun getReadyProducts(): List<Product> {
        return getAllProducts().filter { it.status == com.example.watchardemo.models.ProductStatus.READY }
    }

    // Get products count
    fun getProductsCount(): Int {
        return getAllProducts().size
    }

    // Check if can add more products
    fun canAddProduct(): Boolean {
        return getProductsCount() < Constants.MAX_PRODUCTS
    }

    // Private: Save list to SharedPreferences
    private fun saveProducts(products: List<Product>): Boolean {
        return try {
            val json = gson.toJson(products)
            prefs.edit().putString(Constants.KEY_PRODUCTS, json).apply()
            true
        } catch (e: Exception) {
            false
        }
    }

    // Clear all products
    fun clearAll(): Boolean {
        val products = getAllProducts()
        products.forEach { product ->
            product.modelPath?.let { FileUtils.deleteModel(it) }
        }
        return prefs.edit().remove(Constants.KEY_PRODUCTS).commit()
    }
}