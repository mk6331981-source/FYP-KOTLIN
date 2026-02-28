package com.example.watchardemo

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.example.watchardemo.databinding.ActivityImageTo3dBinding
import com.example.watchardemo.models.Product
import com.example.watchardemo.models.ProductCategory
import com.example.watchardemo.models.ProductStatus
import com.example.watchardemo.network.RetrofitClient
import com.example.watchardemo.utils.Constants
import com.example.watchardemo.utils.FileUtils
import com.example.watchardemo.utils.ProductManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.UUID

class ImageTo3DActivity : AppCompatActivity() {

    private lateinit var binding: ActivityImageTo3dBinding
    private lateinit var productManager: ProductManager

    private var selectedImageUri: Uri? = null
    private var selectedImageFile: File? = null
    private var currentTaskId: String? = null
    private var isProcessing = false

    private lateinit var photoUri: Uri

    // Camera launcher
    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            selectedImageUri = photoUri
            displayImage(photoUri)
        }
    }

    // Gallery launcher
    private val galleryLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            selectedImageUri = it
            displayImage(it)
        }
    }

    // Camera permission launcher
    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            openCamera()
        } else {
            Toast.makeText(this, "Camera permission required", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityImageTo3dBinding.inflate(layoutInflater)
        setContentView(binding.root)

        productManager = ProductManager(this)

        setupUI()
        setupListeners()
        updateProductCount()
    }

    private fun setupUI() {
        // Setup category spinner
        val categories = ProductCategory.values().map { it.name.lowercase().capitalize() }
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, categories)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.spinnerCategory.adapter = adapter

        // Check if can add more products
        if (!productManager.canAddProduct()) {
            binding.btnGenerate3D.isEnabled = false
            binding.btnGenerate3D.text = "⚠️ Maximum 9 Products Reached"
            Toast.makeText(this, "Delete some products to add new ones", Toast.LENGTH_LONG).show()
        }
    }

    private fun setupListeners() {
        binding.btnCamera.setOnClickListener {
            checkCameraPermissionAndOpen()
        }

        binding.btnGallery.setOnClickListener {
            openGallery()
        }

        binding.btnGenerate3D.setOnClickListener {
            if (validateInput()) {
                generateModel()
            }
        }

        binding.btnViewProducts.setOnClickListener {
            startActivity(Intent(this, ProductListActivity::class.java))
        }
    }

    private fun checkCameraPermissionAndOpen() {
        when {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED -> {
                openCamera()
            }
            else -> {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }

    private fun openCamera() {
        val photoFile = File(cacheDir, "photo_${System.currentTimeMillis()}.jpg")
        photoUri = FileProvider.getUriForFile(
            this,
            "${packageName}.provider",
            photoFile
        )
        cameraLauncher.launch(photoUri)
    }

    private fun openGallery() {
        galleryLauncher.launch("image/*")
    }

    private fun displayImage(uri: Uri) {
        binding.ivImagePreview.setImageURI(uri)
        binding.ivImagePreview.visibility = View.VISIBLE
        binding.llPlaceholder.visibility = View.GONE

        // Convert URI to File
        selectedImageFile = FileUtils.getFileFromUri(this, uri)
        selectedImageFile?.let {
            // Compress if needed
            selectedImageFile = FileUtils.compressImage(it)
        }

        // Enable generate button
        binding.btnGenerate3D.isEnabled = !isProcessing && productManager.canAddProduct()
    }

    private fun validateInput(): Boolean {
        val name = binding.etProductName.text.toString().trim()

        if (selectedImageFile == null) {
            Toast.makeText(this, "Please select an image first", Toast.LENGTH_SHORT).show()
            return false
        }

        if (name.isEmpty()) {
            binding.etProductName.error = "Product name required"
            return false
        }

        if (!productManager.canAddProduct()) {
            Toast.makeText(this, "Maximum 9 products limit reached", Toast.LENGTH_SHORT).show()
            return false
        }

        return true
    }

    private fun generateModel() {
        if (isProcessing) return

        isProcessing = true
        val imageFile = selectedImageFile ?: return

        // Get product details
        val productName = binding.etProductName.text.toString().trim()
        val categoryPosition = binding.spinnerCategory.selectedItemPosition
        val category = ProductCategory.values()[categoryPosition]

        // Create product
        val productId = UUID.randomUUID().toString()
        val product = Product(
            id = productId,
            name = productName,
            imageUri = selectedImageUri.toString(),
            modelPath = null,
            modelUrl = null,
            status = ProductStatus.UPLOADING,
            createdAt = System.currentTimeMillis(),
            category = category
        )

        // Save initial product
        productManager.saveProduct(product)

        // Show progress
        showProgress("📤 Uploading image...", 10)

        // Start API call
        lifecycleScope.launch {
            try {
                uploadAndGenerate(imageFile, product)
            } catch (e: Exception) {
                handleError(product, e.message ?: "Unknown error")
            }
        }
    }

    private suspend fun uploadAndGenerate(imageFile: File, product: Product) {
        try {

            // ✅ ADD THIS - Debug logging
            android.util.Log.d("API_DEBUG", "=== Starting API Call ===")
            android.util.Log.d("API_DEBUG", "API Key: ${Constants.MESHY_API_KEY.take(20)}...")
            android.util.Log.d("API_DEBUG", "Image file: ${imageFile.name}, Size: ${imageFile.length()}")


            // Step 1: Upload image and create task
            showProgress("⏫ Creating 3D task...", 20)

            val imagePart = FileUtils.createImageMultipart(imageFile)
            val enablePbr = "true".toRequestBody()
            val aiModel = Constants.AI_MODEL.toRequestBody()

            android.util.Log.d("API_DEBUG", "Calling Meshy API...")

            val response = RetrofitClient.meshyApi.createImageTo3DTask(
                apiKey = Constants.MESHY_API_KEY,
                image = imagePart,
                enablePbr = enablePbr,
                aiModel = aiModel
            )

            // ✅ ADD THIS - Log response
            android.util.Log.d("API_DEBUG", "Response Code: ${response.code()}")
            android.util.Log.d("API_DEBUG", "Response: ${response.errorBody()?.string()}")


            if (response.isSuccessful) {
                val taskResponse = response.body()
                if (taskResponse != null) {
                    currentTaskId = taskResponse.id

                    // Update product status
                    val updatedProduct = product.copy(status = ProductStatus.PROCESSING)
                    productManager.saveProduct(updatedProduct)

                    // Start polling
                    showProgress("🔄 Generating 3D model...", 30)
                    pollTaskStatus(taskResponse.id, product)

                } else {
                    handleError(product, "Empty response from server")
                }
            } else {
                handleError(product, "Upload failed: ${response.code()}")
            }

        } catch (e: Exception) {
            handleError(product, e.message ?: "Network error")
        }
    }

    private suspend fun pollTaskStatus(taskId: String, product: Product) {
        var attempts = 0
        var lastProgress = 30

        while (attempts < Constants.MAX_POLLING_ATTEMPTS) {
            delay(Constants.POLLING_INTERVAL)
            attempts++

            try {
                val response = RetrofitClient.meshyApi.getTaskStatus(
                    apiKey = Constants.MESHY_API_KEY,
                    taskId = taskId
                )

                if (response.isSuccessful) {
                    val taskStatus = response.body()

                    if (taskStatus != null) {
                        // Update progress
                        val progress = 30 + (taskStatus.progress * 0.6).toInt()
                        lastProgress = progress
                        showProgress("⚙️ Processing: ${taskStatus.progress}%", progress)

                        when (taskStatus.status) {
                            "SUCCEEDED" -> {
                                val glbUrl = taskStatus.model_urls?.glb
                                if (glbUrl != null) {
                                    downloadModel(glbUrl, product)
                                } else {
                                    handleError(product, "No model URL received")
                                }
                                return
                            }
                            "FAILED" -> {
                                val errorMsg = taskStatus.task_error?.message ?: "Generation failed"
                                handleError(product, errorMsg)
                                return
                            }
                            "PENDING", "PROCESSING" -> {
                                // Continue polling
                            }
                        }
                    }
                } else {
                    // Continue polling even on error
                }

            } catch (e: Exception) {
                // Continue polling
            }
        }

        // Timeout
        handleError(product, "Generation timeout. Please try again.")
    }

    private suspend fun downloadModel(glbUrl: String, product: Product) {
        try {
            showProgress("📥 Downloading 3D model...", 90)

            // Update status
            val updatedProduct = product.copy(
                status = ProductStatus.DOWNLOADING,
                modelUrl = glbUrl
            )
            productManager.saveProduct(updatedProduct)

            // Download file
            val response = RetrofitClient.meshyApi.downloadModel(glbUrl)

            if (response.isSuccessful) {
                val body = response.body()
                if (body != null) {
                    val fileName = "${product.id}.glb"
                    val modelPath = FileUtils.saveModelFile(
                        this,
                        body.byteStream(),
                        fileName
                    )

                    // Update product as ready
                    val finalProduct = product.copy(
                        status = ProductStatus.READY,
                        modelPath = modelPath,
                        modelUrl = glbUrl
                    )
                    productManager.saveProduct(finalProduct)

                    showSuccess()

                } else {
                    handleError(product, "Empty download response")
                }
            } else {
                handleError(product, "Download failed: ${response.code()}")
            }

        } catch (e: Exception) {
            handleError(product, "Download error: ${e.message}")
        }
    }

    private fun showProgress(message: String, progress: Int) {
        runOnUiThread {
            binding.cvProgress.visibility = View.VISIBLE
            binding.tvProgressStatus.text = message
            binding.progressBar.progress = progress
            binding.tvProgressPercent.text = "$progress%"

            binding.btnGenerate3D.isEnabled = false
            binding.btnCamera.isEnabled = false
            binding.btnGallery.isEnabled = false
        }
    }

    private fun showSuccess() {
        runOnUiThread {
            binding.cvProgress.visibility = View.GONE
            isProcessing = false

            Toast.makeText(this, "✅ 3D Model Ready!", Toast.LENGTH_LONG).show()

            // Show success dialog
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Success! 🎉")
                .setMessage("Your 3D model is ready to use in AR!\n\nWhat would you like to do?")
                .setPositiveButton("Try in AR") { _, _ ->
                    startActivity(Intent(this, ProductListActivity::class.java))
                }
                .setNegativeButton("Add Another") { _, _ ->
                    resetForm()
                }
                .setCancelable(false)
                .show()

            updateProductCount()
        }
    }

    private fun handleError(product: Product, errorMessage: String) {
        runOnUiThread {
            binding.cvProgress.visibility = View.GONE
            isProcessing = false

            // Update product status
            val failedProduct = product.copy(status = ProductStatus.FAILED)
            productManager.saveProduct(failedProduct)

            // Enable buttons
            binding.btnGenerate3D.isEnabled = productManager.canAddProduct()
            binding.btnCamera.isEnabled = true
            binding.btnGallery.isEnabled = true

            Toast.makeText(this, "❌ Error: $errorMessage", Toast.LENGTH_LONG).show()

            // Show error dialog
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Generation Failed")
                .setMessage("Error: $errorMessage\n\nWould you like to try again?")
                .setPositiveButton("Retry") { _, _ ->
                    // User can try again
                }
                .setNegativeButton("Cancel") { _, _ ->
                    resetForm()
                }
                .show()
        }
    }

    private fun resetForm() {
        selectedImageUri = null
        selectedImageFile = null
        currentTaskId = null

        binding.ivImagePreview.visibility = View.GONE
        binding.llPlaceholder.visibility = View.VISIBLE
        binding.etProductName.text?.clear()
        binding.spinnerCategory.setSelection(0)
        binding.cvProgress.visibility = View.GONE

        binding.btnGenerate3D.isEnabled = false
        binding.btnCamera.isEnabled = true
        binding.btnGallery.isEnabled = true

        updateProductCount()
    }

    private fun updateProductCount() {
        val count = productManager.getProductsCount()
        binding.tvProductCount.text = "$count/${Constants.MAX_PRODUCTS}"
    }
}