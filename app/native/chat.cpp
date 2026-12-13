#include <jni.h>
#include "llama-cpp.h"
#include <algorithm>
#include <chrono>
#include <stdexcept>
#include <string>
#include <vector>

namespace {

// Longest prefix that does not end inside a UTF-8 sequence.
size_t utf8_prefix(const std::string &text) {
    const size_t size = text.size();
    if (size == 0) return 0;
    size_t start = size - 1;
    size_t back = 0;
    while (start > 0 && back < 3 &&
           (static_cast<unsigned char>(text[start]) & 0xC0) == 0x80) {
        --start;
        ++back;
    }
    const unsigned char lead = static_cast<unsigned char>(text[start]);
    if ((lead & 0xC0) == 0x80 || lead >= 0xF8) return start;
    size_t width = 1;
    if ((lead & 0xE0) == 0xC0) width = 2;
    else if ((lead & 0xF0) == 0xE0) width = 3;
    else if ((lead & 0xF8) == 0xF0) width = 4;
    return back + 1 == width ? size : start;
}

llama_model_ptr load_model(JNIEnv *env, jstring path, bool vocabOnly) {
    static const bool initialized = [] {
        llama_log_set([](ggml_log_level, const char *, void *) {}, nullptr);
        llama_backend_init();
        return true;
    }();
    (void) initialized;
    auto mp = llama_model_default_params();
    mp.n_gpu_layers = 0;
    mp.vocab_only = vocabOnly;
    const char *file = env->GetStringUTFChars(path, nullptr);
    if (!file) return nullptr;
    llama_model_ptr model(llama_model_load_from_file(file, mp));
    env->ReleaseStringUTFChars(path, file);
    return model;
}

// Push one cumulative snapshot to the optional Java preview. A pending JNI
// exception is left in place for the caller.
bool emit_snapshot(JNIEnv *env, jobject preview, jmethodID update,
                   const std::string &text, size_t &sent, int prompt, int produced, double rate) {
    if (!preview) return true;
    if (env->ExceptionCheck()) return false;
    const size_t size = utf8_prefix(text);
    if (size <= sent) return true;
    jbyteArray snapshot = env->NewByteArray(static_cast<jsize>(size));
    if (!snapshot) return false;
    env->SetByteArrayRegion(snapshot, 0, static_cast<jsize>(size),
                            reinterpret_cast<const jbyte *>(text.data()));
    if (!env->ExceptionCheck()) env->CallVoidMethod(preview, update, snapshot, prompt, produced, rate);
    env->DeleteLocalRef(snapshot);
    if (env->ExceptionCheck()) return false;
    sent = size;
    return true;
}

}  // namespace

// On demand: count message bodies separately, without prompt wrappers or model weights.
extern "C" JNIEXPORT jint JNICALL
Java_de_emin_agentphone_LocalModel_countChat(JNIEnv *env, jclass, jstring path, jobjectArray rows) {
    try {
        auto model = load_model(env, path, true);
        if (!model) return -1;
        const auto *vocab = llama_model_get_vocab(model.get());
        const int size = env->GetArrayLength(rows);
        int total = 0;
        for (int i = 0; i < size; ++i) {
            auto row = static_cast<jbyteArray>(env->GetObjectArrayElement(rows, i));
            if (!row) return -1;
            std::string text(env->GetArrayLength(row), '\0');
            env->GetByteArrayRegion(row, 0, text.size(), reinterpret_cast<jbyte *>(text.data()));
            env->DeleteLocalRef(row);
            if (env->ExceptionCheck()) return -1;
            // With a zero-capacity output llama_tokenize returns minus the required count.
            int count = llama_tokenize(vocab, text.data(), text.size(), nullptr, 0, false, false);
            if (count > 0 || count == INT32_MIN) return -1;
            total -= count;
        }
        return total;
    } catch (const std::exception &) {
        return -1;
    }
}

// Only the lightweight backend registry lives across requests. Model pages,
// attention state, sampler and CPU workers are released on every exit.
extern "C" JNIEXPORT jbyteArray JNICALL
Java_de_emin_agentphone_LocalModel_generate(JNIEnv *env, jclass cls, jstring path,
                                            jbyteArray input, jint limit,
                                            jobject preview) {
    try {
        const int bytes = env->GetArrayLength(input);
        if (bytes < 1) return nullptr;
        if (bytes > 32768) {
            env->ThrowNew(env->FindClass("java/lang/IllegalArgumentException"), "Prompt too long");
            return nullptr;
        }
        if (limit < 1 || limit > 1024) return nullptr;
        auto cancelled = env->GetStaticMethodID(cls, "cancelled", "()Z");
        if (!cancelled || env->CallStaticBooleanMethod(cls, cancelled)) return nullptr;
        jmethodID update = nullptr;
        if (preview) {
            jclass previewClass = env->GetObjectClass(preview);
            if (!previewClass) return nullptr;
            update = env->GetMethodID(previewClass, "update", "([BIID)V");
            env->DeleteLocalRef(previewClass);
            if (!update) return nullptr;
        }
        auto model = load_model(env, path, false);
        if (!model) return nullptr;
        const auto *vocab = llama_model_get_vocab(model.get());
        std::string text(bytes, '\0');
        env->GetByteArrayRegion(input, 0, bytes, reinterpret_cast<jbyte *>(text.data()));
        if (env->ExceptionCheck()) return nullptr;
        std::vector<llama_token> tokens(8192 - limit);
        const int count = llama_tokenize(vocab, text.data(), bytes, tokens.data(), tokens.size(), false, true);
        if (count < 1) {
            env->ThrowNew(env->FindClass("java/lang/IllegalArgumentException"), "Context too long");
            return nullptr;
        }
        if (preview) {
            env->CallVoidMethod(preview, update, nullptr, count, 0, 0.0);
            if (env->ExceptionCheck()) return nullptr;
        }
        auto cp = llama_context_default_params();
        cp.n_ctx = count + limit;
        cp.n_batch = cp.n_ubatch = 128;
        cp.n_threads = 3;
        cp.n_threads_batch = 4;
        llama_context_ptr ctx(llama_init_from_model(model.get(), cp));
        if (!ctx) return nullptr;
        llama_batch_ext_ptr batch(llama_batch_ext_init(ctx.get()));
        llama_sampler_ptr sampler(llama_sampler_chain_init(llama_sampler_chain_default_params()));
        if (!batch || !sampler) return nullptr;
        llama_sampler_chain_add(sampler.get(), llama_sampler_init_penalties(
                llama_vocab_n_tokens(vocab), 64, 1.05f, 0, 0));
        llama_sampler_chain_add(sampler.get(), llama_sampler_init_greedy());
        std::string response;
        size_t sent = 0;
        int fresh = 0;
        bool finished = false;
        int produced = 0;
        double rate = 0;
        auto last = std::chrono::steady_clock::now(), first = last;
        llama_token next = LLAMA_TOKEN_NULL;
        for (int pos = 0; pos < count + limit - 1;) {
            if (env->CallStaticBooleanMethod(cls, cancelled)) return nullptr;
            llama_batch_ext_clear(batch.get());
            int end = pos < count ? std::min(pos + 128, count) : pos + 1;
            int idx = -1;
            for (; pos < end; ++pos) {
                idx = llama_batch_ext_add_token(batch.get(), 0, pos < count ? tokens[pos] : next);
                if (idx < 0 || !llama_batch_ext_set_pos(batch.get(), idx, &pos)) return nullptr;
            }
            if (!llama_batch_ext_set_output_logits(batch.get(), idx, true) ||
                llama_process(ctx.get(), LLAMA_PROCESS_TYPE_DECODE, batch.get())) return nullptr;
            if (pos < count) continue;
            next = llama_sampler_sample(sampler.get(), ctx.get(), -1);
            if (next == LLAMA_TOKEN_NULL) return nullptr;
            if (llama_vocab_is_eog(vocab, next)) {
                finished = true;
                break;
            }
            char piece[512];
            int n = llama_token_to_piece(vocab, next, piece, sizeof(piece), 0, false);
            if (n < 0) return nullptr;
            response.append(piece, n);
            auto now = std::chrono::steady_clock::now();
            if (++produced == 1) first = now;
            double seconds = std::chrono::duration<double>(now - first).count();
            if (seconds > 0) rate = (produced - 1) / seconds;
            ++fresh;
            if (sent == 0 || fresh >= 4 || now - last >= std::chrono::milliseconds(120)) {
                if (!emit_snapshot(env, preview, update, response, sent, count, produced, rate)) return nullptr;
                fresh = 0;
                last = now;
            }
        }
        response.resize(utf8_prefix(response));
        if (!finished) {
            response.append("\n\n[Reply limit reached. Type “continue” for more.]");
        }
        if (!emit_snapshot(env, preview, update, response, sent, count, produced, rate)) return nullptr;
        auto result = env->NewByteArray(response.size());
        if (result) env->SetByteArrayRegion(result, 0, response.size(),
                                             reinterpret_cast<const jbyte *>(response.data()));
        return result;
    } catch (const std::exception &) {
        return nullptr;
    }
}
