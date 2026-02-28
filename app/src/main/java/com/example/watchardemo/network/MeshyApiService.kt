package com.example.watchardemo.network

import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.*

interface MeshyApiService {

    // Step 1: Upload image and create 3D task
    @Multipart
    @POST("v2/image-to-3d")
    suspend fun createImageTo3DTask(
        @Header("Authorization") apiKey: String,
        @Part image: MultipartBody.Part,
        @Part("enable_pbr") enablePbr: RequestBody,
        @Part("ai_model") aiModel: RequestBody
    ): Response<MeshyTaskResponse>

    // Step 2: Check task status (polling)
    @GET("v2/image-to-3d/{taskId}")
    suspend fun getTaskStatus(
        @Header("Authorization") apiKey: String,
        @Path("taskId") taskId: String
    ): Response<MeshyTaskResponse>

    // Step 3: Download GLB file
    @GET
    @Streaming
    suspend fun downloadModel(
        @Url fileUrl: String
    ): Response<ResponseBody>
}

// API Response Models
data class MeshyTaskResponse(
    val id: String,
    val status: String,  // PENDING, PROCESSING, SUCCEEDED, FAILED
    val progress: Int,   // 0-100
    val model_urls: ModelUrls?,
    val thumbnail_url: String?,
    val task_error: TaskError?,
    val created_at: Long,
    val finished_at: Long?
)

data class ModelUrls(
    val glb: String?,
    val fbx: String?,
    val usdz: String?,
    val mtl: String?,
    val obj: String?
)

data class TaskError(
    val message: String?,
    val code: String?
)