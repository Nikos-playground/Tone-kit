#include <jni.h>
#include "tonekit_core.h"

#include <algorithm>
#include <cmath>
#include <cstdio>
#include <string>
#include <vector>

// Params layout (24 floats) must match CaptureService.buildParams().
static tonekit::Engine* g_engine = nullptr;
static int g_ch = 2;

// ---------- Core self-test: proves each effect changes the signal ----------
namespace {
constexpr double kPi = 3.14159265358979323846;

struct Metrics {
  double low = 0, high = 0, side = 0, tail = 0, gr = 0;
  int count = 0, tailCount = 0;
};

tonekit::Params baseParams() {
  tonekit::Params p;
  p.outputGainDb = 0.f;
  p.width = 1.f;
  p.compRatio = 1.f;              // off
  p.compThresholdDb = -18.f;
  p.compAttackMs = 5.f;
  p.compReleaseMs = 100.f;
  p.reverbMix = 0.f;
  p.dcBlockerHz = 25.f;
  p.limiterCeilingDb = -1.f;
  return p;
}

Metrics measure(const tonekit::Params& p) {
  constexpr int kSr = 48000;
  constexpr int kN = kSr / 2;   // 0.5 s
  tonekit::Engine engine;
  engine.prepare(kSr, 2);
  engine.setParams(p);
  engine.reset();

  std::vector<float> buf(static_cast<size_t>(kN) * 2);
  for (int i = 0; i < kN; ++i) {
    const double t = i / static_cast<double>(kSr);
    const double env = (i < kN / 2) ? 1.0 : std::exp(-(i - kN / 2) / (0.02 * kSr));
    const double base = 0.24 * std::sin(2 * kPi * 60 * t) +
                        0.18 * std::sin(2 * kPi * 250 * t) +
                        0.16 * std::sin(2 * kPi * 1000 * t) +
                        0.11 * std::sin(2 * kPi * 4000 * t) +
                        0.09 * std::sin(2 * kPi * 8000 * t);
    const double side = 0.22 * std::sin(2 * kPi * 1000 * t + kPi / 2) * env;
    buf[static_cast<size_t>(i) * 2] = static_cast<float>((base + side) * env);
    buf[static_cast<size_t>(i) * 2 + 1] = static_cast<float>((base - side) * env);
  }

  const double aLow = 1.0 - std::exp(-2 * kPi * 120 / kSr);
  const double aMid = 1.0 - std::exp(-2 * kPi * 1000 / kSr);
  double lp = 0, lpFast = 0;
  Metrics m;
  for (int off = 0; off < kN; off += 256) {
    const int frames = std::min(256, kN - off);
    engine.process(buf.data() + static_cast<size_t>(off) * 2, static_cast<size_t>(frames));
    for (int j = 0; j < frames; ++j) {
      const float l = buf[static_cast<size_t>(off + j) * 2];
      const float r = buf[static_cast<size_t>(off + j) * 2 + 1];
      const double mono = 0.5 * (l + r);
      const double s = 0.5 * (l - r);
      lp += aLow * (mono - lp);
      lpFast += aMid * (mono - lpFast);
      m.low += lp * lp;
      m.high += (mono - lpFast) * (mono - lpFast);
      m.side += s * s;
      ++m.count;
      if (off + j >= kN - 2400) { m.tail += mono * mono; ++m.tailCount; }
    }
    m.gr = std::min(m.gr, static_cast<double>(engine.gainReductionDb()));
  }
  const double n = static_cast<double>(std::max(1, m.count));
  const double tn = static_cast<double>(std::max(1, m.tailCount));
  m.low = std::sqrt(m.low / n);
  m.high = std::sqrt(m.high / n);
  m.side = std::sqrt(m.side / n);
  m.tail = std::sqrt(m.tail / tn);
  return m;
}

double dbRatio(double a, double b) {
  return 20.0 * std::log10(std::max(a, 1e-9) / std::max(b, 1e-9));
}

std::string testReport() {
  const Metrics base = measure(baseParams());

  tonekit::Params p = baseParams();
  p.bassAmount = 0.9f;
  const double bass = dbRatio(measure(p).low, base.low);

  p = baseParams();
  p.trebleAmount = 0.9f;
  const double treble = dbRatio(measure(p).high, base.high);

  p = baseParams();
  p.compRatio = 6.f;
  p.compThresholdDb = -24.f;
  const double comp = -measure(p).gr;

  p = baseParams();
  p.reverbMix = 0.7f;
  p.reverbSize = 0.8f;
  const double reverb = dbRatio(measure(p).tail, base.tail);

  p = baseParams();
  p.width = 1.8f;
  const double width = dbRatio(measure(p).side, base.side);

  char out[256];
  std::snprintf(out, sizeof(out),
                "Çekirdek testi (0.5 sn)\nBas: %+.1f dB | Tiz: %+.1f dB\n"
                "Kompresör: %.1f dB düşüş | Yankı: %+.1f dB kuyruk\n"
                "Stereo genişlik: %+.1f dB yan kanal",
                bass, treble, comp, reverb, width);
  return std::string(out);
}
}  // namespace

extern "C" {

JNIEXPORT void JNICALL Java_com_example_tonekit_NativeFx_create(JNIEnv*, jclass, jint sr, jint ch) {
  delete g_engine;
  g_ch = ch < 1 ? 1 : (ch > 2 ? 2 : ch);
  g_engine = new tonekit::Engine();
  g_engine->prepare(sr, g_ch);
}

JNIEXPORT void JNICALL Java_com_example_tonekit_NativeFx_destroy(JNIEnv*, jclass) {
  delete g_engine;
  g_engine = nullptr;
}

JNIEXPORT void JNICALL Java_com_example_tonekit_NativeFx_reset(JNIEnv*, jclass) {
  if (g_engine) g_engine->reset();
}

JNIEXPORT jstring JNICALL Java_com_example_tonekit_NativeFx_selfTest(JNIEnv* env, jclass) {
  return env->NewStringUTF(testReport().c_str());
}

JNIEXPORT void JNICALL Java_com_example_tonekit_NativeFx_setParams(JNIEnv* env, jclass, jfloatArray arr) {
  if (!g_engine || env->GetArrayLength(arr) < 24) return;
  jfloat* v = env->GetFloatArrayElements(arr, nullptr);
  tonekit::Params p;
  p.outputGainDb = v[0];  p.bassAmount = v[1];  p.bassFreq = v[2];
  p.trebleAmount = v[3];  p.trebleFreq = v[4];  p.width = v[5];
  for (int i = 0; i < 5; ++i) p.eqGainDb[i] = v[6 + i];
  p.compThresholdDb = v[11]; p.compRatio = v[12]; p.compAttackMs = v[13];
  p.compReleaseMs = v[14];   p.compMakeupDb = v[15];
  p.reverbMix = v[16]; p.reverbSize = v[17]; p.reverbDamp = v[18];
  p.limiterCeilingDb = v[19];
  p.compKneeDb = v[20]; p.dcBlockerHz = v[21]; p.limiterReleaseMs = v[22];
  // v[23] reserved for future use.
  g_engine->setParams(p);
  env->ReleaseFloatArrayElements(arr, v, JNI_ABORT);
}

// Interleaved float32, in place. Call only from the audio thread (same thread as setParams).
JNIEXPORT void JNICALL Java_com_example_tonekit_NativeFx_process(JNIEnv* env, jclass, jfloatArray buf, jint frames) {
  if (!g_engine || frames <= 0 || env->GetArrayLength(buf) < frames * g_ch) return;
  jfloat* p = static_cast<jfloat*>(env->GetPrimitiveArrayCritical(buf, nullptr));
  if (!p) return;
  g_engine->process(p, static_cast<size_t>(frames));
  env->ReleasePrimitiveArrayCritical(buf, p, 0);
}

}  // extern "C"
