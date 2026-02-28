package com.example.watchardemo

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min

class HandOverlayView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    private var handLandmarks: HandLandmarkerResult? = null
    private var imageWidth = 1
    private var imageHeight = 1

    private var watchX = 0f
    private var watchY = 0f
    private var isHandDetected = false

    // Scale variables
    private var scaleFactor = 1.0f
    private val minScale = 0.5f
    private val maxScale = 3.0f
    private lateinit var scaleDetector: ScaleGestureDetector

    // 3D Model variables
    private var watch3DModel: Bitmap? = null
    private var isModelLoading = false
    private var modelLoadError = false

    // ✅ NEW - Dynamic model path
    private var currentModelPath: String? = null

    private val landmarkPaint = Paint().apply {
        color = Color.RED
        style = Paint.Style.FILL
        strokeWidth = 8f
    }

    private val connectionPaint = Paint().apply {
        color = Color.GREEN
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }

    private val watchBorderPaint = Paint().apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }

    private val textPaint = Paint().apply {
        color = Color.WHITE
        textSize = 20f
        textAlign = Paint.Align.CENTER
        setShadowLayer(4f, 0f, 0f, Color.BLACK)
    }

    init {
        scaleDetector = ScaleGestureDetector(context, ScaleListener())

        post {
            watchX = width / 2f
            watchY = height / 2f
        }

        // Load default 3D model (fallback)
        load3DWatchModel()
    }

    // ✅ NEW - Set model path dynamically
    fun setModelPath(modelPath: String) {
        currentModelPath = modelPath
        loadCustomModel(modelPath)
    }

    // ✅ NEW - Load custom GLB model
    private fun loadCustomModel(modelPath: String) {
        if (isModelLoading) return
        isModelLoading = true

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val modelFile = File(modelPath)

                if (!modelFile.exists()) {
                    withContext(Dispatchers.Main) {
                        modelLoadError = true
                        isModelLoading = false
                        // Fallback to default
                        load3DWatchModel()
                    }
                    return@launch
                }

                // For now, create a representative bitmap
                // In future, you can integrate a GLB renderer here
                val bitmap = createModelPreviewBitmap(modelFile.name)

                withContext(Dispatchers.Main) {
                    watch3DModel = bitmap
                    isModelLoading = false
                    modelLoadError = false
                    invalidate()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    modelLoadError = true
                    isModelLoading = false
                    // Fallback to default
                    load3DWatchModel()
                }
            }
        }
    }

    // ✅ NEW - Create preview bitmap for custom models
    private fun createModelPreviewBitmap(fileName: String): Bitmap {
        val bitmap = Bitmap.createBitmap(200, 240, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Draw enhanced 3D watch representation
        draw3DWatch(canvas, 100f, 120f)

        // Add custom model indicator
        val paint = Paint().apply {
            color = Color.WHITE
            textSize = 12f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        canvas.drawText("Custom 3D", 100f, 220f, paint)

        return bitmap
    }

    private inner class ScaleListener : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            scaleFactor *= detector.scaleFactor
            scaleFactor = max(minScale, min(scaleFactor, maxScale))
            invalidate()
            return true
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        return true
    }

    fun setHandLandmarks(result: HandLandmarkerResult?, imgWidth: Int, imgHeight: Int) {
        handLandmarks = result
        imageWidth = imgWidth
        imageHeight = imgHeight

        isHandDetected = result?.landmarks()?.isNotEmpty() == true

        if (isHandDetected) {
            val landmarks = result?.landmarks()?.get(0)
            val wrist = landmarks?.get(0)

            // Calculate wrist size based on hand landmarks
            val indexMcp = landmarks?.get(5)  // Index finger base
            val pinkyMcp = landmarks?.get(17) // Pinky finger base

            if (wrist != null && indexMcp != null && pinkyMcp != null) {
                watchX = wrist.x() * width
                watchY = wrist.y() * height

                // Calculate hand width (distance between index and pinky base)
                val handWidth = kotlin.math.sqrt(
                    Math.pow((indexMcp.x() - pinkyMcp.x()).toDouble() * width, 2.0) +
                            Math.pow((indexMcp.y() - pinkyMcp.y()).toDouble() * height, 2.0)
                ).toFloat()

                // Adjust scale based on hand width (wrist size)
                scaleFactor = (handWidth / 150f).coerceIn(0.7f, 1.5f)
            }
        }

        invalidate()
    }

    private fun load3DWatchModel() {
        if (isModelLoading) return
        isModelLoading = true

        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Simple 3D watch representation using Canvas
                val bitmap = Bitmap.createBitmap(200, 240, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)

                // Draw 3D-like watch
                draw3DWatch(canvas, 100f, 120f)

                withContext(Dispatchers.Main) {
                    watch3DModel = bitmap
                    isModelLoading = false
                    invalidate()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    modelLoadError = true
                    isModelLoading = false
                    invalidate()
                }
            }
        }
    }

    private fun draw3DWatch(canvas: Canvas, centerX: Float, centerY: Float) {
        // Watch body (3D effect with shadows)
        val paint = Paint().apply {
            isAntiAlias = true
        }

        // Shadow layers for 3D depth
        paint.color = Color.argb(100, 0, 0, 0)
        canvas.drawRoundRect(
            RectF(centerX - 52, centerY - 62, centerX + 52, centerY + 62),
            25f, 25f, paint
        )

        // Main watch body - gradient for 3D effect
        val gradient = RadialGradient(
            centerX, centerY - 20, 80f,
            intArrayOf(Color.rgb(60, 60, 70), Color.rgb(30, 30, 40)),
            null,
            Shader.TileMode.CLAMP
        )
        paint.shader = gradient
        canvas.drawRoundRect(
            RectF(centerX - 50, centerY - 60, centerX + 50, centerY + 60),
            20f, 20f, paint
        )

        // Screen with glow
        paint.shader = null
        paint.color = Color.rgb(20, 120, 255)
        canvas.drawRoundRect(
            RectF(centerX - 42, centerY - 52, centerX + 42, centerY + 52),
            15f, 15f, paint
        )

        // Screen content
        val screenPaint = Paint().apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }

        // Time
        screenPaint.textSize = 24f
        screenPaint.isFakeBoldText = true
        canvas.drawText("12:00", centerX, centerY - 15, screenPaint)

        // Activity rings
        screenPaint.textSize = 30f
        canvas.drawText("◯◯◯", centerX, centerY + 20, screenPaint)

        // Watch band straps (3D)
        paint.color = Color.rgb(255, 140, 0) // Orange band
        // Top strap
        canvas.drawRect(centerX - 15, centerY - 70, centerX + 15, centerY - 60, paint)
        // Bottom strap
        canvas.drawRect(centerX - 15, centerY + 60, centerX + 15, centerY + 70, paint)

        // Highlight for glossy effect
        paint.color = Color.argb(100, 255, 255, 255)
        canvas.drawRoundRect(
            RectF(centerX - 40, centerY - 50, centerX - 10, centerY - 30),
            10f, 10f, paint
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        canvas.save()
        canvas.scale(scaleFactor, scaleFactor, watchX, watchY)

        // Draw 3D watch model if loaded
        if (watch3DModel != null) {
            val destRect = RectF(
                watchX - 100,
                watchY - 120,
                watchX + 100,
                watchY + 120
            )
            canvas.drawBitmap(watch3DModel!!, null, destRect, null)
        } else if (isModelLoading) {
            // Loading indicator
            canvas.drawText("Loading Watch...", watchX, watchY, textPaint)
        } else if (modelLoadError) {
            // Fallback to simple watch
            drawSimpleWatch(canvas, watchX, watchY)
        }

        canvas.restore()

        // Hand landmarks
        if (isHandDetected) {
            handLandmarks?.let { result ->
                if (result.landmarks().isNotEmpty()) {
                    val landmarks = result.landmarks()[0]

                    landmarks.forEach { landmark ->
                        val x = landmark.x() * width
                        val y = landmark.y() * height
                        canvas.drawCircle(x, y, 8f, landmarkPaint)
                    }

                    drawHandConnections(canvas, landmarks)
                }
            }
        }

        // Status text
        val statusText = when {
            isModelLoading -> "Loading 3D Model..."
            !isHandDetected -> "Show your hand 👋"
            currentModelPath != null -> "Custom Product ⌚ | Zoom: %.1fx".format(scaleFactor)
            else -> "Watch on wrist ⌚ | Zoom: %.1fx".format(scaleFactor)
        }
        canvas.drawText(statusText, width / 2f, 60f, textPaint)
    }

    private fun drawSimpleWatch(canvas: Canvas, x: Float, y: Float) {
        val watchWidth = 100f
        val watchHeight = 120f

        val watchRect = RectF(
            x - watchWidth / 2,
            y - watchHeight / 2,
            x + watchWidth / 2,
            y + watchHeight / 2
        )

        canvas.drawRoundRect(watchRect, 20f, 20f, watchBorderPaint)

        val iconPaint = Paint().apply {
            color = Color.WHITE
            textSize = 50f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        canvas.drawText("⌚", x, y + 15, iconPaint)
    }

    private fun drawHandConnections(canvas: Canvas, landmarks: List<com.google.mediapipe.tasks.components.containers.NormalizedLandmark>) {
        val connections = listOf(
            0 to 1, 1 to 2, 2 to 3, 3 to 4,
            0 to 5, 5 to 6, 6 to 7, 7 to 8,
            0 to 9, 9 to 10, 10 to 11, 11 to 12,
            0 to 13, 13 to 14, 14 to 15, 15 to 16,
            0 to 17, 17 to 18, 18 to 19, 19 to 20,
            5 to 9, 9 to 13, 13 to 17
        )

        connections.forEach { (start, end) ->
            val startPoint = landmarks[start]
            val endPoint = landmarks[end]
            canvas.drawLine(
                startPoint.x() * width,
                startPoint.y() * height,
                endPoint.x() * width,
                endPoint.y() * height,
                connectionPaint
            )
        }
    }
}