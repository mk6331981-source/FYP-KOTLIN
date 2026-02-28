package com.example.watchardemo

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.watchardemo.adapters.ProductAdapter
import com.example.watchardemo.databinding.ActivityProductListBinding
import com.example.watchardemo.models.Product
import com.example.watchardemo.models.ProductStatus
import com.example.watchardemo.utils.ProductManager

class ProductListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProductListBinding
    private lateinit var productManager: ProductManager
    private lateinit var productAdapter: ProductAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProductListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        productManager = ProductManager(this)

        setupToolbar()
        setupRecyclerView()
        loadProducts()
    }

    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
    }

    private fun setupRecyclerView() {
        productAdapter = ProductAdapter(
            onTryARClick = { product ->
                tryProductInAR(product)
            },
            onDeleteClick = { product ->
                confirmDelete(product)
            }
        )

        binding.rvProducts.apply {
            layoutManager = LinearLayoutManager(this@ProductListActivity)
            adapter = productAdapter
        }

        binding.btnAddFirst.setOnClickListener {
            finish()
        }
    }

    private fun loadProducts() {
        val products = productManager.getAllProducts()

        if (products.isEmpty()) {
            binding.llEmptyState.visibility = View.VISIBLE
            binding.rvProducts.visibility = View.GONE
        } else {
            binding.llEmptyState.visibility = View.GONE
            binding.rvProducts.visibility = View.VISIBLE
            productAdapter.submitList(products)
        }
    }

    private fun tryProductInAR(product: Product) {
        when (product.status) {
            ProductStatus.READY -> {
                // Show AR options
                val options = arrayOf(
                    "🖐️ Try on Hand",
                    "📱 View on Surface"
                )

                AlertDialog.Builder(this)
                    .setTitle("Choose AR Mode")
                    .setItems(options) { _, which ->
                        when (which) {
                            0 -> openHandTrackingAR(product)
                            1 -> openSurfaceAR(product)
                        }
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
            ProductStatus.PROCESSING -> {
                AlertDialog.Builder(this)
                    .setTitle("Still Processing")
                    .setMessage("This product is still generating. Please wait a moment and refresh.")
                    .setPositiveButton("OK", null)
                    .show()
            }
            ProductStatus.FAILED -> {
                AlertDialog.Builder(this)
                    .setTitle("Generation Failed")
                    .setMessage("This product generation failed. Would you like to delete it and try again?")
                    .setPositiveButton("Delete") { _, _ ->
                        deleteProduct(product)
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
            else -> {
                AlertDialog.Builder(this)
                    .setTitle("Not Ready")
                    .setMessage("This product is not ready yet: ${product.status}")
                    .setPositiveButton("OK", null)
                    .show()
            }
        }
    }

    private fun openHandTrackingAR(product: Product) {
        val intent = Intent(this, HandTrackingARActivity::class.java)
        intent.putExtra("PRODUCT_ID", product.id)
        intent.putExtra("MODEL_PATH", product.modelPath)
        startActivity(intent)
    }

    private fun openSurfaceAR(product: Product) {
        val modelFile = product.modelPath ?: return

        // Convert to content:// URI using FileProvider
        val modelUri = androidx.core.content.FileProvider.getUriForFile(
            this,
            "${packageName}.provider",
            java.io.File(modelFile)
        )

        val sceneViewerUrl = "https://arvr.google.com/scene-viewer/1.0?file=${Uri.encode(modelUri.toString())}&mode=ar_preferred&resizable=true&title=${Uri.encode(product.name)}"

        val intent = Intent(Intent.ACTION_VIEW)
        intent.data = Uri.parse(sceneViewerUrl)
        intent.setPackage("com.google.android.googlequicksearchbox")

        if (intent.resolveActivity(packageManager) != null) {
            startActivity(intent)
        } else {
            AlertDialog.Builder(this)
                .setTitle("Google App Required")
                .setMessage("Surface AR requires Google app. Use Hand Tracking mode instead?")
                .setPositiveButton("Yes") { _, _ ->
                    openHandTrackingAR(product)
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }

    private fun confirmDelete(product: Product) {
        AlertDialog.Builder(this)
            .setTitle("Delete Product?")
            .setMessage("Are you sure you want to delete '${product.name}'? This cannot be undone.")
            .setPositiveButton("Delete") { _, _ ->
                deleteProduct(product)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun deleteProduct(product: Product) {
        if (productManager.deleteProduct(product.id)) {
            loadProducts()
            android.widget.Toast.makeText(this, "Product deleted", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        loadProducts()
    }
}