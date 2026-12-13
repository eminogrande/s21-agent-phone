// Standalone CPU comparison, never linked into the app. Prompts are local synthetic
// fixtures, not commands. This process has no tools and never interprets its output.
#include "llama-cpp.h"
#include "mtmd-helper.h"
#include "nlohmann/json.hpp"
#include <algorithm>
#include <chrono>
#include <fstream>
#include <iostream>
#include <memory>
#include <stdexcept>
#include <sys/resource.h>
#include <vector>

using Clock = std::chrono::steady_clock;
using Json = nlohmann::json;
constexpr int context = 4096, batch_size = 128, limit = 96;

static double ms(Clock::time_point since) {
    return std::chrono::duration<double, std::milli>(Clock::now() - since).count();
}

static Json run(llama_model * model, const std::string & prompt, mtmd_context * vision,
                const mtmd_bitmap * image) {
    const auto start = Clock::now();
    const auto vocab = llama_model_get_vocab(model);
    auto cp = llama_context_default_params();
    cp.n_ctx = context;
    cp.n_batch = cp.n_ubatch = batch_size;
    cp.n_threads = 3;
    cp.n_threads_batch = 4;
    llama_context_ptr ctx(llama_init_from_model(model, cp));
    if (!ctx) throw std::runtime_error("context initialization failed");
    llama_batch_ext_ptr batch(llama_batch_ext_init(ctx.get()));
    llama_sampler_ptr sampler(llama_sampler_chain_init(llama_sampler_chain_default_params()));
    if (!batch || !sampler) throw std::runtime_error("allocation failed");
    llama_sampler_chain_add(sampler.get(), llama_sampler_init_greedy());

    llama_pos pos = 0;
    auto feed = [&](const llama_token * ids, int count) {
        for (int i = 0; i < count;) {
            llama_batch_ext_clear(batch.get());
            int last = -1;
            const int end = std::min(count, i + batch_size);
            for (; i < end; ++i, ++pos) {
                last = llama_batch_ext_add_token(batch.get(), 0, ids[i]);
                if (last < 0 || !llama_batch_ext_set_pos(batch.get(), last, &pos))
                    throw std::runtime_error("invalid token batch");
            }
            if ((i == count && !llama_batch_ext_set_output_logits(batch.get(), last, true)) ||
                    llama_process(ctx.get(), LLAMA_PROCESS_TYPE_DECODE, batch.get()))
                throw std::runtime_error("decode failed");
        }
    };
    if (vision) {
        const std::string marker = mtmd_default_marker();
        const auto at = prompt.find(marker);
        if (at == std::string::npos || prompt.find(marker, at + marker.size()) != std::string::npos)
            throw std::runtime_error("expected exactly one image marker");
        mtmd_input_text input = {prompt.c_str(), prompt.size(), false, true};
        std::unique_ptr<mtmd_input_chunks, decltype(&mtmd_input_chunks_free)> chunks(
                mtmd_input_chunks_init(), mtmd_input_chunks_free);
        if (!chunks || mtmd_tokenize(vision, chunks.get(), &input, &image, 1) ||
                mtmd_helper_get_n_pos(chunks.get()) > context - limit ||
                mtmd_helper_eval_chunks(vision, ctx.get(), chunks.get(), 0, 0, batch_size, true, &pos))
            throw std::runtime_error("image prefill failed");
    } else {
        std::vector<llama_token> tokens(context);
        int n = llama_tokenize(vocab, prompt.data(), prompt.size(), tokens.data(), context, false, true);
        if (n <= 0 || n > context - limit) throw std::runtime_error("invalid prompt length");
        feed(tokens.data(), n);
    }
    const int input_tokens = pos;
    std::string text;
    double first = 0, last = 0;
    int generated = 0;
    while (generated < limit) {
        llama_token id = llama_sampler_sample(sampler.get(), ctx.get(), -1);
        if (id == LLAMA_TOKEN_NULL) throw std::runtime_error("sampling failed");
        if (llama_vocab_is_eog(vocab, id)) break;
        last = ms(start);
        if (++generated == 1) first = last;
        char piece[4096];
        int n = llama_token_to_piece(vocab, id, piece, sizeof(piece), 0, true);
        if (n < 0) throw std::runtime_error("invalid piece");
        text.append(piece, n);
        if (generated < limit) feed(&id, 1);
    }
    double total = ms(start);
    struct rusage usage{};
    getrusage(RUSAGE_SELF, &usage);
    return {{"prompt_tokens", input_tokens}, {"tokens", generated}, {"first_ms", first},
            {"total_ms", total}, {"decode_ms", last - first}, {"peak_kib", usage.ru_maxrss},
            {"stop", generated == limit ? "limit" : "eog"}, {"text", text}};
}

int main(int argc, char ** argv) try {
    if (argc < 3) throw std::runtime_error("usage: phone_bench MODEL [--vision PROJECTOR IMAGE] PROMPT...");
    llama_log_set([](ggml_log_level level, const char * msg, void *) {
        if (level == GGML_LOG_LEVEL_ERROR) std::cerr << msg;
    }, nullptr);
    llama_backend_init();
    const auto start = Clock::now();
    auto mp = llama_model_default_params();
    mp.n_gpu_layers = 0;
    llama_model_ptr model(llama_model_load_from_file(argv[1], mp));
    if (!model) throw std::runtime_error("model load failed");
    std::unique_ptr<mtmd_context, decltype(&mtmd_free)> vision(nullptr, mtmd_free);
    std::unique_ptr<mtmd_bitmap, decltype(&mtmd_bitmap_free)> image(nullptr, mtmd_bitmap_free);
    int arg = 2;
    if (std::string(argv[arg]) == "--vision") {
        if (argc < 6) throw std::runtime_error("missing projector, image or prompt");
        auto vp = mtmd_context_params_default();
        vp.n_threads = 4;
        vp.use_gpu = vp.warmup = vp.print_timings = false;
        vision.reset(mtmd_init_from_file(argv[3], model.get(), vp));
        if (!vision || !mtmd_support_vision(vision.get())) throw std::runtime_error("no vision projector");
        auto decoded = mtmd_helper_bitmap_init_from_file(vision.get(), argv[4], false, mtmd_helper_init_opt_default());
        image.reset(decoded.bitmap);
        if (decoded.video_ctx) mtmd_helper_video_free(decoded.video_ctx);
        if (!image || decoded.video_ctx) throw std::runtime_error("expected a still image");
        arg = 5;
    }
    const double load = ms(start);
    for (; arg < argc; ++arg) {
        std::ifstream file(argv[arg], std::ios::binary | std::ios::ate);
        if (!file || file.tellg() <= 0 || file.tellg() > 32768) throw std::runtime_error("invalid fixture");
        std::string prompt(file.tellg(), '\0');
        file.seekg(0);
        if (!file.read(&prompt[0], prompt.size())) throw std::runtime_error("short read");
        Json row = run(model.get(), prompt, vision.get(), image.get());
        row["load_ms"] = load;
        std::cout << row.dump(-1, ' ', false, Json::error_handler_t::replace) << std::endl;
    }
    return 0;
} catch (const std::exception & e) {
    std::cerr << e.what() << '\n';
    return 1;
}
