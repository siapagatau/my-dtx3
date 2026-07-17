#pragma once
#include <oboe/Oboe.h>
#include <array>
#include <vector>
#include <mutex>
#include <atomic>

struct SampleBuffer {
    std::vector<float> data; // interleaved, normalized -1..1
    int channels = 1;
};

// Sederhana: mixer polyphonic (16 voice) yang jalan langsung di audio callback,
// jadi ketukan pad langsung "nyalain" voice tanpa lewat scheduling tambahan.
class PadEngine : public oboe::AudioStreamCallback {
public:
    bool start();
    void stop();

    void loadSample(int preset, int pad, const int16_t* pcm, int numFrames, int channels);
    void trigger(int preset, int pad);

    oboe::DataCallbackResult onAudioReady(oboe::AudioStream *stream, void *audioData, int32_t numFrames) override;

private:
    static constexpr int kMaxVoices = 16;
    static constexpr int kMaxPresets = 4;
    static constexpr int kMaxPads = 12;

    struct Voice {
        const SampleBuffer* buffer = nullptr;
        int position = 0;
        std::atomic<bool> active{false};
    };

    std::array<Voice, kMaxVoices> voices_;
    std::array<SampleBuffer, kMaxPresets * kMaxPads> samples_;
    std::mutex samplesMutex_;
    std::shared_ptr<oboe::AudioStream> stream_;
    std::atomic<int> nextVoice_{0};

    int indexOf(int preset, int pad) const;
};
