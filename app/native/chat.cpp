#include <jni.h>
#include "llama-cpp.h"
#include "mtmd.h"
#include "mtmd-helper.h"
#include <algorithm>
#include <chrono>
#include <memory>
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
        mtmd_helper_log_set([](ggml_log_level, const char *, void *) {}, nullptr);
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

jmethodID preview_method(JNIEnv *env, jobject preview) {
    if (!preview) return nullptr;
    jclass type = env->GetObjectClass(preview);
    if (!type) return nullptr;
    auto update = env->GetMethodID(type, "update", "([BIID)V");
    env->DeleteLocalRef(type);
    return update;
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

jbyteArray invalid(JNIEnv *env, const char *message) {
    jclass type = env->FindClass("java/lang/IllegalArgumentException");
    if (type) {
        env->ThrowNew(type, message);
        env->DeleteLocalRef(type);
    }
    return nullptr;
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
        const auto update = preview_method(env, preview);
        if (preview && !update) return nullptr;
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

// On demand: transcribe 16 kHz mono PCM16 with the audio projector. Returns
// null on cancellation or failure, never a partial transcript.
extern "C" JNIEXPORT jbyteArray JNICALL
Java_de_emin_agentphone_LocalModel_transcribe(JNIEnv *env, jclass cls, jstring model_path,
                                              jstring projector_path, jshortArray pcm, jobject preview) {
    try {
        if (!model_path || !projector_path) return nullptr;
        const auto update = preview_method(env, preview);
        if (preview && !update) return nullptr;
        const jsize samples = pcm ? env->GetArrayLength(pcm) : 0;
        if (samples < 1) {
            env->ThrowNew(env->FindClass("java/lang/IllegalArgumentException"), "No audio");
            return nullptr;
        }
        if (samples > 60 * 16000) {
            env->ThrowNew(env->FindClass("java/lang/IllegalArgumentException"), "Audio too long");
            return nullptr;
        }
        auto cancelled = env->GetStaticMethodID(cls, "cancelled", "()Z");
        if (!cancelled || env->CallStaticBooleanMethod(cls, cancelled)) return nullptr;
        auto model = load_model(env, model_path, false);
        if (!model) return nullptr;
        auto cp = llama_context_default_params();
        cp.n_ctx = 4096;
        cp.n_batch = cp.n_ubatch = 512;
        cp.n_threads = 3;
        cp.n_threads_batch = 4;
        llama_context_ptr ctx(llama_init_from_model(model.get(), cp));
        if (!ctx) return nullptr;
        auto tp = mtmd_context_params_default();
        tp.use_gpu = false;
        tp.n_threads = 4;
        tp.print_timings = false;
        tp.warmup = false;
        const char * file = env->GetStringUTFChars(projector_path, nullptr);
        if (!file) return nullptr;
        std::unique_ptr<mtmd_context, decltype(&mtmd_free)> mctx(
                mtmd_init_from_file(file, model.get(), tp), mtmd_free);
        env->ReleaseStringUTFChars(projector_path, file);
        if (!mctx || !mtmd_support_audio(mctx.get()) ||
            mtmd_get_audio_sample_rate(mctx.get()) != 16000) return nullptr;
        std::vector<jshort> short_pcm(samples);
        env->GetShortArrayRegion(pcm, 0, samples, short_pcm.data());
        if (env->ExceptionCheck()) return nullptr;
        std::vector<float> audio(samples);
        for (jsize i = 0; i < samples; ++i) audio[i] = short_pcm[i] / 32768.0f;
        std::unique_ptr<mtmd_bitmap, decltype(&mtmd_bitmap_free)> bitmap(
                mtmd_bitmap_init_from_audio(audio.size(), audio.data()), mtmd_bitmap_free);
        if (!bitmap) return nullptr;
        // LFM3 chat template: system "Perform ASR." plus one audio-only user turn.
        std::string prompt = "<|startoftext|><|im_start|>system\nPerform ASR.<|im_end|>\n"
                             "<|im_start|>user\n";
        prompt += mtmd_default_marker();
        prompt += "<|im_end|>\n<|im_start|>assistant\n";
        mtmd_input_text input = {prompt.c_str(), prompt.size(), false, true};
        std::unique_ptr<mtmd_input_chunks, decltype(&mtmd_input_chunks_free)> chunks(
                mtmd_input_chunks_init(), mtmd_input_chunks_free);
        if (!chunks) return nullptr;
        const mtmd_bitmap * bitmaps[1] = {bitmap.get()};
        if (mtmd_tokenize(mctx.get(), chunks.get(), &input, bitmaps, 1) != 0) return nullptr;
        llama_pos past = 0;
        if (mtmd_helper_eval_chunks(mctx.get(), ctx.get(), chunks.get(), 0, 0, cp.n_batch,
                                    true, &past) != 0) return nullptr;
        if (env->CallStaticBooleanMethod(cls, cancelled)) return nullptr;
        const auto *vocab = llama_model_get_vocab(model.get());
        llama_sampler_ptr sampler(llama_sampler_chain_init(llama_sampler_chain_default_params()));
        llama_batch_ext_ptr batch(llama_batch_ext_init(ctx.get()));
        if (!sampler || !batch) return nullptr;
        llama_sampler_chain_add(sampler.get(), llama_sampler_init_greedy());
        std::string response;
        bool finished = false;
        size_t sent = 0;
        for (int produced = 0; produced < 512; ++produced) {
            if (env->CallStaticBooleanMethod(cls, cancelled)) return nullptr;
            const llama_token next = llama_sampler_sample(sampler.get(), ctx.get(), -1);
            if (next == LLAMA_TOKEN_NULL) return nullptr;
            if (llama_vocab_is_eog(vocab, next)) {
                finished = true;
                break;
            }
            char piece[512];
            const int n = llama_token_to_piece(vocab, next, piece, sizeof(piece), 0, false);
            if (n < 0) return nullptr;
            response.append(piece, n);
            if (!emit_snapshot(env, preview, update, response, sent, 0, produced + 1, 0)) return nullptr;
            if (past >= 4096) return nullptr;
            llama_batch_ext_clear(batch.get());
            int pos = static_cast<int>(past++);
            int idx = llama_batch_ext_add_token(batch.get(), 0, next);
            if (idx < 0 || !llama_batch_ext_set_pos(batch.get(), idx, &pos) ||
                !llama_batch_ext_set_output_logits(batch.get(), idx, true) ||
                llama_process(ctx.get(), LLAMA_PROCESS_TYPE_DECODE, batch.get())) return nullptr;
        }
        if (!finished || utf8_prefix(response) != response.size()) return nullptr;
        auto result = env->NewByteArray(response.size());
        if (result) env->SetByteArrayRegion(result, 0, response.size(),
                                           reinterpret_cast<const jbyte *>(response.data()));
        return result;
    } catch (const std::exception &) {
        return nullptr;
    }
}

// On demand: answer with one still image and the matching LFM3-VL projector.
// The Java prompt is already formatted and contains exactly one image marker.
extern "C" JNIEXPORT jbyteArray JNICALL
Java_de_emin_agentphone_LocalModel_see(JNIEnv *env, jclass cls, jstring model_path,
                                       jstring projector_path, jintArray argb, jint width,
                                       jint height, jbyteArray input, jobject preview) {
    try {
        constexpr int context = 4096, batch_size = 128, limit = 512;
        if (!model_path || !projector_path || !argb || !input) return nullptr;
        auto cancelled = env->GetStaticMethodID(cls, "cancelled", "()Z");
        if (!cancelled || env->CallStaticBooleanMethod(cls, cancelled)) return nullptr;
        const auto update = preview_method(env, preview);
        if (preview && !update) return nullptr;
        const jsize bytes = env->GetArrayLength(input);
        if (bytes < 1) return nullptr;
        if (bytes > 32768) return invalid(env, "Prompt too long");
        if (width < 1 || height < 1 || width > 1024 || height > 1024 ||
            static_cast<long long>(width) * height > 1048576)
            return invalid(env, "Invalid image size");
        const jsize count = width * height;
        if (env->GetArrayLength(argb) != count) return invalid(env, "Invalid image pixels");
        std::string prompt(bytes, '\0');
        env->GetByteArrayRegion(input, 0, bytes, reinterpret_cast<jbyte *>(prompt.data()));
        if (env->ExceptionCheck()) return nullptr;
        const char *default_marker = mtmd_default_marker();
        if (!default_marker || !*default_marker) return nullptr;
        const std::string marker(default_marker);
        const auto at = prompt.find(marker);
        if (at == std::string::npos ||
            prompt.find(marker, at + marker.size()) != std::string::npos)
            return invalid(env, "Expected exactly one image marker");
        if (env->CallStaticBooleanMethod(cls, cancelled)) return nullptr;
        std::unique_ptr<mtmd_bitmap, decltype(&mtmd_bitmap_free)> image(nullptr, mtmd_bitmap_free);
        {
            std::vector<jint> source(static_cast<size_t>(count));
            env->GetIntArrayRegion(argb, 0, count, source.data());
            if (env->ExceptionCheck()) return nullptr;
            std::vector<unsigned char> rgb(static_cast<size_t>(count) * 3);
            auto blend = [](unsigned channel, unsigned alpha) {
                return static_cast<unsigned char>(
                        (channel * alpha + 255u * (255u - alpha) + 127u) / 255u);
            };
            for (jsize i = 0; i < count; ++i) {
                const unsigned pixel = static_cast<unsigned>(source[i]);
                const unsigned alpha = pixel >> 24;
                const size_t out = static_cast<size_t>(i) * 3;
                rgb[out] = blend((pixel >> 16) & 0xFFu, alpha);
                rgb[out + 1] = blend((pixel >> 8) & 0xFFu, alpha);
                rgb[out + 2] = blend(pixel & 0xFFu, alpha);
            }
            image.reset(mtmd_bitmap_init(static_cast<unsigned>(width),
                                         static_cast<unsigned>(height), rgb.data()));
        }
        if (!image) return nullptr;
        if (env->CallStaticBooleanMethod(cls, cancelled)) return nullptr;
        auto model = load_model(env, model_path, false);
        if (!model) return nullptr;
        if (env->CallStaticBooleanMethod(cls, cancelled)) return nullptr;
        auto tp = mtmd_context_params_default();
        tp.use_gpu = false;
        tp.n_threads = 4;
        tp.print_timings = false;
        tp.warmup = false;
        const char *file = env->GetStringUTFChars(projector_path, nullptr);
        if (!file) return nullptr;
        std::unique_ptr<mtmd_context, decltype(&mtmd_free)> vision(
                mtmd_init_from_file(file, model.get(), tp), mtmd_free);
        env->ReleaseStringUTFChars(projector_path, file);
        if (!vision || !mtmd_support_vision(vision.get())) return nullptr;
        if (env->CallStaticBooleanMethod(cls, cancelled)) return nullptr;
        auto cp = llama_context_default_params();
        cp.n_ctx = context;
        cp.n_batch = cp.n_ubatch = batch_size;
        cp.n_threads = 3;
        cp.n_threads_batch = 4;
        llama_context_ptr ctx(llama_init_from_model(model.get(), cp));
        if (!ctx) return nullptr;
        if (env->CallStaticBooleanMethod(cls, cancelled)) return nullptr;
        mtmd_input_text text = {prompt.c_str(), prompt.size(), false, true};
        std::unique_ptr<mtmd_input_chunks, decltype(&mtmd_input_chunks_free)> chunks(
                mtmd_input_chunks_init(), mtmd_input_chunks_free);
        if (!chunks) return nullptr;
        const mtmd_bitmap * bitmaps[1] = {image.get()};
        if (mtmd_tokenize(vision.get(), chunks.get(), &text, bitmaps, 1) != 0) return nullptr;
        if (env->CallStaticBooleanMethod(cls, cancelled)) return nullptr;
        const size_t n_chunks = mtmd_input_chunks_size(chunks.get());
        const llama_pos n_pos = mtmd_helper_get_n_pos(chunks.get());
        if (n_chunks == 0 || n_pos < 1) return nullptr;
        if (n_pos > context - limit) return invalid(env, "Context too long");
        const mtmd_input_chunk * last = mtmd_input_chunks_get(chunks.get(), n_chunks - 1);
        if (!last || mtmd_input_chunk_get_type(last) != MTMD_INPUT_CHUNK_TYPE_TEXT) return nullptr;
        llama_pos past = 0;
        for (size_t i = 0; i < n_chunks; ++i) {
            if (env->CallStaticBooleanMethod(cls, cancelled)) return nullptr;
            const mtmd_input_chunk * chunk = mtmd_input_chunks_get(chunks.get(), i);
            if (!chunk || mtmd_helper_eval_chunk_single(vision.get(), ctx.get(), chunk, past, 0,
                                                        batch_size, i + 1 == n_chunks,
                                                        &past) != 0) return nullptr;
        }
        if (past != n_pos || past > context - limit) return nullptr;
        if (env->CallStaticBooleanMethod(cls, cancelled)) return nullptr;
        const int prompt_tokens = static_cast<int>(past);
        if (preview) {
            env->CallVoidMethod(preview, update, nullptr, prompt_tokens, 0, 0.0);
            if (env->ExceptionCheck()) return nullptr;
        }
        const auto *vocab = llama_model_get_vocab(model.get());
        llama_sampler_ptr sampler(llama_sampler_chain_init(llama_sampler_chain_default_params()));
        llama_batch_ext_ptr batch(llama_batch_ext_init(ctx.get()));
        if (!sampler || !batch) return nullptr;
        llama_sampler_chain_add(sampler.get(), llama_sampler_init_greedy());
        std::string response;
        size_t sent = 0;
        int produced = 0;
        double rate = 0;
        auto first = std::chrono::steady_clock::now();
        bool finished = false;
        while (produced < limit) {
            if (env->CallStaticBooleanMethod(cls, cancelled)) return nullptr;
            const llama_token next = llama_sampler_sample(sampler.get(), ctx.get(), -1);
            if (next == LLAMA_TOKEN_NULL) return nullptr;
            if (llama_vocab_is_eog(vocab, next)) {
                finished = true;
                break;
            }
            char piece[4096];
            const int n = llama_token_to_piece(vocab, next, piece, sizeof(piece), 0, true);
            if (n < 0) return nullptr;
            response.append(piece, n);
            const auto now = std::chrono::steady_clock::now();
            if (++produced == 1) first = now;
            const double seconds = std::chrono::duration<double>(now - first).count();
            if (seconds > 0) rate = (produced - 1) / seconds;
            if (!emit_snapshot(env, preview, update, response, sent, prompt_tokens, produced, rate))
                return nullptr;
            if (produced < limit) {
                if (past >= context) return nullptr;
                llama_batch_ext_clear(batch.get());
                llama_pos pos = past++;
                const int idx = llama_batch_ext_add_token(batch.get(), 0, next);
                if (idx < 0 || !llama_batch_ext_set_pos(batch.get(), idx, &pos) ||
                    !llama_batch_ext_set_output_logits(batch.get(), idx, true) ||
                    llama_process(ctx.get(), LLAMA_PROCESS_TYPE_DECODE, batch.get()) != 0)
                    return nullptr;
            }
        }
        if (!finished || utf8_prefix(response) != response.size()) return nullptr;
        if (!emit_snapshot(env, preview, update, response, sent, prompt_tokens, produced, rate))
            return nullptr;
        auto result = env->NewByteArray(static_cast<jsize>(response.size()));
        if (result) env->SetByteArrayRegion(result, 0, static_cast<jsize>(response.size()),
                                           reinterpret_cast<const jbyte *>(response.data()));
        return result;
    } catch (const std::exception &) {
        return nullptr;
    }
}
