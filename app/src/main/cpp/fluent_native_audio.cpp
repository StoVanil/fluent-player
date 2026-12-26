#include <jni.h>
#include <aaudio/AAudio.h>
#include <SLES/OpenSLES.h>
#include <SLES/OpenSLES_Android.h>
#include <android/log.h>

#include <dlfcn.h>
#include <algorithm>
#include <array>
#include <atomic>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <memory>
#include <vector>

#define LOG_TAG "FluentNativeAudio"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)

namespace {

constexpr int kBackendOpenSles = 1;
constexpr int kBackendAAudio = 2;
constexpr int kSlBufferCount = 4;

class FluentNativeOutput {
public:
    FluentNativeOutput(
        int sampleRate,
        int channelCount,
        bool isFloat,
        int backend,
        bool exclusive,
        int deviceId)
        : requestedSampleRate_(std::max(8000, sampleRate)),
          actualSampleRate_(std::max(8000, sampleRate)),
          channelCount_(std::clamp(channelCount, 1, 2)),
          isFloat_(isFloat),
          backend_(backend),
          requestedExclusive_(exclusive),
          deviceId_(deviceId),
          bytesPerFrame_(channelCount_ * (isFloat_ ? 4 : 2)),
          capacityFrames_(std::max(requestedSampleRate_ / 3, 8192)),
          ring_(static_cast<size_t>(capacityFrames_) * bytesPerFrame_, 0) {}

    ~FluentNativeOutput() {
        close();
    }

    bool open() {
        if (backend_ == kBackendAAudio) {
            return openAAudio();
        }
        return openOpenSles();
    }

    void close() {
        if (backend_ == kBackendAAudio) {
            closeAAudio();
        } else {
            closeOpenSles();
        }
    }

    int write(const uint8_t *data, int length) {
        if (hasError_.load(std::memory_order_acquire)) return -1;
        if (data == nullptr || length <= 0 || bytesPerFrame_ <= 0) return 0;

        const int64_t writeIdx = writeFrame_.load(std::memory_order_relaxed);
        const int64_t readIdx = readFrame_.load(std::memory_order_acquire);
        const int64_t availFrames = capacityFrames_ - (writeIdx - readIdx);
        if (availFrames <= 0) return 0;

        const int inputFrames = length / bytesPerFrame_;
        const int framesToCopy = static_cast<int>(std::min<int64_t>(inputFrames, availFrames));
        if (framesToCopy <= 0) return 0;

        const int startFrame = static_cast<int>(writeIdx % capacityFrames_);
        const int firstFrames = std::min(framesToCopy, capacityFrames_ - startFrame);
        std::memcpy(
            ring_.data() + static_cast<size_t>(startFrame) * bytesPerFrame_,
            data,
            static_cast<size_t>(firstFrames) * bytesPerFrame_);
        if (framesToCopy > firstFrames) {
            std::memcpy(
                ring_.data(),
                data + static_cast<size_t>(firstFrames) * bytesPerFrame_,
                static_cast<size_t>(framesToCopy - firstFrames) * bytesPerFrame_);
        }
        writeFrame_.store(writeIdx + framesToCopy, std::memory_order_release);
        return framesToCopy * bytesPerFrame_;
    }

    void play() {
        playing_.store(true, std::memory_order_release);
        if (backend_ == kBackendAAudio && aaudioStream_ != nullptr) {
            aaudio_result_t r = AAudioStream_requestStart(aaudioStream_);
            if (r != AAUDIO_OK) {
                LOGW("AAudio requestStart failed: %d", r);
                hasError_.store(true, std::memory_order_release);
            }
        } else if (backend_ == kBackendOpenSles && slPlayItf_ != nullptr) {
            (*slPlayItf_)->SetPlayState(slPlayItf_, SL_PLAYSTATE_PLAYING);
        }
    }

    void pause() {
        playing_.store(false, std::memory_order_release);
        if (backend_ == kBackendAAudio && aaudioStream_ != nullptr) {
            AAudioStream_requestPause(aaudioStream_);
        } else if (backend_ == kBackendOpenSles && slPlayItf_ != nullptr) {
            (*slPlayItf_)->SetPlayState(slPlayItf_, SL_PLAYSTATE_PAUSED);
        }
    }

    /**
     * Lock-free flush coordinated with the audio callback thread:
     * Never resets readFrame_/writeFrame_ out from under an active callback.
     * Instead marks flushToFrame_ and lets the callback consume flushPending_.
     */
    void flush() {
        const int64_t targetFrame = writeFrame_.load(std::memory_order_acquire);
        flushToFrame_.store(targetFrame, std::memory_order_release);
        flushPending_.store(true, std::memory_order_release);

        if (backend_ == kBackendAAudio && aaudioStream_ != nullptr) {
            AAudioStream_requestPause(aaudioStream_);
            AAudioStream_requestFlush(aaudioStream_);
        } else if (backend_ == kBackendOpenSles && slPlayItf_ != nullptr && slQueueItf_ != nullptr) {
            (*slPlayItf_)->SetPlayState(slPlayItf_, SL_PLAYSTATE_STOPPED);
            (*slQueueItf_)->Clear(slQueueItf_);
        }

        if (!playing_.load(std::memory_order_acquire)) {
            if (flushPending_.exchange(false, std::memory_order_acq_rel)) {
                readFrame_.store(targetFrame, std::memory_order_release);
            }
            framesPresented_.store(0, std::memory_order_release);
        } else {
            framesPresented_.store(0, std::memory_order_release);
        }

        if (backend_ == kBackendOpenSles && slQueueItf_ != nullptr) {
            primeOpenSlesBuffers();
            if (playing_.load(std::memory_order_acquire) && slPlayItf_ != nullptr) {
                (*slPlayItf_)->SetPlayState(slPlayItf_, SL_PLAYSTATE_PLAYING);
            }
        }
    }

    void clearError() {
        hasError_.store(false, std::memory_order_release);
    }

    void setVolume(float volume) {
        volume_.store(std::clamp(volume, 0.0f, 1.0f), std::memory_order_relaxed);
    }

    int64_t positionFrames() const {
        if (backend_ == kBackendAAudio && aaudioStream_ != nullptr) {
            int64_t read = AAudioStream_getFramesRead(aaudioStream_);
            return read >= 0 ? read : framesPresented_.load(std::memory_order_acquire);
        }
        return framesPresented_.load(std::memory_order_acquire);
    }

    int64_t bufferedFrames() const {
        const int64_t w = writeFrame_.load(std::memory_order_acquire);
        const int64_t r = readFrame_.load(std::memory_order_acquire);
        return std::max<int64_t>(0, w - r);
    }

    int outputSampleRate() const {
        return actualSampleRate_;
    }

    bool isExclusiveActive() const {
        return actualExclusive_.load(std::memory_order_acquire);
    }

    bool hasError() const {
        return hasError_.load(std::memory_order_acquire);
    }

private:
    bool openAAudioInternal(aaudio_sharing_mode_t sharingMode, bool exactSampleRate) {
        AAudioStreamBuilder *builder = nullptr;
        if (AAudio_createStreamBuilder(&builder) != AAUDIO_OK || builder == nullptr) {
            return false;
        }
        AAudioStreamBuilder_setDirection(builder, AAUDIO_DIRECTION_OUTPUT);
        AAudioStreamBuilder_setSampleRate(builder, exactSampleRate ? requestedSampleRate_ : 0);
        AAudioStreamBuilder_setChannelCount(builder, channelCount_);
        AAudioStreamBuilder_setFormat(builder, isFloat_ ? AAUDIO_FORMAT_PCM_FLOAT : AAUDIO_FORMAT_PCM_I16);
        AAudioStreamBuilder_setPerformanceMode(builder, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
        AAudioStreamBuilder_setSharingMode(builder, sharingMode);
        if (deviceId_ > 0) {
            AAudioStreamBuilder_setDeviceId(builder, deviceId_);
        }
        // setUsage / setContentType were added in API 28; resolve dynamically so minSdk 26 builds cleanly.
        using SetUsageFn = void (*)(AAudioStreamBuilder *, aaudio_usage_t);
        using SetContentTypeFn = void (*)(AAudioStreamBuilder *, aaudio_content_type_t);
        static auto setUsageFn = reinterpret_cast<SetUsageFn>(dlsym(RTLD_DEFAULT, "AAudioStreamBuilder_setUsage"));
        static auto setContentTypeFn = reinterpret_cast<SetContentTypeFn>(dlsym(RTLD_DEFAULT, "AAudioStreamBuilder_setContentType"));
        if (setUsageFn != nullptr) setUsageFn(builder, AAUDIO_USAGE_MEDIA);
        if (setContentTypeFn != nullptr) setContentTypeFn(builder, AAUDIO_CONTENT_TYPE_MUSIC);
        AAudioStreamBuilder_setDataCallback(builder, aaudioDataCallback, this);
        AAudioStreamBuilder_setErrorCallback(builder, aaudioErrorCallback, this);

        AAudioStream *stream = nullptr;
        aaudio_result_t result = AAudioStreamBuilder_openStream(builder, &stream);
        AAudioStreamBuilder_delete(builder);
        if (result != AAUDIO_OK || stream == nullptr) {
            return false;
        }
        const int streamRate = AAudioStream_getSampleRate(stream);
        const int streamCh = AAudioStream_getChannelCount(stream);
        const aaudio_format_t expectedFmt = isFloat_ ? AAUDIO_FORMAT_PCM_FLOAT : AAUDIO_FORMAT_PCM_I16;
        if (streamCh != channelCount_ || AAudioStream_getFormat(stream) != expectedFmt || streamRate <= 0) {
            AAudioStream_close(stream);
            return false;
        }
        if (exactSampleRate && streamRate != requestedSampleRate_) {
            AAudioStream_close(stream);
            return false;
        }
        actualSampleRate_ = streamRate;
        if (actualSampleRate_ != requestedSampleRate_) {
            capacityFrames_ = std::max(actualSampleRate_ / 3, 8192);
            ring_.assign(static_cast<size_t>(capacityFrames_) * bytesPerFrame_, 0);
        }
        int32_t burst = AAudioStream_getFramesPerBurst(stream);
        if (burst > 0) {
            AAudioStream_setBufferSizeInFrames(stream, burst * 3);
        }
        aaudioStream_ = stream;
        actualExclusive_.store(
            AAudioStream_getSharingMode(stream) == AAUDIO_SHARING_MODE_EXCLUSIVE,
            std::memory_order_release);
        return true;
    }

    bool openAAudio() {
        // 1) Try requested exclusive + exact rate
        if (requestedExclusive_) {
            if (openAAudioInternal(AAUDIO_SHARING_MODE_EXCLUSIVE, true)) {
                LOGI("AAudio opened (exclusive=%d, rate=%d, dev=%d)", isExclusiveActive(), actualSampleRate_, deviceId_);
                return true;
            }
            if (openAAudioInternal(AAUDIO_SHARING_MODE_EXCLUSIVE, false)) {
                LOGI("AAudio opened native-rate exclusive=%d (req=%d, actual=%d, dev=%d)",
                     isExclusiveActive(), requestedSampleRate_, actualSampleRate_, deviceId_);
                return true;
            }
            LOGW("AAudio exclusive open failed, falling back to shared mode");
        }
        // 2) Try shared + exact rate
        if (openAAudioInternal(AAUDIO_SHARING_MODE_SHARED, true)) {
            actualExclusive_.store(false, std::memory_order_release);
            LOGI("AAudio opened shared (rate=%d, dev=%d)", actualSampleRate_, deviceId_);
            return true;
        }
        // 3) Try shared + device native rate (Kotlin side activates CubicStereoResampler)
        if (openAAudioInternal(AAUDIO_SHARING_MODE_SHARED, false)) {
            actualExclusive_.store(false, std::memory_order_release);
            LOGI("AAudio opened shared native-rate (req=%d, actual=%d, dev=%d)",
                 requestedSampleRate_, actualSampleRate_, deviceId_);
            return true;
        }
        return false;
    }

    void closeAAudio() {
        if (aaudioStream_ != nullptr) {
            AAudioStream_requestStop(aaudioStream_);
            AAudioStream_close(aaudioStream_);
            aaudioStream_ = nullptr;
        }
        actualExclusive_.store(false, std::memory_order_release);
    }

    static aaudio_data_callback_result_t aaudioDataCallback(
        AAudioStream * /*stream*/,
        void *userData,
        void *audioData,
        int32_t numFrames) {
        auto *self = static_cast<FluentNativeOutput *>(userData);
        self->fillAudioBuffer(static_cast<uint8_t *>(audioData), numFrames);
        return AAUDIO_CALLBACK_RESULT_CONTINUE;
    }

    static void aaudioErrorCallback(
        AAudioStream * /*stream*/,
        void *userData,
        aaudio_result_t error) {
        auto *self = static_cast<FluentNativeOutput *>(userData);
        LOGW("AAudio error callback: %d", error);
        self->hasError_.store(true, std::memory_order_release);
    }

    bool openOpenSles() {
        if (isFloat_) return false;

        SLresult res = slCreateEngine(&slEngineObj_, 0, nullptr, 0, nullptr, nullptr);
        if (res != SL_RESULT_SUCCESS || !slEngineObj_) return false;
        if ((*slEngineObj_)->Realize(slEngineObj_, SL_BOOLEAN_FALSE) != SL_RESULT_SUCCESS) return false;
        if ((*slEngineObj_)->GetInterface(slEngineObj_, SL_IID_ENGINE, &slEngineItf_) != SL_RESULT_SUCCESS) return false;

        if ((*slEngineItf_)->CreateOutputMix(slEngineItf_, &slOutputMixObj_, 0, nullptr, nullptr) != SL_RESULT_SUCCESS) return false;
        if ((*slOutputMixObj_)->Realize(slOutputMixObj_, SL_BOOLEAN_FALSE) != SL_RESULT_SUCCESS) return false;

        SLDataLocator_AndroidSimpleBufferQueue bufQueue = {
            SL_DATALOCATOR_ANDROIDSIMPLEBUFFERQUEUE,
            kSlBufferCount
        };
        SLDataFormat_PCM pcmFormat = {
            SL_DATAFORMAT_PCM,
            static_cast<SLuint32>(channelCount_),
            static_cast<SLuint32>(requestedSampleRate_) * 1000U,
            SL_PCMSAMPLEFORMAT_FIXED_16,
            SL_PCMSAMPLEFORMAT_FIXED_16,
            channelCount_ == 1 ? SL_SPEAKER_FRONT_CENTER : (SL_SPEAKER_FRONT_LEFT | SL_SPEAKER_FRONT_RIGHT),
            SL_BYTEORDER_LITTLEENDIAN
        };
        SLDataSource dataSrc = {&bufQueue, &pcmFormat};

        SLDataLocator_OutputMix outMix = {SL_DATALOCATOR_OUTPUTMIX, slOutputMixObj_};
        SLDataSink dataSnk = {&outMix, nullptr};

        const SLInterfaceID ids[1] = {SL_IID_BUFFERQUEUE};
        const SLboolean req[1] = {SL_BOOLEAN_TRUE};

        res = (*slEngineItf_)->CreateAudioPlayer(slEngineItf_, &slPlayerObj_, &dataSrc, &dataSnk, 1, ids, req);
        if (res != SL_RESULT_SUCCESS || !slPlayerObj_) return false;
        if ((*slPlayerObj_)->Realize(slPlayerObj_, SL_BOOLEAN_FALSE) != SL_RESULT_SUCCESS) return false;
        if ((*slPlayerObj_)->GetInterface(slPlayerObj_, SL_IID_PLAY, &slPlayItf_) != SL_RESULT_SUCCESS) return false;
        if ((*slPlayerObj_)->GetInterface(slPlayerObj_, SL_IID_BUFFERQUEUE, &slQueueItf_) != SL_RESULT_SUCCESS) return false;

        slFramesPerBuffer_ = std::max(256, requestedSampleRate_ / 50);
        const size_t sliceBytes = static_cast<size_t>(slFramesPerBuffer_) * bytesPerFrame_;
        for (int i = 0; i < kSlBufferCount; ++i) {
            slBuffers_[i].assign(sliceBytes, 0);
        }
        slNextBuffer_ = 0;

        res = (*slQueueItf_)->RegisterCallback(slQueueItf_, openslesCallback, this);
        if (res != SL_RESULT_SUCCESS) return false;

        primeOpenSlesBuffers();
        actualSampleRate_ = requestedSampleRate_;
        LOGI("OpenSL ES opened (rate=%d, ch=%d)", actualSampleRate_, channelCount_);
        return true;
    }

    void primeOpenSlesBuffers() {
        if (!slQueueItf_) return;
        for (int i = 0; i < kSlBufferCount; ++i) {
            std::fill(slBuffers_[i].begin(), slBuffers_[i].end(), 0);
            (*slQueueItf_)->Enqueue(slQueueItf_, slBuffers_[i].data(), static_cast<SLuint32>(slBuffers_[i].size()));
        }
        slNextBuffer_ = 0;
    }

    void closeOpenSles() {
        if (slPlayItf_) {
            (*slPlayItf_)->SetPlayState(slPlayItf_, SL_PLAYSTATE_STOPPED);
        }
        if (slQueueItf_) {
            (*slQueueItf_)->Clear(slQueueItf_);
        }
        if (slPlayerObj_) {
            (*slPlayerObj_)->Destroy(slPlayerObj_);
            slPlayerObj_ = nullptr;
            slPlayItf_ = nullptr;
            slQueueItf_ = nullptr;
        }
        if (slOutputMixObj_) {
            (*slOutputMixObj_)->Destroy(slOutputMixObj_);
            slOutputMixObj_ = nullptr;
        }
        if (slEngineObj_) {
            (*slEngineObj_)->Destroy(slEngineObj_);
            slEngineObj_ = nullptr;
            slEngineItf_ = nullptr;
        }
    }

    static void openslesCallback(SLAndroidSimpleBufferQueueItf /*bq*/, void *context) {
        auto *self = static_cast<FluentNativeOutput *>(context);
        if (!self || !self->slQueueItf_) return;
        const int idx = self->slNextBuffer_;
        self->slNextBuffer_ = (idx + 1) % kSlBufferCount;
        auto &buf = self->slBuffers_[idx];
        self->fillAudioBuffer(buf.data(), self->slFramesPerBuffer_);
        (*self->slQueueItf_)->Enqueue(self->slQueueItf_, buf.data(), static_cast<SLuint32>(buf.size()));
    }

    void fillAudioBuffer(uint8_t *dst, int numFrames) {
        const int totalBytes = numFrames * bytesPerFrame_;
        if (flushPending_.exchange(false, std::memory_order_acq_rel)) {
            const int64_t target = flushToFrame_.load(std::memory_order_acquire);
            readFrame_.store(target, std::memory_order_release);
            std::memset(dst, 0, static_cast<size_t>(totalBytes));
            return;
        }

        const int64_t readIdx = readFrame_.load(std::memory_order_relaxed);
        const int64_t writeIdx = writeFrame_.load(std::memory_order_acquire);
        const int64_t available = std::max<int64_t>(0, writeIdx - readIdx);
        const int framesToRead = static_cast<int>(std::min<int64_t>(numFrames, available));

        if (framesToRead > 0) {
            const int startFrame = static_cast<int>(readIdx % capacityFrames_);
            const int firstFrames = std::min(framesToRead, capacityFrames_ - startFrame);
            std::memcpy(
                dst,
                ring_.data() + static_cast<size_t>(startFrame) * bytesPerFrame_,
                static_cast<size_t>(firstFrames) * bytesPerFrame_);
            if (framesToRead > firstFrames) {
                std::memcpy(
                    dst + static_cast<size_t>(firstFrames) * bytesPerFrame_,
                    ring_.data(),
                    static_cast<size_t>(framesToRead - firstFrames) * bytesPerFrame_);
            }
            readFrame_.store(readIdx + framesToRead, std::memory_order_release);
            framesPresented_.fetch_add(framesToRead, std::memory_order_release);

            const float vol = volume_.load(std::memory_order_relaxed);
            if (vol < 0.999f) {
                applyVolume(dst, framesToRead * channelCount_, vol);
            }
        }
        if (framesToRead < numFrames) {
            const int readBytes = framesToRead * bytesPerFrame_;
            std::memset(dst + readBytes, 0, static_cast<size_t>(totalBytes - readBytes));
        }
    }

    void applyVolume(uint8_t *dst, int sampleCount, float vol) const {
        if (isFloat_) {
            auto *samples = reinterpret_cast<float *>(dst);
            for (int i = 0; i < sampleCount; ++i) {
                samples[i] *= vol;
            }
        } else {
            auto *samples = reinterpret_cast<int16_t *>(dst);
            for (int i = 0; i < sampleCount; ++i) {
                samples[i] = static_cast<int16_t>(std::lround(samples[i] * vol));
            }
        }
    }

    const int requestedSampleRate_;
    int actualSampleRate_;
    const int channelCount_;
    const bool isFloat_;
    const int backend_;
    const bool requestedExclusive_;
    const int deviceId_;
    const int bytesPerFrame_;
    int capacityFrames_;
    std::vector<uint8_t> ring_;

    std::atomic<int64_t> readFrame_{0};
    std::atomic<int64_t> writeFrame_{0};
    std::atomic<int64_t> framesPresented_{0};
    std::atomic<bool> flushPending_{false};
    std::atomic<int64_t> flushToFrame_{0};
    std::atomic<float> volume_{1.0f};
    std::atomic<bool> playing_{false};
    std::atomic<bool> actualExclusive_{false};
    std::atomic<bool> hasError_{false};

    AAudioStream *aaudioStream_ = nullptr;

    SLObjectItf slEngineObj_ = nullptr;
    SLEngineItf slEngineItf_ = nullptr;
    SLObjectItf slOutputMixObj_ = nullptr;
    SLObjectItf slPlayerObj_ = nullptr;
    SLPlayItf slPlayItf_ = nullptr;
    SLAndroidSimpleBufferQueueItf slQueueItf_ = nullptr;
    std::array<std::vector<uint8_t>, kSlBufferCount> slBuffers_{};
    int slFramesPerBuffer_ = 0;
    int slNextBuffer_ = 0;
};

} // namespace

extern "C" {

JNIEXPORT jlong JNICALL
Java_io_github_zennmn_fluentplayer_service_FluentNativeAudioBridge_nativeCreate(
    JNIEnv * /*env*/, jobject /*thiz*/,
    jint sampleRate, jint channelCount, jboolean isFloat, jint backend, jboolean exclusive, jint deviceId) {
    auto output = std::make_unique<FluentNativeOutput>(
        sampleRate, channelCount, isFloat == JNI_TRUE, backend, exclusive == JNI_TRUE, deviceId);
    if (!output->open()) {
        return 0L;
    }
    return reinterpret_cast<jlong>(output.release());
}

JNIEXPORT jint JNICALL
Java_io_github_zennmn_fluentplayer_service_FluentNativeAudioBridge_nativeWrite(
    JNIEnv *env, jobject /*thiz*/,
    jlong handle, jobject buffer, jint offset, jint length) {
    if (handle == 0L || buffer == nullptr || length <= 0) return 0;
    const jlong capacity = env->GetDirectBufferCapacity(buffer);
    if (capacity <= 0 ||
        offset < 0 ||
        static_cast<int64_t>(offset) + static_cast<int64_t>(length) > static_cast<int64_t>(capacity)) {
        return -2;
    }
    auto *base = static_cast<uint8_t *>(env->GetDirectBufferAddress(buffer));
    if (base == nullptr) return -1;
    auto *output = reinterpret_cast<FluentNativeOutput *>(handle);
    return output->write(base + offset, length);
}

JNIEXPORT void JNICALL
Java_io_github_zennmn_fluentplayer_service_FluentNativeAudioBridge_nativePlay(
    JNIEnv * /*env*/, jobject /*thiz*/, jlong handle) {
    if (handle == 0L) return;
    reinterpret_cast<FluentNativeOutput *>(handle)->play();
}

JNIEXPORT void JNICALL
Java_io_github_zennmn_fluentplayer_service_FluentNativeAudioBridge_nativePause(
    JNIEnv * /*env*/, jobject /*thiz*/, jlong handle) {
    if (handle == 0L) return;
    reinterpret_cast<FluentNativeOutput *>(handle)->pause();
}

JNIEXPORT void JNICALL
Java_io_github_zennmn_fluentplayer_service_FluentNativeAudioBridge_nativeFlush(
    JNIEnv * /*env*/, jobject /*thiz*/, jlong handle) {
    if (handle == 0L) return;
    reinterpret_cast<FluentNativeOutput *>(handle)->flush();
}

JNIEXPORT void JNICALL
Java_io_github_zennmn_fluentplayer_service_FluentNativeAudioBridge_nativeClearError(
    JNIEnv * /*env*/, jobject /*thiz*/, jlong handle) {
    if (handle == 0L) return;
    reinterpret_cast<FluentNativeOutput *>(handle)->clearError();
}

JNIEXPORT void JNICALL
Java_io_github_zennmn_fluentplayer_service_FluentNativeAudioBridge_nativeRelease(
    JNIEnv * /*env*/, jobject /*thiz*/, jlong handle) {
    if (handle == 0L) return;
    delete reinterpret_cast<FluentNativeOutput *>(handle);
}

JNIEXPORT void JNICALL
Java_io_github_zennmn_fluentplayer_service_FluentNativeAudioBridge_nativeSetVolume(
    JNIEnv * /*env*/, jobject /*thiz*/, jlong handle, jfloat volume) {
    if (handle == 0L) return;
    reinterpret_cast<FluentNativeOutput *>(handle)->setVolume(volume);
}

JNIEXPORT jlong JNICALL
Java_io_github_zennmn_fluentplayer_service_FluentNativeAudioBridge_nativeGetPositionFrames(
    JNIEnv * /*env*/, jobject /*thiz*/, jlong handle) {
    if (handle == 0L) return 0L;
    return reinterpret_cast<FluentNativeOutput *>(handle)->positionFrames();
}

JNIEXPORT jlong JNICALL
Java_io_github_zennmn_fluentplayer_service_FluentNativeAudioBridge_nativeGetBufferedFrames(
    JNIEnv * /*env*/, jobject /*thiz*/, jlong handle) {
    if (handle == 0L) return 0L;
    return reinterpret_cast<FluentNativeOutput *>(handle)->bufferedFrames();
}

JNIEXPORT jint JNICALL
Java_io_github_zennmn_fluentplayer_service_FluentNativeAudioBridge_nativeGetOutputSampleRate(
    JNIEnv * /*env*/, jobject /*thiz*/, jlong handle) {
    if (handle == 0L) return 0;
    return reinterpret_cast<FluentNativeOutput *>(handle)->outputSampleRate();
}

JNIEXPORT jboolean JNICALL
Java_io_github_zennmn_fluentplayer_service_FluentNativeAudioBridge_nativeIsExclusiveActive(
    JNIEnv * /*env*/, jobject /*thiz*/, jlong handle) {
    if (handle == 0L) return JNI_FALSE;
    return reinterpret_cast<FluentNativeOutput *>(handle)->isExclusiveActive() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_io_github_zennmn_fluentplayer_service_FluentNativeAudioBridge_nativeHasError(
    JNIEnv * /*env*/, jobject /*thiz*/, jlong handle) {
    if (handle == 0L) return JNI_FALSE;
    return reinterpret_cast<FluentNativeOutput *>(handle)->hasError() ? JNI_TRUE : JNI_FALSE;
}

} // extern "C"
