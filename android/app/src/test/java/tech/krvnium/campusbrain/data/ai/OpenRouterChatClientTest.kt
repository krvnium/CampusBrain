package tech.krvnium.campusbrain.data.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class OpenRouterChatClientTest {
    @Test
    fun parsesContentAndTopLevelRoutedModel() {
        val response = parseOpenRouterChatResponse(
            """{"model":"provider/routed-model","choices":[{"message":{"content":"Grounded answer"}}]}""",
        )

        assertEquals("Grounded answer", response.content)
        assertEquals("provider/routed-model", response.actualModel)
    }
}
