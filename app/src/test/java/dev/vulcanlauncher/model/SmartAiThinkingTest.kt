package dev.vulcanlauncher.model

import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Test

class SmartAiThinkingTest {
    @Test
    fun gemmaAnswersWithoutThinking() {
        for (model in listOf("@cf/google/gemma-4-26b-a4b-it", "workers-ai/@cf/google/gemma-4-26b-a4b-it")) {
            val sent = JSONObject(aiRequest(model, listOf(AiApp("com.example", "Example"))))
            assertFalse(sent.getJSONObject("chat_template_kwargs").getBoolean("enable_thinking"))
        }
        // Other models may refuse a field they don't know.
        for (model in listOf(AI_MODEL_LLAMA, AI_MODEL_GPT)) assertFalse(
            JSONObject(aiPing(model)).has("chat_template_kwargs")
        )
    }
}
