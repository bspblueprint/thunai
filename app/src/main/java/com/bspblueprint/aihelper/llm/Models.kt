package com.bspblueprint.aihelper.llm

/** A language model of the app. [slot] is its place in memory: all share one, so only the one in use is loaded. */
data class ModelChoice(val id: String, val name: String, val short: String, val file: String, val url: String, val bytes: Long, val slot: Int, val job: String, /** For a model that would think aloud before it answers. */ val noThink: Boolean = false)

object Models {
    /**
     * Apache-2.0. Google's Gemma 4 E2B from its 4-bit training, as a file by Unsloth. Text only: the parts for pictures and sound are other
     * files. Google's phone build comes in a form that llama.cpp can't read, and the 2-bit file that is offered in its place (2.19 GB) was
     * tried and left out: it didn't know what insmod is, and mixed other languages into its answers. This one answered like Google's own
     * 4-bit file, which is 3.35 GB.
     */
    val GEMMA = ModelChoice(
        "gemma-4-e2b", "Gemma 4 E2B", "Gemma 4", "gemma-4-E2B-it-qat-UD-Q4_K_XL.gguf",
        "https://huggingface.co/unsloth/gemma-4-E2B-it-qat-GGUF/resolve/main/gemma-4-E2B-it-qat-UD-Q4_K_XL.gguf", 2_620_370_976L, 1, "Answers your questions.",
    )
    /**
     * Apache-2.0. Gemma 4 E2B by Google in the form for Google's own engine, LiteRT-LM, with the part that guesses ahead and the part that looks at photos.
     * Only for Pixel 9 phones, in place of [GEMMA]. There are builds for the AI chip of the Tensor G5 and G6, but none for the G4.
     */
    val GEMMA_LITE = ModelChoice(
        "gemma-4-e2b-lite", "Gemma 4 E2B", "Gemma 4", "gemma-4-E2B-it.litertlm",
        "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm", 2_588_147_712L, 1, "Answers your questions and reads photos.",
    )
    /**
     * The first of these answers. Any others can be picked in its place in Settings. On a Pixel 9 the second one is only there for the case that Google's
     * engine doesn't work.
     */
    val all get() = if (Tensor.here) listOf(GEMMA_LITE, GEMMA) else listOf(GEMMA)

    /** Models that older versions of the app could download, by id and file. They are no longer used, only offered for deletion. */
    val OLD = mapOf(
        "qwen2.5-1.5b" to "qwen2.5-1.5b-instruct-q4_k_m.gguf", "qwen2.5-0.5b" to "qwen2.5-0.5b-instruct-q4_k_m.gguf", "qwen2.5-coder-1.5b" to "qwen2.5-coder-1.5b-instruct-q4_k_m.gguf",
        "llama3.2-1b" to "Llama-3.2-1B-Instruct-Q4_K_M.gguf", "llama3.2-3b" to "Llama-3.2-3B-Instruct-Q4_K_M.gguf", "phi-4-mini" to "microsoft_Phi-4-mini-instruct-Q4_K_M.gguf",
        "qwen3.5-2b" to "Qwen_Qwen3.5-2B-Q4_0.gguf", "qwen3.5-2b-before" to "Qwen3.5-2B-Q4_K_M.gguf",
    )
    /**
     * LFM2.5 350M, which did short rewordings until the end of December 2026, by id and file. Gemma does them now. Everybody has this file, and it answered nothing else,
     * so the app deletes it by itself.
     */
    val LFM = "lfm2.5-350m" to "LFM2.5-350M-Q4_K_M.gguf"
}
