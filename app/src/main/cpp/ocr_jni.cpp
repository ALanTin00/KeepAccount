#include <android/asset_manager_jni.h>
#include <android/bitmap.h>
#include <jni.h>

#include <algorithm>
#include <cmath>
#include <string>
#include <vector>

#include <opencv2/imgproc.hpp>

#include "ppocrv5.h"
#include "ppocrv5_dict.h"

namespace {

struct OcrSession {
    PPOCRv5 engine;
};

void throw_illegal_state(JNIEnv* env, const char* message) {
    jclass exception = env->FindClass("java/lang/IllegalStateException");
    if (exception != nullptr) {
        env->ThrowNew(exception, message);
    }
}

std::string object_text(const Object& object) {
    std::string text;
    for (const Character& character : object.text) {
        if (character.id < 0 || character.id >= character_dict_size) {
            continue;
        }
        text += character_dict[character.id];
    }
    return text;
}

}  // namespace

extern "C" JNIEXPORT jlong JNICALL
Java_com_example_keepaccount_ocr_PpOcrV5Native_nativeCreate(
    JNIEnv* env,
    jobject,
    jobject asset_manager,
    jint target_size
) {
    AAssetManager* manager = AAssetManager_fromJava(env, asset_manager);
    if (manager == nullptr) {
        throw_illegal_state(env, "Unable to access bundled OCR models");
        return 0;
    }

    auto* session = new OcrSession();
    const int load_result = session->engine.load(
        manager,
        "PP_OCRv5_mobile_det.ncnn.param",
        "PP_OCRv5_mobile_det.ncnn.bin",
        "PP_OCRv5_mobile_rec.ncnn.param",
        "PP_OCRv5_mobile_rec.ncnn.bin",
        true,
        false
    );
    if (load_result != 0) {
        delete session;
        throw_illegal_state(env, "Bundled PP-OCRv5 models could not be loaded");
        return 0;
    }
    session->engine.set_target_size(std::max(320, static_cast<int>(target_size)));
    return reinterpret_cast<jlong>(session);
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_example_keepaccount_ocr_PpOcrV5Native_nativeRecognize(
    JNIEnv* env,
    jobject,
    jlong handle,
    jobject bitmap
) {
    auto* session = reinterpret_cast<OcrSession*>(handle);
    if (session == nullptr || bitmap == nullptr) {
        throw_illegal_state(env, "OCR session or image is unavailable");
        return nullptr;
    }

    AndroidBitmapInfo info{};
    if (AndroidBitmap_getInfo(env, bitmap, &info) != ANDROID_BITMAP_RESULT_SUCCESS ||
        info.format != ANDROID_BITMAP_FORMAT_RGBA_8888) {
        throw_illegal_state(env, "OCR requires an RGBA_8888 bitmap");
        return nullptr;
    }

    void* pixels = nullptr;
    if (AndroidBitmap_lockPixels(env, bitmap, &pixels) != ANDROID_BITMAP_RESULT_SUCCESS) {
        throw_illegal_state(env, "Unable to read image pixels");
        return nullptr;
    }

    cv::Mat rgba(static_cast<int>(info.height), static_cast<int>(info.width), CV_8UC4, pixels, info.stride);
    cv::Mat rgb;
    cv::cvtColor(rgba, rgb, cv::COLOR_RGBA2RGB);
    AndroidBitmap_unlockPixels(env, bitmap);

    std::vector<Object> objects;
    if (session->engine.detect_and_recognize(rgb, objects) != 0) {
        throw_illegal_state(env, "PP-OCRv5 recognition failed");
        return nullptr;
    }

    std::stable_sort(objects.begin(), objects.end(), [](const Object& left, const Object& right) {
        const float line_height = std::max(10.0f, std::min(left.rrect.size.width, right.rrect.size.width) * 0.7f);
        if (std::fabs(left.rrect.center.y - right.rrect.center.y) > line_height) {
            return left.rrect.center.y < right.rrect.center.y;
        }
        return left.rrect.center.x < right.rrect.center.x;
    });

    std::string result;
    for (const Object& object : objects) {
        std::string line = object_text(object);
        if (line.empty()) {
            continue;
        }
        if (!result.empty()) {
            result += '\n';
        }
        result += line;
    }
    return env->NewStringUTF(result.c_str());
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_keepaccount_ocr_PpOcrV5Native_nativeRelease(
    JNIEnv*,
    jobject,
    jlong handle
) {
    delete reinterpret_cast<OcrSession*>(handle);
}
