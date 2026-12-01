// JNI for io.github.bropines.wechatqr.WeChatQr.
#include <android/bitmap.h>
#include <android/log.h>
#include <jni.h>

#include <exception>
#include <string>
#include <vector>

#include "opencv2/core.hpp"
#include "opencv2/imgproc.hpp"
#include "opencv2/wechat_qrcode.hpp"

namespace {

void warn(const char* what) { __android_log_print(ANDROID_LOG_WARN, "WeChatQr", "%s", what); }

/** The bitmap's pixels, unlocked however the scope is left. */
class LockedPixels {
public:
    LockedPixels(JNIEnv* env, jobject bitmap) : env_(env), bitmap_(bitmap) {
        if (AndroidBitmap_lockPixels(env, bitmap, &pixels_) != ANDROID_BITMAP_RESULT_SUCCESS) pixels_ = nullptr;
    }
    ~LockedPixels() {
        if (pixels_) AndroidBitmap_unlockPixels(env_, bitmap_);
    }
    LockedPixels(const LockedPixels&) = delete;
    LockedPixels& operator=(const LockedPixels&) = delete;
    void* get() const { return pixels_; }

private:
    JNIEnv* env_;
    jobject bitmap_;
    void* pixels_ = nullptr;
};

/** The bitmap in grey, over white where it is transparent; empty when it cannot be read. */
cv::Mat grey(JNIEnv* env, jobject bitmap, bool hasAlpha) {
    AndroidBitmapInfo info;
    if (AndroidBitmap_getInfo(env, bitmap, &info) != ANDROID_BITMAP_RESULT_SUCCESS ||
        info.format != ANDROID_BITMAP_FORMAT_RGBA_8888) {
        warn("not an ARGB_8888 bitmap");
        return {};
    }
    LockedPixels pixels(env, bitmap);
    if (!pixels.get()) {
        warn("could not lock the bitmap's pixels");
        return {};
    }
    const cv::Mat rgba(static_cast<int>(info.height), static_cast<int>(info.width), CV_8UC4, pixels.get(), info.stride);
    cv::Mat result;
    cv::cvtColor(rgba, result, cv::COLOR_RGBA2GRAY);
    if (hasAlpha) {
        // Android's pixels are premultiplied, so what is missing to opaque is how much white shows through.
        cv::Mat alpha;
        cv::extractChannel(rgba, alpha, 3);
        cv::add(result, 255 - alpha, result);
    }
    return result;
}

}  // namespace

extern "C" JNIEXPORT jobjectArray JNICALL
Java_io_github_bropines_wechatqr_WeChatQr_nativeDecode(JNIEnv* env, jclass, jobject bitmap, jboolean hasAlpha) {
    std::vector<std::string> texts;
    std::vector<std::vector<float>> corners;
    try {
        const cv::Mat image = grey(env, bitmap, hasAlpha == JNI_TRUE);
        if (image.empty()) return nullptr;
        std::vector<cv::Mat> points;
        cv::wechat_qrcode::WeChatQRCode reader;
        texts = reader.detectAndDecode(image, points);
        for (const cv::Mat& quad : points) {
            cv::Mat flat;
            quad.convertTo(flat, CV_32F);
            if (flat.total() * flat.channels() == 8) {
                flat = flat.reshape(1, 1);
                corners.emplace_back(flat.ptr<float>(), flat.ptr<float>() + 8);
            } else {
                corners.emplace_back();
            }
        }
    } catch (const std::exception& e) {
        warn(e.what());
        return nullptr;
    } catch (...) {
        warn("unknown failure");
        return nullptr;
    }

    // From here on a null means an exception is pending (out of memory): it is thrown on return.
    jclass objectClass = env->FindClass("java/lang/Object");
    if (!objectClass) return nullptr;
    jobjectArray result = env->NewObjectArray(static_cast<jsize>(texts.size() * 2), objectClass, nullptr);
    if (!result) return nullptr;
    for (size_t i = 0; i < texts.size(); i++) {
        const auto length = static_cast<jsize>(texts[i].size());
        jbyteArray bytes = env->NewByteArray(length);
        if (!bytes) return nullptr;
        env->SetByteArrayRegion(bytes, 0, length, reinterpret_cast<const jbyte*>(texts[i].data()));
        env->SetObjectArrayElement(result, static_cast<jsize>(i * 2), bytes);
        env->DeleteLocalRef(bytes);
        // The decoder drops duplicate quads, so only as many corners as contents can be matched up.
        if (corners.size() == texts.size() && corners[i].size() == 8) {
            jfloatArray quad = env->NewFloatArray(8);
            if (!quad) return nullptr;
            env->SetFloatArrayRegion(quad, 0, 8, corners[i].data());
            env->SetObjectArrayElement(result, static_cast<jsize>(i * 2 + 1), quad);
            env->DeleteLocalRef(quad);
        }
    }
    return result;
}
