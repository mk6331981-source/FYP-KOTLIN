package com.example.watchardemo

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.ar.core.ArCoreApk
import com.google.ar.core.Config
import com.google.ar.core.Session
import com.google.ar.core.exceptions.UnavailableApkTooOldException
import com.google.ar.core.exceptions.UnavailableArcoreNotInstalledException
import com.google.ar.core.exceptions.UnavailableSdkTooOldException
import com.google.ar.core.exceptions.UnavailableUserDeclinedInstallationException

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var btnStartAR: Button
    private lateinit var btnHandTracking: Button
    private lateinit var btnUploadProduct: Button  // ✅ ADD THIS LINE
    private var session: Session? = null
    private var installRequested = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.statusText)
        btnStartAR = findViewById(R.id.btnStartAR)
        btnHandTracking = findViewById(R.id.btnHandTracking)
        btnUploadProduct = findViewById(R.id.btnUploadProduct)  // ✅ ADD THIS LINE


        if (checkCameraPermission()) {
            startARInitialization()
        } else {
            askCameraPermission()
        }

        // Surface AR Button
        btnStartAR.setOnClickListener {
            openARViewer()
        }

        // Hand Tracking Button
        btnHandTracking.setOnClickListener {
            openHandTrackingAR()
        }

        // ✅ ADD THIS - Upload Product Button
        btnUploadProduct.setOnClickListener {
            val intent = Intent(this, ImageTo3DActivity::class.java)
            startActivity(intent)
        }
    }

    private fun checkCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun askCameraPermission() {
        statusText.text = "Camera permission required for AR features"
        ActivityCompat.requestPermissions(
            this,
            arrayOf(Manifest.permission.CAMERA),
            100
        )
    }

    private fun startARInitialization() {
        statusText.text = "AR Watch Demo\n\nChecking ARCore installation..."

        try {
            val installStatus = ArCoreApk.getInstance().requestInstall(this, !installRequested)
            when (installStatus) {
                ArCoreApk.InstallStatus.INSTALL_REQUESTED -> {
                    installRequested = true
                    statusText.text = "Installing ARCore...\nPlease wait"
                    return
                }
                ArCoreApk.InstallStatus.INSTALLED -> {
                    createARSession()
                }
                else -> {
                    statusText.text = "ARCore installation failed"
                }
            }
        } catch (e: UnavailableUserDeclinedInstallationException) {
            statusText.text = "ARCore installation declined\n\nPlease install ARCore from Play Store"
            displayPlayStoreButton()
        } catch (e: Exception) {
            statusText.text = "Error: " + e.message
        }
    }

    private fun createARSession() {
        try {
            session = Session(this)
            val config = Config(session)
            config.updateMode = Config.UpdateMode.LATEST_CAMERA_IMAGE
            config.planeFindingMode = Config.PlaneFindingMode.HORIZONTAL_AND_VERTICAL
            config.lightEstimationMode = Config.LightEstimationMode.AMBIENT_INTENSITY
            session?.configure(config)

            statusText.text = "ARCore Ready! ✓\n\n" +
                    "📱 Device: Samsung Galaxy A32\n" +
                    "🔧 AR Engine: Google ARCore\n\n" +
                    "Choose Mode:\n" +
                    "📤 Upload Product - Create 3D model\n" +
                    "🖐️ Hand Tracking - Try on your hand\n" +
                    "📱 Surface View - Place on surface\n\n" +
                    "✨ All modes support pinch zoom!"

            btnStartAR.visibility = Button.VISIBLE
            btnStartAR.text = "📱 VIEW ON SURFACE"

            btnHandTracking.visibility = Button.VISIBLE
            btnHandTracking.text = "🖐️ VIEW ON YOUR HAND"

            // ✅ ADD THIS - Show Upload Button
            btnUploadProduct.visibility = Button.VISIBLE
            btnUploadProduct.text = "📤 UPLOAD NEW PRODUCT"

            Toast.makeText(this, "AR Ready! Choose your mode", Toast.LENGTH_LONG).show()

        } catch (e: UnavailableArcoreNotInstalledException) {
            statusText.text = "ARCore not installed"
            displayPlayStoreButton()
        } catch (e: UnavailableApkTooOldException) {
            statusText.text = "Please update ARCore"
            displayPlayStoreButton()
        } catch (e: UnavailableSdkTooOldException) {
            statusText.text = "Please update Android OS"
        } catch (e: Exception) {
            statusText.text = "AR Session Error: " + e.message
        }
    }

    private fun openARViewer() {
        statusText.text = "Launching Surface AR...\n\nPlease wait"

        // Dropbox direct download link
        val watchModelUrl = "https://www.dropbox.com/scl/fi/625nbhjr1l6tgg937n7ra/apple_watch_ultra_2.glb?rlkey=zzz669plxlf3ypmer3pcvnq7r&st=512nvfno&dl=1"

        // Scene Viewer URL with resizable=true for pinch zoom
        val sceneViewerUrl = "https://arvr.google.com/scene-viewer/1.0?file=${Uri.encode(watchModelUrl)}&mode=ar_preferred&resizable=true&title=${Uri.encode("Watch AR Demo")}"

        val intent = Intent(Intent.ACTION_VIEW)
        intent.data = Uri.parse(sceneViewerUrl)
        intent.setPackage("com.google.android.googlequicksearchbox")

        if (intent.resolveActivity(packageManager) != null) {
            try {
                startActivity(intent)

                Toast.makeText(
                    this,
                    "Point at flat surface → Tap to place → Pinch to zoom!",
                    Toast.LENGTH_LONG
                ).show()

                statusText.text = "Surface AR Launched!\n\n" +
                        "Instructions:\n" +
                        "1. Point camera at floor/table\n" +
                        "2. Move phone slowly\n" +
                        "3. Wait for white circle\n" +
                        "4. Tap to place watch\n" +
                        "5. 🤏 Pinch to zoom in/out\n" +
                        "6. Drag to rotate\n" +
                        "7. Tap watch to reset"

            } catch (e: Exception) {
                Toast.makeText(
                    this,
                    "Error: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
                statusText.text = "Error launching AR\n\n${e.message}"
            }
        } else {
            showGoogleAppInstallPrompt()
        }
    }

    private fun openHandTrackingAR() {
        statusText.text = "Launching Hand Tracking AR..."

        Toast.makeText(
            this,
            "Show your hand to camera → Watch appears on wrist!",
            Toast.LENGTH_LONG
        ).show()

        val intent = Intent(this, HandTrackingARActivity::class.java)
        startActivity(intent)
    }

    private fun showGoogleAppInstallPrompt() {
        statusText.text = "Google App Required\n\n" +
                "To use Surface AR, please install\n" +
                "Google app from Play Store\n\n" +
                "App Name: Google\n" +
                "Publisher: Google LLC\n\n" +
                "Note: Hand Tracking works without Google app!"

        btnStartAR.text = "INSTALL GOOGLE APP"
        btnStartAR.setOnClickListener {
            val playStoreIntent = Intent(Intent.ACTION_VIEW)
            playStoreIntent.data = Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.googlequicksearchbox")

            try {
                startActivity(playStoreIntent)
            } catch (e: Exception) {
                Toast.makeText(this, "Could not open Play Store", Toast.LENGTH_SHORT).show()
            }
        }

        // Hand tracking button still works
        btnHandTracking.visibility = Button.VISIBLE
        btnHandTracking.text = "🖐️ USE HAND TRACKING INSTEAD"

        Toast.makeText(this, "Surface AR needs Google app, but Hand Tracking works!", Toast.LENGTH_LONG).show()
    }

    private fun displayPlayStoreButton() {
        btnStartAR.visibility = Button.VISIBLE
        btnStartAR.text = "INSTALL ARCORE"
        btnStartAR.setOnClickListener {
            val intent = Intent(Intent.ACTION_VIEW)
            intent.data = Uri.parse("https://play.google.com/store/apps/details?id=com.google.ar.core")
            startActivity(intent)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == 100) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startARInitialization()
            } else {
                statusText.text = "Camera permission denied\n\nAR features require camera access"
                Toast.makeText(this, "Please grant camera permission", Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        session?.resume()
    }

    override fun onPause() {
        super.onPause()
        session?.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        session?.close()
        session = null
    }
}