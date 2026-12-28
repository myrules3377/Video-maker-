#include <jni.h>
#include <string>
#include <vector>
#include <algorithm>
#include "llama.h"

extern "C" JNIEXPORT jstring JNICALL
Java_com_shahzadmem_onvideostudio_QwenNative_generate(
        JNIEnv *env, jobject, jstring modelPath, jstring inputPrompt, jint maxTokens) {
    const char *model_path = env->GetStringUTFChars(modelPath, nullptr);
    const char *user_prompt = env->GetStringUTFChars(inputPrompt, nullptr);
    if (!model_path || !user_prompt) {
        if (model_path) env->ReleaseStringUTFChars(modelPath, model_path);
        if (user_prompt) env->ReleaseStringUTFChars(inputPrompt, user_prompt);
        return env->NewStringUTF("ERROR: Unable to read model path or prompt.");
    }

    std::string prompt =
        "<|im_start|>system\n"
        "You are an offline video storyboard planner. Return 4 to 6 concise numbered scene descriptions. "
        "Keep one consistent subject, setting, visual style and timeline. No introduction or markdown headings.\n"
        "<|im_end|>\n<|im_start|>user\n" + std::string(user_prompt) +
        "\nCreate a coherent cinematic scene sequence.\n<|im_end|>\n<|im_start|>assistant\n";

    llama_backend_init();
    std::string output;
    llama_model *model = nullptr;
    llama_context *ctx = nullptr;
    llama_sampler *sampler = nullptr;
    llama_batch batch{};

    do {
        llama_model_params model_params = llama_model_default_params();
        model_params.n_gpu_layers = 0;
        model = llama_model_load_from_file(model_path, model_params);
        if (!model) { output = "ERROR: Qwen model load failed. Check the downloaded GGUF file."; break; }

        const llama_vocab *vocab = llama_model_get_vocab(model);
        const int32_t prompt_len = static_cast<int32_t>(prompt.size());
        int32_t needed = -llama_tokenize(vocab, prompt.c_str(), prompt_len, nullptr, 0, true, true);
        if (needed <= 0 || needed > 900) { output = "ERROR: Prompt is too large for the phone's safe memory limit."; break; }
        std::vector<llama_token> tokens(static_cast<size_t>(needed));
        if (llama_tokenize(vocab, prompt.c_str(), prompt_len, tokens.data(), needed, true, true) < 0) {
            output = "ERROR: Qwen prompt tokenization failed."; break;
        }

        llama_context_params ctx_params = llama_context_default_params();
        const int32_t generation_limit = std::max(32, std::min(static_cast<int32_t>(maxTokens), 180));
        ctx_params.n_ctx = static_cast<uint32_t>(std::min(1200, needed + generation_limit + 8));
        ctx_params.n_batch = static_cast<uint32_t>(needed);
        ctx_params.n_threads = 3;
        ctx_params.n_threads_batch = 3;
        ctx = llama_init_from_model(model, ctx_params);
        if (!ctx) { output = "ERROR: Not enough memory to start Qwen on this device."; break; }

        batch = llama_batch_init(needed, 0, 1);
        batch.n_tokens = needed;
        for (int32_t i = 0; i < needed; ++i) {
            batch.token[i] = tokens[static_cast<size_t>(i)];
            batch.pos[i] = i;
            batch.n_seq_id[i] = 1;
            batch.seq_id[i][0] = 0;
            batch.logits[i] = (i == needed - 1);
        }
        if (llama_decode(ctx, batch) != 0) { output = "ERROR: Qwen prompt evaluation failed."; break; }

        auto sampler_params = llama_sampler_chain_default_params();
        sampler = llama_sampler_chain_init(sampler_params);
        llama_sampler_chain_add(sampler, llama_sampler_init_temp(0.65f));
        llama_sampler_chain_add(sampler, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));
        output.reserve(4096);
        for (int32_t i = 0; i < generation_limit; ++i) {
            const llama_token token = llama_sampler_sample(sampler, ctx, -1);
            if (llama_vocab_is_eog(vocab, token)) break;
            char piece[256];
            const int32_t count = llama_token_to_piece(vocab, token, piece, sizeof(piece), 0, false);
            if (count < 0) continue;
            output.append(piece, static_cast<size_t>(count));
            batch.n_tokens = 1;
            batch.token[0] = token;
            batch.pos[0] = needed + i;
            batch.n_seq_id[0] = 1;
            batch.seq_id[0][0] = 0;
            batch.logits[0] = true;
            if (llama_decode(ctx, batch) != 0) break;
        }
        if (output.empty()) output = "ERROR: Qwen returned an empty scene plan.";
    } while (false);

    if (sampler) llama_sampler_free(sampler);
    if (batch.token) llama_batch_free(batch);
    if (ctx) llama_free(ctx);
    if (model) llama_model_free(model);
    llama_backend_free();
    env->ReleaseStringUTFChars(modelPath, model_path);
    env->ReleaseStringUTFChars(inputPrompt, user_prompt);
    return env->NewStringUTF(output.c_str());
}
