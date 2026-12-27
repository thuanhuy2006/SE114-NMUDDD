package com.se114.recipeandmealplanner.core.translation

import android.content.Context
import android.net.ConnectivityManager
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Dịch ngay trên máy bằng Google ML Kit: không cần API key, không tốn hạn mức Gemini.
 * Gói ngôn ngữ (khoảng 30MB) tải một lần, nằm trong bộ nhớ riêng của app nên gỡ app là mất theo.
 */
class MlKitTextTranslator(context: Context) : TextTranslator {

    private val connectivity =
        context.applicationContext.getSystemService(ConnectivityManager::class.java)

    private val client by lazy {
        Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.ENGLISH)
                .setTargetLanguage(TranslateLanguage.VIETNAMESE)
                .build()
        )
    }

    private val mutex = Mutex()
    private var isReady = false

    override suspend fun prepare() = mutex.withLock {
        if (isReady) return@withLock
        val model = TranslateRemoteModel.Builder(TranslateLanguage.VIETNAMESE).build()
        val isDownloaded = RemoteModelManager.getInstance().isModelDownloaded(model).await()
        if (!isDownloaded && connectivity?.activeNetwork == null) {
            throw TranslationException("Cần có mạng để tải bộ dịch tiếng Việt trong lần đầu.")
        }
        try {
            withTimeout(DOWNLOAD_TIMEOUT_MS) {
                client.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
            }
        } catch (e: TimeoutCancellationException) {
            throw TranslationException("Tải bộ dịch tiếng Việt quá lâu. Vui lòng thử lại.", e)
        }
        isReady = true
    }

    override suspend fun translate(english: String): String = client.translate(english).await()

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { continuation.resume(it) }
        addOnFailureListener { continuation.resumeWithException(it) }
        addOnCanceledListener { continuation.cancel() }
    }

    private companion object {
        const val DOWNLOAD_TIMEOUT_MS = 120_000L
    }
}
