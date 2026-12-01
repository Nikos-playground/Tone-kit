// tonekit_core.h - original, header-only audio DSP core (C++17).
// Part of the ToneKit open-source project (MIT License).
// Shared by the Android (JNI/Oboe) and iOS (AVAudioEngine) front-ends.
//
// Originality note:
// This implementation is independently written and uses general/textbook DSP
// techniques only: RBJ biquads, tanh saturation, mid/side widening,
// feed-forward dB compressor, Schroeder-style reverb, radix-2 FFT analyzer,
// DC blocker and a smooth linked limiter. No third-party plugin code,
// binary, preset, or proprietary asset is copied.
#pragma once
#include <algorithm>
#include <array>
#include <atomic>
#include <complex>
#include <cmath>
#include <cstddef>
#include <vector>

namespace tonekit {

constexpr double kPi = 3.14159265358979323846;

// ---------- Biquad (RBJ cookbook, transposed direct form II) ----------
struct Biquad {
  double b0 = 1, b1 = 0, b2 = 0, a1 = 0, a2 = 0, z1 = 0, z2 = 0;

  void reset() { z1 = z2 = 0; }

  float process(float x) {
    double y = b0 * x + z1;
    z1 = b1 * x - a1 * y + z2;
    z2 = b2 * x - a2 * y;
    return static_cast<float>(y);
  }

  void set(double nb0, double nb1, double nb2, double a0, double na1, double na2) {
    b0 = nb0 / a0; b1 = nb1 / a0; b2 = nb2 / a0;
    a1 = na1 / a0; a2 = na2 / a0;
  }

  void lowpass(double fs, double f, double q = 0.70710678) {
    double w = 2 * kPi * f / fs, c = std::cos(w), al = std::sin(w) / (2 * q);
    set((1 - c) / 2, 1 - c, (1 - c) / 2, 1 + al, -2 * c, 1 - al);
  }

  void highpass(double fs, double f, double q = 0.70710678) {
    double w = 2 * kPi * f / fs, c = std::cos(w), al = std::sin(w) / (2 * q);
    set((1 + c) / 2, -(1 + c), (1 + c) / 2, 1 + al, -2 * c, 1 - al);
  }

  void peaking(double fs, double f, double q, double gainDb) {
    double A = std::pow(10.0, gainDb / 40.0);
    double w = 2 * kPi * f / fs, c = std::cos(w), al = std::sin(w) / (2 * q);
    set(1 + al * A, -2 * c, 1 - al * A, 1 + al / A, -2 * c, 1 - al / A);
  }
};

// ---------- One-pole parameter smoother (avoids zipper noise) ----------
struct Smoothed {
  float cur = 0, target = 0, coef = 0.002f;
  void setTarget(float t) { target = t; }
  void snap(float v) { cur = target = v; }
  float next() { cur += (target - cur) * coef; return cur; }
};


// ---------- Feed-forward compressor (linked, soft knee, dB domain) ----------
struct Compressor {
  float thresholdDb = 0.f, ratio = 1.f, kneeDb = 6.f, makeupDb = 0.f;
  float attackCoef = 0.f, releaseCoef = 0.f;
  float grDb = 0.f;  // current gain reduction (<= 0)

  void setTimes(double fs, float attackMs, float releaseMs) {
    attackCoef = static_cast<float>(std::exp(-1.0 / (std::max(0.1f, attackMs) * 0.001 * fs)));
    releaseCoef = static_cast<float>(std::exp(-1.0 / (std::max(1.0f, releaseMs) * 0.001 * fs)));
  }
  bool active() const { return ratio > 1.001f; }
  void reset() { grDb = 0.f; }

  // peak = linked absolute peak of the current frame. Returns linear gain.
  float gain(float peak) {
    float lv = 20.f * std::log10(std::max(peak, 1e-6f));
    float knee = std::max(kneeDb, 0.1f);  // avoid division by zero at knee = 0
    float over = lv - thresholdDb, out;
    if (2.f * over < -knee)      out = lv;
    else if (2.f * std::fabs(over) <= knee) {
      float t = over + knee * 0.5f;
      out = lv + (1.f / ratio - 1.f) * t * t / (2.f * knee);
    } else                       out = thresholdDb + over / ratio;
    float target = out - lv;  // <= 0
    float c = (target < grDb) ? attackCoef : releaseCoef;
    grDb = c * grDb + (1.f - c) * target;
    return std::pow(10.f, (grDb + makeupDb) / 20.f);
  }
};

// ---------- Reverb (parallel damped combs + series allpasses, Schroeder style) ----------
class Reverb {
 public:
  static constexpr int kCombs = 8, kAllpass = 4;

  void prepare(double fs, int channels) {
    ch_ = channels;
    static const int kCombLen[kCombs] = {1103, 1223, 1327, 1451, 1553, 1637, 1741, 1847};
    static const int kApLen[kAllpass] = {571, 449, 347, 233};
    const double k = fs / 44100.0;
    for (int c = 0; c < 2; ++c) {
      const int spread = c * 29;  // decorrelates left/right
      for (int i = 0; i < kCombs; ++i) comb_[c][i].init(static_cast<size_t>((kCombLen[i] + spread) * k));
      for (int i = 0; i < kAllpass; ++i) ap_[c][i].init(static_cast<size_t>((kApLen[i] + spread) * k));
    }
  }

  void setParams(float size, float damp) {  // both 0..1
    float fb = 0.70f + 0.28f * size, d = 0.10f + 0.70f * damp;
    for (auto& ch : comb_) for (auto& c : ch) { c.fb = fb; c.damp = d; }
  }

  void reset() {
    for (auto& ch : comb_) for (auto& c : ch) c.clear();
    for (auto& ch : ap_) for (auto& a : ch) a.clear();
  }

  // in: mono send; returns wet sample for channel c.
  float process(int c, float in) {
    float x = in * 0.015f, acc = 0.f;
    for (auto& cb : comb_[c]) acc += cb.process(x);
    for (auto& a : ap_[c]) acc = a.process(acc);
    return acc * 3.f;
  }

 private:
  struct Comb {
    std::vector<float> buf; size_t idx = 0; float fb = 0.8f, damp = 0.3f, store = 0.f;
    void init(size_t n) { buf.assign(std::max<size_t>(n, 1), 0.f); idx = 0; store = 0.f; }
    void clear() { std::fill(buf.begin(), buf.end(), 0.f); store = 0.f; }
    float process(float in) {
      float out = buf[idx];
      store = out * (1.f - damp) + store * damp;
      buf[idx] = in + store * fb;
      if (++idx >= buf.size()) idx = 0;
      return out;
    }
  };
  struct Allpass {
    std::vector<float> buf; size_t idx = 0;
    void init(size_t n) { buf.assign(std::max<size_t>(n, 1), 0.f); idx = 0; }
    void clear() { std::fill(buf.begin(), buf.end(), 0.f); }
    float process(float in) {
      float b = buf[idx], out = -in + b;
      buf[idx] = in + b * 0.5f;
      if (++idx >= buf.size()) idx = 0;
      return out;
    }
  };
  int ch_ = 2;
  Comb comb_[2][kCombs];
  Allpass ap_[2][kAllpass];
};

// ---------- Spectrum analyzer (Hann + radix-2 FFT -> log-spaced dB bands) ----------
// push() runs on the audio thread; bands() may be read from any thread (relaxed atomics).
class SpectrumAnalyzer {
 public:
  static constexpr int kFft = 1024, kBands = 16;

  void prepare(double fs) {
    fs_ = fs;
    win_.resize(kFft); tw_.resize(kFft / 2); work_.assign(kFft, {0.f, 0.f});
    ring_.assign(kFft, 0.f); fill_ = 0;
    for (int i = 0; i < kFft; ++i) win_[i] = 0.5f - 0.5f * std::cos(2.0 * kPi * i / kFft);
    for (int i = 0; i < kFft / 2; ++i) {
      double a = -2.0 * kPi * i / kFft;
      tw_[i] = {static_cast<float>(std::cos(a)), static_cast<float>(std::sin(a))};
    }
    // 40 Hz .. min(16 kHz, 0.45 fs), log spaced; map to FFT bins.
    const double lo = 40.0, hi = std::min(16000.0, 0.45 * fs);
    for (int b = 0; b <= kBands; ++b) {
      double f = lo * std::pow(hi / lo, static_cast<double>(b) / kBands);
      edge_[b] = std::clamp(static_cast<int>(std::lround(f * kFft / fs)), 1, kFft / 2 - 1);
    }
    reset();
  }

  void reset() {
    std::fill(ring_.begin(), ring_.end(), 0.f);
    fill_ = 0;
    for (auto& v : bands_) v.store(-90.f, std::memory_order_relaxed);
  }

  void push(float s) {
    ring_[fill_++] = s;
    if (fill_ < kFft) return;
    analyze();
    // 50% overlap: keep the newest half.
    std::copy(ring_.begin() + kFft / 2, ring_.end(), ring_.begin());
    fill_ = kFft / 2;
  }

  float band(int i) const { return bands_[i].load(std::memory_order_relaxed); }  // dBFS
  void copyBands(float* out) const { for (int i = 0; i < kBands; ++i) out[i] = band(i); }

 private:
  void analyze() {
    for (int i = 0; i < kFft; ++i) work_[i] = {ring_[i] * win_[i], 0.f};
    // bit-reversal permutation
    for (unsigned i = 1, j = 0; i < kFft; ++i) {
      unsigned bit = kFft >> 1;
      for (; j & bit; bit >>= 1) j ^= bit;
      j ^= bit;
      if (i < j) std::swap(work_[i], work_[j]);
    }
    for (int len = 2; len <= kFft; len <<= 1) {
      int step = kFft / len;
      for (int i = 0; i < kFft; i += len)
        for (int k = 0; k < len / 2; ++k) {
          std::complex<float> u = work_[i + k], v = work_[i + k + len / 2] * tw_[k * step];
          work_[i + k] = u + v; work_[i + k + len / 2] = u - v;
        }
    }
    // Hann coherent gain: a full-scale sine peaks at |X| = N/4  ->  0 dBFS.
    const float norm = 4.f / kFft;
    for (int b = 0; b < kBands; ++b) {
      int a = edge_[b], z = std::max(edge_[b + 1], a + 1);
      float m = 0.f;
      for (int k = a; k < z; ++k) m = std::max(m, std::abs(work_[k]));
      float db = 20.f * std::log10(std::max(m * norm, 1e-5f));
      float old = bands_[b].load(std::memory_order_relaxed);
      bands_[b].store(std::max(db, old - 3.f), std::memory_order_relaxed);  // 3 dB/frame fall-off
    }
  }

  double fs_ = 48000;
  std::vector<float> win_, ring_;
  std::vector<std::complex<float>> tw_, work_;
  int fill_ = 0, edge_[kBands + 1] = {};
  std::array<std::atomic<float>, kBands> bands_{};
};

// ---------- User-facing parameters ----------
struct Params {
  float outputGainDb = 0.f;
  float bassAmount = 0.f;        // 0..1  harmonic bass (adds perceived low end)
  float bassFreq = 80.f;         // Hz    upper edge of the source band
  float trebleAmount = 0.f;      // 0..1  harmonic air/brightness
  float trebleFreq = 6000.f;     // Hz    lower edge of the source band
  float width = 1.f;             // 0..2  1 = unchanged, 0 = mono
  float eqGainDb[5] = {0, 0, 0, 0, 0};  // bands: 60, 250, 1k, 4k, 12k Hz
  // Compressor (ratio <= 1 = off)
  float compThresholdDb = -18.f;
  float compRatio = 1.f;         // 1..20
  float compAttackMs = 10.f;
  float compReleaseMs = 120.f;
  float compMakeupDb = 0.f;
  float compKneeDb = 6.f;        // 0.1..24
  float dcBlockerHz = 25.f;       // 0 = off
  float limiterReleaseMs = 120.f; // 10..1000
  // Reverb (mix 0 = off)
  float reverbMix = 0.f;         // 0..1
  float reverbSize = 0.5f;       // 0..1  decay length
  float reverbDamp = 0.5f;       // 0..1  high-frequency absorption
  float limiterCeilingDb = -1.f;
};

// ---------- Engine ----------
class Engine {
 public:
  static constexpr int kBands = 5;
  static constexpr int kMaxCh = 2;

  void prepare(double sampleRate, int channels) {
    fs_ = sampleRate;
    ch_ = std::clamp(channels, 1, kMaxCh);
    gain_.snap(1.f); bass_.snap(0.f); treble_.snap(0.f); width_.snap(1.f);
    env_ = 0.f;
    comp_.reset();
    reverb_.prepare(fs_, ch_);
    reverb_.reset();
    spectrum_.prepare(fs_);
    mix_.snap(0.f);
    relCoef_ = static_cast<float>(std::exp(-1.0 / (0.120 * fs_)));  // 120 ms release
    smoothCoef(static_cast<float>(1.0 - std::exp(-1.0 / (0.010 * fs_))));  // 10 ms
    reset();
    setParams(p_);
  }

  /** Clears all filter/ compressor/reverb state (call when the stream restarts). */
  void reset() {
    for (auto& c : st_) c.reset();
    dcX_.fill(0.f); dcY_.fill(0.f);
    comp_.reset();
    reverb_.reset();
    spectrum_.reset();
    env_ = 0.f;
  }

  void setParams(const Params& p) {
    p_ = p;
    static const double kFreq[kBands] = {60, 250, 1000, 4000, 12000};
    const double nyq = 0.45 * fs_;
    for (int c = 0; c < ch_; ++c) {
      for (int b = 0; b < kBands; ++b)
        st_[c].eq[b].peaking(fs_, std::min(kFreq[b], nyq), 0.9, clampf(p.eqGainDb[b], -12, 12));
      double bf = clampf(static_cast<double>(p.bassFreq), 30.0, std::min(250.0, nyq * 0.5));
      double tf = clampf(static_cast<double>(p.trebleFreq), 2000.0, nyq);
      st_[c].bassSrc.lowpass(fs_, bf);
      st_[c].bassClean.lowpass(fs_, std::min(bf * 4.0, nyq));  // keep only low harmonics
      st_[c].trebSrc.highpass(fs_, tf);
      st_[c].trebClean.highpass(fs_, std::min(tf * 1.3, nyq));
    }
    gain_.setTarget(std::pow(10.f, clampf(p.outputGainDb, -24, 12) / 20.f));
    bass_.setTarget(clampf(p.bassAmount, 0, 1));
    treble_.setTarget(clampf(p.trebleAmount, 0, 1));
    width_.setTarget(clampf(p.width, 0, 2));
    ceiling_ = std::pow(10.f, clampf(p.limiterCeilingDb, -12, 0) / 20.f);
    comp_.thresholdDb = clampf(p.compThresholdDb, -60, 0);
    comp_.ratio = clampf(p.compRatio, 1, 20);
    comp_.kneeDb = clampf(p.compKneeDb, 0.1f, 24.f);
    comp_.makeupDb = comp_.active() ? clampf(p.compMakeupDb, 0, 24) : 0.f;
    comp_.setTimes(fs_, clampf(p.compAttackMs, 0.1f, 200), clampf(p.compReleaseMs, 10, 2000));
    reverb_.setParams(clampf(p.reverbSize, 0, 1), clampf(p.reverbDamp, 0, 1));
    mix_.setTarget(clampf(p.reverbMix, 0, 1));

    const float dcHz = clampf(p.dcBlockerHz, 0.f, 200.f);
    dcOn_ = dcHz >= 1.f;
    dcCoef_ = dcOn_ ? static_cast<float>(std::exp(-2.0 * kPi * dcHz / fs_)) : 0.f;
    relCoef_ = static_cast<float>(std::exp(-1.0 / (clampf(p.limiterReleaseMs, 10.f, 1000.f) * 0.001 * fs_)));
  }

  // Spectrum bands in dBFS (16 log bands, ~40 Hz..16 kHz); safe to call from the UI thread.
  void spectrum(float* out16) const { spectrum_.copyBands(out16); }
  float gainReductionDb() const { return comp_.grDb; }

  // Interleaved float32, 1 or 2 channels, in place.
  void process(float* buf, size_t frames) {
    for (size_t i = 0; i < frames; ++i) {
      float x[kMaxCh];
      const float g = gain_.next(), ba = bass_.next(), ta = treble_.next(), w = width_.next(),
                  rm = mix_.next();

      for (int c = 0; c < ch_; ++c) {
        float v = buf[i * ch_ + c];
        if (dcOn_) {  // one-pole DC blocker: y = x - x[-1] + R*y[-1]
          float y = v - dcX_[c] + dcCoef_ * dcY_[c];
          dcX_[c] = v; dcY_[c] = y; v = y;
        }
        for (auto& b : st_[c].eq) v = b.process(v);
        // Harmonic bass: saturate the low band, keep only its low harmonics.
        float lo = st_[c].bassSrc.process(v);
        float hb = st_[c].bassClean.process(std::tanh(4.f * lo) * 0.5f);
        // Harmonic treble: saturate the high band, remove the sub-band again.
        float hi = st_[c].trebSrc.process(v);
        float ht = st_[c].trebClean.process(std::tanh(3.f * hi) - hi);
        x[c] = v + ba * hb + ta * ht;
      }

      if (ch_ == 2) {  // mid/side width
        float m = 0.5f * (x[0] + x[1]), s = 0.5f * (x[0] - x[1]) * w;
        x[0] = m + s; x[1] = m - s;
      }

      if (rm > 1e-4f) {  // reverb send = mono sum of the dry signal
        float send = 0.f;
        for (int c = 0; c < ch_; ++c) send += x[c];
        send /= ch_;
        for (int c = 0; c < ch_; ++c) x[c] += rm * reverb_.process(c, send);
      }

      if (comp_.active()) {
        float pk = 0.f;
        for (int c = 0; c < ch_; ++c) pk = std::max(pk, std::fabs(x[c]));
        float cg = comp_.gain(pk);
        for (int c = 0; c < ch_; ++c) x[c] *= cg;
      }

      float peak = 0.f;
      for (int c = 0; c < ch_; ++c) { x[c] *= g; peak = std::max(peak, std::fabs(x[c])); }

      // Simple linked limiter: instant attack, smooth release, hard safety clamp.
      env_ = (peak > env_) ? peak : env_ * relCoef_ + peak * (1.f - relCoef_);
      float lim = env_ > ceiling_ ? ceiling_ / env_ : 1.f;
      for (int c = 0; c < ch_; ++c)
        buf[i * ch_ + c] = clampf(x[c] * lim, -ceiling_, ceiling_);

      float mono = 0.f;
      for (int c = 0; c < ch_; ++c) mono += buf[i * ch_ + c];
      spectrum_.push(mono / ch_);
    }
  }

 private:
  struct ChannelState {
    Biquad eq[kBands], bassSrc, bassClean, trebSrc, trebClean;
    void reset() { for (auto& b : eq) b.reset(); bassSrc.reset(); bassClean.reset();
                   trebSrc.reset(); trebClean.reset(); }
  };

  static float clampf(float v, float lo, float hi) { return std::min(std::max(v, lo), hi); }
  static double clampf(double v, double lo, double hi) { return std::min(std::max(v, lo), hi); }
  void smoothCoef(float c) { gain_.coef = bass_.coef = treble_.coef = width_.coef = mix_.coef = c; }

  double fs_ = 48000;
  int ch_ = 2;
  Params p_;
  ChannelState st_[kMaxCh];
  Smoothed gain_, bass_, treble_, width_, mix_;
  Compressor comp_;
  Reverb reverb_;
  SpectrumAnalyzer spectrum_;
  std::array<float, kMaxCh> dcX_{}, dcY_{};
  bool dcOn_ = false;
  float dcCoef_ = 0.f, env_ = 0.f, relCoef_ = 0.999f, ceiling_ = 0.89f;
};

}  // namespace tonekit
