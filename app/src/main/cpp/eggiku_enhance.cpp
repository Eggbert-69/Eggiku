// Eggiku AI enhance: the bridge between the app and Real-CUGAN (ncnn).
// Pages come in as RGBA bitmaps and leave at twice the size. A "tone guard" then blends busy,
// fine-patterned areas (screentones) back toward a plain enlargement of the original, so dot
// patterns stay true to the scan while line art and lettering keep the AI's sharper result.

#include <jni.h>
#include <android/bitmap.h>
#include <android/log.h>

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <mutex>
#include <string>
#include <vector>

#include "gpu.h"
#include "realcugan.h"

#define LOG_TAG "EggikuEnhance"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

std::mutex g_gpu_lock;
bool g_gpu_ready = false;
int g_gpu_count = 0;

void ensure_gpu() {
    std::lock_guard<std::mutex> lock(g_gpu_lock);
    if (g_gpu_ready) return;
    ncnn::create_gpu_instance();
    g_gpu_count = ncnn::get_gpu_count();
    g_gpu_ready = true;
}

int pick_tilesize(int gpuid) {
    if (gpuid < 0) return 200;
    uint32_t heap = ncnn::get_gpu_device(gpuid)->get_heap_budget();
    if (heap > 1300) return 400;
    if (heap > 800) return 300;
    if (heap > 400) return 200;
    if (heap > 200) return 100;
    return 32;
}

struct Engine {
    RealCUGAN* net = nullptr;
    bool gpu = false;
};

std::string to_string(JNIEnv* env, jstring s) {
    const char* chars = env->GetStringUTFChars(s, nullptr);
    std::string out(chars ? chars : "");
    if (chars) env->ReleaseStringUTFChars(s, chars);
    return out;
}

inline float smoothstep(float a, float b, float x) {
    float t = std::min(1.f, std::max(0.f, (x - a) / (b - a)));
    return t * t * (3.f - 2.f * t);
}

// How "screentone-like" each source pixel's surroundings are, from 0 (lines, flat areas) to 1
// (fine dots or hatching everywhere around it)
std::vector<float> tone_map(const uint8_t* rgba, int w, int h) {
    std::vector<int> luma(w * h);
    for (int i = 0; i < w * h; i++) {
        const uint8_t* p = rgba + i * 4;
        luma[i] = (p[0] * 77 + p[1] * 150 + p[2] * 29) >> 8;
    }
    // 1 where the pixel differs sharply from its neighbours
    std::vector<int> sat((w + 1) * (h + 1), 0);
    for (int y = 0; y < h; y++) {
        int row = 0;
        for (int x = 0; x < w; x++) {
            int c = luma[y * w + x];
            int n = luma[std::max(0, y - 1) * w + x];
            int s = luma[std::min(h - 1, y + 1) * w + x];
            int e = luma[y * w + std::min(w - 1, x + 1)];
            int o = luma[y * w + std::max(0, x - 1)];
            int lap = std::abs(4 * c - n - s - e - o);
            row += lap > 60 ? 1 : 0;
            sat[(y + 1) * (w + 1) + (x + 1)] = sat[y * (w + 1) + (x + 1)] + row;
        }
    }
    const int r = 3; // 7x7 window
    std::vector<float> tone(w * h);
    for (int y = 0; y < h; y++) {
        int y0 = std::max(0, y - r), y1 = std::min(h, y + r + 1);
        for (int x = 0; x < w; x++) {
            int x0 = std::max(0, x - r), x1 = std::min(w, x + r + 1);
            int count = sat[y1 * (w + 1) + x1] - sat[y0 * (w + 1) + x1] - sat[y1 * (w + 1) + x0] + sat[y0 * (w + 1) + x0];
            float density = (float)count / (float)((x1 - x0) * (y1 - y0));
            // Line art fills a fraction of the window; tones fill most of it
            tone[y * w + x] = smoothstep(0.38f, 0.62f, density);
        }
    }
    return tone;
}

inline float sample(const uint8_t* rgba, int w, int h, float fx, float fy, int ch) {
    fx = std::min((float)(w - 1), std::max(0.f, fx));
    fy = std::min((float)(h - 1), std::max(0.f, fy));
    int x0 = (int)fx, y0 = (int)fy;
    int x1 = std::min(w - 1, x0 + 1), y1 = std::min(h - 1, y0 + 1);
    float ax = fx - x0, ay = fy - y0;
    float a = rgba[(y0 * w + x0) * 4 + ch], b = rgba[(y0 * w + x1) * 4 + ch];
    float c = rgba[(y1 * w + x0) * 4 + ch], d = rgba[(y1 * w + x1) * 4 + ch];
    return (a * (1 - ax) + b * ax) * (1 - ay) + (c * (1 - ax) + d * ax) * ay;
}

} // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_eu_kanade_tachiyomi_ui_reader_eggiku_EggikuEnhanceNative_hasGpu(JNIEnv*, jobject) {
    ensure_gpu();
    return g_gpu_count > 0 ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jlong JNICALL
Java_eu_kanade_tachiyomi_ui_reader_eggiku_EggikuEnhanceNative_create(
    JNIEnv* env, jobject, jstring param, jstring model, jboolean useGpu, jint threads) {
    ensure_gpu();
    int gpuid = (useGpu && g_gpu_count > 0) ? ncnn::get_default_gpu_index() : -1;
    auto* engine = new Engine();
    engine->gpu = gpuid >= 0;
    engine->net = new RealCUGAN(gpuid, false, gpuid >= 0 ? 1 : std::max(1, (int)threads));
    engine->net->noise = -1; // conservative
    engine->net->scale = 2;
    engine->net->prepadding = 18;
    engine->net->syncgap = 3;
    engine->net->tilesize = pick_tilesize(gpuid);
    int ret = engine->net->load(to_string(env, param), to_string(env, model));
    if (ret != 0) {
        LOGE("Couldn't load the model (%d)", ret);
        delete engine->net;
        delete engine;
        return 0;
    }
    return reinterpret_cast<jlong>(engine);
}

JNIEXPORT jboolean JNICALL
Java_eu_kanade_tachiyomi_ui_reader_eggiku_EggikuEnhanceNative_usesGpu(JNIEnv*, jobject, jlong handle) {
    auto* engine = reinterpret_cast<Engine*>(handle);
    return engine && engine->gpu ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_eu_kanade_tachiyomi_ui_reader_eggiku_EggikuEnhanceNative_process(
    JNIEnv* env, jobject, jlong handle, jobject input, jobject output, jfloat toneGuard) {
    auto* engine = reinterpret_cast<Engine*>(handle);
    if (!engine) return -1;

    AndroidBitmapInfo inInfo, outInfo;
    if (AndroidBitmap_getInfo(env, input, &inInfo) < 0 || AndroidBitmap_getInfo(env, output, &outInfo) < 0) return -2;
    if (inInfo.format != ANDROID_BITMAP_FORMAT_RGBA_8888 || outInfo.format != ANDROID_BITMAP_FORMAT_RGBA_8888) return -3;
    const int w = (int)inInfo.width, h = (int)inInfo.height;
    if ((int)outInfo.width != w * 2 || (int)outInfo.height != h * 2) return -4;

    // Copy the page into a tightly packed buffer
    std::vector<uint8_t> src((size_t)w * h * 4);
    {
        void* pixels = nullptr;
        if (AndroidBitmap_lockPixels(env, input, &pixels) < 0) return -5;
        for (int y = 0; y < h; y++) {
            memcpy(src.data() + (size_t)y * w * 4, (uint8_t*)pixels + (size_t)y * inInfo.stride, (size_t)w * 4);
        }
        AndroidBitmap_unlockPixels(env, input);
    }

    ncnn::Mat in(w, h, (void*)src.data(), (size_t)4, 4);
    ncnn::Mat out(w * 2, h * 2, (size_t)4, 4);
    int ret = engine->net->process(in, out);
    if (ret != 0) return -6;

    std::vector<float> tone;
    if (toneGuard > 0.f) tone = tone_map(src.data(), w, h);

    void* pixels = nullptr;
    if (AndroidBitmap_lockPixels(env, output, &pixels) < 0) return -7;
    const uint8_t* ai = (const uint8_t*)out.data;
    const int ow = w * 2, oh = h * 2;
    for (int y = 0; y < oh; y++) {
        uint8_t* dst = (uint8_t*)pixels + (size_t)y * outInfo.stride;
        const uint8_t* row = ai + (size_t)y * ow * 4;
        for (int x = 0; x < ow; x++) {
            float mix = tone.empty() ? 0.f : tone[(y / 2) * w + (x / 2)] * toneGuard;
            if (mix <= 0.001f) {
                dst[x * 4 + 0] = row[x * 4 + 0];
                dst[x * 4 + 1] = row[x * 4 + 1];
                dst[x * 4 + 2] = row[x * 4 + 2];
            } else {
                float fx = (x + 0.5f) / 2.f - 0.5f, fy = (y + 0.5f) / 2.f - 0.5f;
                for (int ch = 0; ch < 3; ch++) {
                    float plain = sample(src.data(), w, h, fx, fy, ch);
                    float v = row[x * 4 + ch] * (1.f - mix) + plain * mix;
                    dst[x * 4 + ch] = (uint8_t)std::min(255.f, std::max(0.f, v + 0.5f));
                }
            }
            dst[x * 4 + 3] = 255;
        }
    }
    AndroidBitmap_unlockPixels(env, output);
    return 0;
}

JNIEXPORT void JNICALL
Java_eu_kanade_tachiyomi_ui_reader_eggiku_EggikuEnhanceNative_destroy(JNIEnv*, jobject, jlong handle) {
    auto* engine = reinterpret_cast<Engine*>(handle);
    if (!engine) return;
    delete engine->net;
    delete engine;
}

} // extern "C"
