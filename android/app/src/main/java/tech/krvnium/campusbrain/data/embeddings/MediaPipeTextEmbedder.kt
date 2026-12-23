package tech.krvnium.campusbrain.data.embeddings

import android.content.Context
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.text.textembedder.TextEmbedder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import tech.krvnium.campusbrain.domain.retrieval.TextEmbeddingEngine

class MediaPipeTextEmbedder(context: Context) : TextEmbeddingEngine {
    private val appContext = context.applicationContext
    private val mutex = Mutex()
    private var embedder: TextEmbedder? = null

    override suspend fun embed(text: String): FloatArray? = withContext(Dispatchers.Default) {
        try {
            mutex.withLock {
                val task = embedder ?: createEmbedder().also { embedder = it }
                task.embed(text)
                    .embeddingResult()
                    .embeddings()
                    .firstOrNull()
                    ?.floatEmbedding()
                    ?.copyOf()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        } catch (_: LinkageError) {
            null
        }
    }

    private fun createEmbedder(): TextEmbedder {
        val baseOptions = BaseOptions.builder()
            .setDelegate(Delegate.CPU)
            .setModelAssetPath(MODEL_ASSET)
            .build()
        val options = TextEmbedder.TextEmbedderOptions.builder()
            .setBaseOptions(baseOptions)
            .setL2Normalize(true)
            .setQuantize(false)
            .build()
        return TextEmbedder.createFromOptions(appContext, options)
    }

    companion object {
        const val MODEL_NAME = "universal_sentence_encoder"
        private const val MODEL_ASSET = "universal_sentence_encoder.tflite"
    }
}
