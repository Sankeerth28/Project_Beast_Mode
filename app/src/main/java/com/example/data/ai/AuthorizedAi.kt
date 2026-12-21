package com.example.data.ai

import com.example.data.db.BeastDao
import com.example.data.db.ExternalGrants
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.type.Content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope

fun interface AiTransport {
    suspend fun send(input: Content, onChunk: ((String) -> Unit)?): String
}

internal class FirebaseTransport(private val model: () -> GenerativeModel) : AiTransport {
    override suspend fun send(input: Content, onChunk: ((String) -> Unit)?): String {
        check(com.example.BuildConfig.BUILD_TYPE != "dev") { "Cloud AI is disabled in Beast Mode DEV." }
        val remote = model()
        currentCoroutineContext().ensureActive()
        if (onChunk == null) return remote.generateContent(input).text.orEmpty()
        val response = StringBuilder()
        remote.generateContentStream(input).collect { chunk ->
            currentCoroutineContext().ensureActive()
            chunk.text?.takeIf { it.isNotEmpty() }?.let {
                response.append(it)
                onChunk(response.toString())
            }
        }
        return response.toString()
    }
}

internal enum class AiPurpose { COACH, MEAL_TEXT, MEAL_PHOTO }

internal class ConsentDenied : IllegalStateException("AI permission is off or changed. Review privacy settings.")

/** Called separately for every primary and fallback attempt. Never trust a UI snapshot as authority. */
internal suspend fun AiTransport.authorizedSend(
    dao: BeastDao,
    purpose: AiPurpose,
    onChunk: ((String) -> Unit)? = {},
    payload: (ExternalGrants) -> Content
): String = supervisorScope {
    val changes = dao.observeExternalGrants()
    val grants = changes.first() ?: throw ConsentDenied()
    val permitted = when (purpose) {
        AiPurpose.COACH, AiPurpose.MEAL_TEXT -> grants.coach
        AiPurpose.MEAL_PHOTO -> grants.photo
    }
    if (!permitted) throw ConsentDenied()
    val request = async(start = CoroutineStart.LAZY) {
        val input = payload(grants)
        if (changes.first() != grants) throw ConsentDenied()
        currentCoroutineContext().ensureActive()
        send(input, onChunk)
    }
    val monitor = launch(start = CoroutineStart.UNDISPATCHED) {
        changes.first { it != grants }
        request.cancel()
    }
    try {
        request.await()
    } catch (cancelled: CancellationException) {
        currentCoroutineContext().ensureActive()
        throw ConsentDenied()
    } finally {
        monitor.cancel()
    }
}
