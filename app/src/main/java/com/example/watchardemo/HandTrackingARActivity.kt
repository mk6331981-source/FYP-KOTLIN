package com.example.watchardemo

import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.example.watchardemo.utils.ProductManager
import com.example.watchardemo.models.ProductStatus
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class HandTrackingARActivity : AppCompatActivity() {

    private lateinit var cameraPreview: PreviewView
    private lateinit var handOverlay: HandOverlayView
    private lateinit var instructionText: TextView
    private lateinit var btnBack: Button

    private var handLandmarker: HandLandmarker? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private lateinit var cameraExecutor: ExecutorService

    // ✅ NEW - Product Management
    private lateinit var productManager: ProductManager
    private var currentProductId: String? = null
    private var currentModelPath: String? = null

    private val TAG = "HandTrackingAR"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Log.d(TAG, "=== Activity Created ===")

        try {
            setContentView(R.layout.activity_hand_tracking)
            Log.d(TAG, "Layout inflated successfully")
        } catch (e: Exception) {
            Log.e(TAG, "ERROR: Layout inflation failed - ${e.message}")
            Toast.makeText(this, "Layout Error: ${e.message}", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        // Initialize views
        try {
            cameraPreview = findViewById(R.id.cameraPreview)
            handOverlay = findViewById(R.id.handOverlay)
            instructionText = findViewById(R.id.instructionText)
            btnBack = findViewById(R.id.btnBack)
            Log.d(TAG, "All views initialized")
        } catch (e: Exception) {
            Log.e(TAG, "ERROR: View initialization failed - ${e.message}")
            Toast.makeText(this, "View Error: ${e.message}", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        // ✅ NEW - Initialize Product Manager
        productManager = ProductManager(this)

        // ✅ NEW - Get product from intent
        currentProductId = intent.getStringExtra("PRODUCT_ID")
        currentModelPath = intent.getStringExtra("MODEL_PATH")

        // ✅ NEW - Load product or show selection
        if (currentProductId == null || currentModelPath == null) {
            showProductSelection()
        } else {
            loadProductModel()
        }

        // Back button
        btnBack.setOnClickListener {
            Log.d(TAG, "Back button clicked")
            finish()
        }

        // Camera executor
        cameraExecutor = Executors.newSingleThreadExecutor()
        Log.d(TAG, "Camera executor created")

        // Setup MediaPipe
        instructionText.text = "Initializing hand tracking..."
        setupHandLandmarker()
    }

    // ✅ NEW - Show product selection dialog
    private fun showProductSelection() {
        val products = productManager.getReadyProducts()

        if (products.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("No Products Available")
                .setMessage("Please upload a product first from the main screen.")
                .setPositiveButton("OK") { _, _ ->
                    finish()
                }
                .setCancelable(false)
                .show()
            return
        }

        val productNames = products.map { it.name }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Select Product to Try")
            .setItems(productNames) { _, which ->
                val selectedProduct = products[which]
                currentProductId = selectedProduct.id
                currentModelPath = selectedProduct.modelPath
                loadProductModel()
            }
            .setNegativeButton("Cancel") { _, _ ->
                finish()
            }
            .setCancelable(false)
            .show()
    }

    // ✅ NEW - Load selected product model
    private fun loadProductModel() {
        if (currentModelPath == null) {
            Toast.makeText(this, "Model path not found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // Get product details
        val product = currentProductId?.let { productManager.getProduct(it) }

        if (product == null) {
            Toast.makeText(this, "Product not found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // Check if model is ready
        if (product.status != ProductStatus.READY) {
            AlertDialog.Builder(this)
                .setTitle("Product Not Ready")
                .setMessage("This product is still ${product.status.name.lowercase()}. Please wait or select another product.")
                .setPositiveButton("Select Another") { _, _ ->
                    showProductSelection()
                }
                .setNegativeButton("Cancel") { _, _ ->
                    finish()
                }
                .setCancelable(false)
                .show()
            return
        }

        // ✅ Load model into overlay
        handOverlay.setModelPath(currentModelPath!!)

        Log.d(TAG, "Product loaded: ${product.name}")
        Log.d(TAG, "Model path: $currentModelPath")

        runOnUiThread {
            Toast.makeText(this, "Loaded: ${product.name}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupHandLandmarker() {
        Log.d(TAG, "=== Setting up Hand Landmarker ===")

        try {
            // Check if model file exists
            val assetManager = assets
            val modelFiles = assetManager.list("") ?: arrayOf()
            Log.d(TAG, "Files in assets: ${modelFiles.joinToString()}")

            if (!modelFiles.contains("hand_landmarker.task")) {
                Log.e(TAG, "ERROR: hand_landmarker.task NOT FOUND in assets!")
                runOnUiThread {
                    instructionText.text = "❌ Model file missing!\nAdd hand_landmarker.task to assets folder"
                    Toast.makeText(this, "Model file not found in assets!", Toast.LENGTH_LONG).show()
                }
                return
            }

            Log.d(TAG, "Model file found in assets ✓")

            val baseOptions = BaseOptions.builder()
                .setModelAssetPath("hand_landmarker.task")
                .build()

            val options = HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setNumHands(1)
                .setMinHandDetectionConfidence(0.3f)
                .setMinHandPresenceConfidence(0.3f)
                .setMinTrackingConfidence(0.3f)
                .setResultListener { result, image ->
                    runOnUiThread {
                        handOverlay.setHandLandmarks(result, image.width, image.height)

                        if (result.landmarks().isNotEmpty()) {
                            instructionText.text = "✓ Hand Detected! Pinch to zoom"
                            Log.d(TAG, "Hand detected - ${result.landmarks().size} hand(s)")
                        } else {
                            instructionText.text = "Show your hand 👋"
                        }
                    }
                }
                .setErrorListener { error ->
                    Log.e(TAG, "Landmarker Error: ${error.message}")
                    runOnUiThread {
                        Toast.makeText(this, "Detection error: ${error.message}", Toast.LENGTH_SHORT).show()
                    }
                }
                .build()

            handLandmarker = HandLandmarker.createFromOptions(this, options)

            Log.d(TAG, "Hand Landmarker created successfully ✓")

            runOnUiThread {
                Toast.makeText(this, "Hand tracking ready!", Toast.LENGTH_SHORT).show()
                instructionText.text = "Starting camera..."
            }

            startCamera()

        } catch (e: Exception) {
            Log.e(TAG, "ERROR in setupHandLandmarker: ${e.message}")
            e.printStackTrace()

            runOnUiThread {
                instructionText.text = "❌ Setup Error: ${e.message}"
                Toast.makeText(this, "Setup failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun startCamera() {
        Log.d(TAG, "=== Starting Camera ===")

        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)

        cameraProviderFuture.addListener({
            try {
                cameraProvider = cameraProviderFuture.get()
                Log.d(TAG, "Camera provider obtained ✓")
                bindCamera()
            } catch (e: Exception) {
                Log.e(TAG, "ERROR: Camera provider failed - ${e.message}")
                e.printStackTrace()
                runOnUiThread {
                    instructionText.text = "❌ Camera Error: ${e.message}"
                    Toast.makeText(this, "Camera error: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun bindCamera() {
        Log.d(TAG, "=== Binding Camera ===")

        val cameraProvider = cameraProvider ?: run {
            Log.e(TAG, "ERROR: Camera provider is null")
            return
        }

        try {
            // Preview
            val preview = Preview.Builder().build()
            preview.setSurfaceProvider(cameraPreview.surfaceProvider)
            Log.d(TAG, "Preview configured ✓")

            // Image Analysis
            val imageAnalyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .build()

            imageAnalyzer.setAnalyzer(cameraExecutor) { imageProxy ->
                detectHand(imageProxy)
            }
            Log.d(TAG, "Image analyzer configured ✓")

            // BACK CAMERA
            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            Log.d(TAG, "Camera selector: BACK CAMERA ✓")

            // Unbind previous
            cameraProvider.unbindAll()
            Log.d(TAG, "Previous bindings cleared ✓")

            // Bind
            cameraProvider.bindToLifecycle(
                this,
                cameraSelector,
                preview,
                imageAnalyzer
            )

            Log.d(TAG, "Camera bound successfully ✓✓✓")

            runOnUiThread {
                instructionText.text = "Show your hand 👋"
                Toast.makeText(this, "Camera ready!", Toast.LENGTH_SHORT).show()
            }

        } catch (e: Exception) {
            Log.e(TAG, "ERROR: Camera binding failed - ${e.message}")
            e.printStackTrace()

            runOnUiThread {
                instructionText.text = "❌ Binding Error: ${e.message}"
                Toast.makeText(this, "Binding error: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun detectHand(imageProxy: ImageProxy) {
        try {
            val bitmap = imageProxy.toBitmap()
            val rotatedBitmap = rotateBitmap(bitmap, imageProxy.imageInfo.rotationDegrees)

            val mpImage = BitmapImageBuilder(rotatedBitmap).build()
            val timestampMs = System.currentTimeMillis()

            handLandmarker?.detectAsync(mpImage, timestampMs)

        } catch (e: Exception) {
            Log.e(TAG, "Detection error: ${e.message}")
        } finally {
            imageProxy.close()
        }
    }

    private fun ImageProxy.toBitmap(): Bitmap {
        val plane = planes[0]
        val buffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * width

        val bitmap = Bitmap.createBitmap(
            width + rowPadding / pixelStride,
            height,
            Bitmap.Config.ARGB_8888
        )
        bitmap.copyPixelsFromBuffer(buffer)

        return Bitmap.createBitmap(bitmap, 0, 0, width, height)
    }

    private fun rotateBitmap(bitmap: Bitmap, rotationDegrees: Int): Bitmap {
        if (rotationDegrees == 0) return bitmap

        val matrix = Matrix()
        matrix.postRotate(rotationDegrees.toFloat())
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "Activity destroying")
        cameraExecutor.shutdown()
        handLandmarker?.close()
        cameraProvider?.unbindAll()
    }

    override fun onPause() {
        super.onPause()
        Log.d(TAG, "Activity paused")
        cameraProvider?.unbindAll()
    }

    override fun onResume() {
        super.onResume()
        Log.d(TAG, "Activity resumed")
        if (handLandmarker != null && cameraProvider != null) {
            bindCamera()
        }
    }
}