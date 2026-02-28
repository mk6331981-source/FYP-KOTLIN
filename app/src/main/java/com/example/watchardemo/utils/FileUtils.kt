package com.example.watchardemo.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

object FileUtils {

    // Get file from URI (Gallery/Camera)
    fun getFileFromUri(context: Context, uri: Uri): File? {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri)
            val fileName = getFileName(context, uri)
            val file = File(context.cacheDir, fileName)

            inputStream?.use { input ->
                FileOutputStream(file).use { output ->
                    input.copyTo(output)
                }
            }
            file
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // Get original filename from URI
    private fun getFileName(context: Context, uri: Uri): String {
        var name = "image_${System.currentTimeMillis()}.jpg"

        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && nameIndex >= 0) {
                name = cursor.getString(nameIndex)
            }
        }

        return name
    }

    // Compress image if too large
    fun compressImage(file: File, maxSizeBytes: Int = Constants.MAX_IMAGE_SIZE): File {
        if (file.length() <= maxSizeBytes) return file

        val bitmap = BitmapFactory.decodeFile(file.path)
        var quality = 90

        do {
            val outputStream = FileOutputStream(file)
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
            outputStream.close()
            quality -= 10
        } while (file.length() > maxSizeBytes && quality > 10)

        return file
    }

    // Create multipart body for API
    fun createImageMultipart(file: File): MultipartBody.Part {
        val requestFile = file.asRequestBody("image/*".toMediaTypeOrNull())
        return MultipartBody.Part.createFormData("image_file", file.name, requestFile)
    }

    // Save downloaded GLB model
    fun saveModelFile(context: Context, inputStream: InputStream, fileName: String): String {
        val modelsDir = File(context.filesDir, Constants.MODELS_FOLDER)
        if (!modelsDir.exists()) {
            modelsDir.mkdirs()
        }

        val modelFile = File(modelsDir, fileName)
        FileOutputStream(modelFile).use { output ->
            inputStream.copyTo(output)
        }

        return modelFile.absolutePath
    }

    // Get all saved models
    fun getSavedModels(context: Context): List<File> {
        val modelsDir = File(context.filesDir, Constants.MODELS_FOLDER)
        return modelsDir.listFiles()?.toList() ?: emptyList()
    }

    // Delete model file
    fun deleteModel(modelPath: String): Boolean {
        return try {
            File(modelPath).delete()
        } catch (e: Exception) {
            false
        }
    }
}