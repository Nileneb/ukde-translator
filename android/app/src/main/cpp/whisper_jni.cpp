#include <jni.h>
#include <android/log.h>

#include <algorithm>
#include <string>

#include "third_party/whisper.cpp/include/whisper.h"

#define LOG_TAG "WhisperNative"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

extern "C" JNIEXPORT jlong JNICALL
Java_games_linn_translator_engine_WhisperEngine_nativeInit(JNIEnv* env, jclass, jstring jpath) {
  const char* path = env->GetStringUTFChars(jpath, nullptr);
  whisper_context_params cp = whisper_context_default_params();
  cp.use_gpu = false;
  whisper_context* ctx = whisper_init_from_file_with_params(path, cp);
  if (!ctx) {
    std::string msg = std::string("whisper init failed: ") + path;
    LOGE("%s", msg.c_str());
    env->ReleaseStringUTFChars(jpath, path);
    env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), msg.c_str());
    return 0;
  }
  env->ReleaseStringUTFChars(jpath, path);
  return reinterpret_cast<jlong>(ctx);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_games_linn_translator_engine_WhisperEngine_nativeTranscribe(
    JNIEnv* env, jclass, jlong handle, jfloatArray jpcm, jstring jlang, jint threads) {
  auto* ctx = reinterpret_cast<whisper_context*>(handle);
  const char* lang = env->GetStringUTFChars(jlang, nullptr);
  jfloat* pcm = env->GetFloatArrayElements(jpcm, nullptr);
  const jsize n = env->GetArrayLength(jpcm);

  whisper_full_params p = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
  p.n_threads = threads;
  p.language = lang;
  p.translate = false;
  p.no_context = true;
  p.no_timestamps = true;
  p.single_segment = false;
  p.print_progress = false;
  p.print_realtime = false;
  p.print_timestamps = false;
  p.print_special = false;
  p.suppress_blank = true;
  // WHY: the encoder otherwise always processes a 30 s window; sizing it to the clip cuts
  // short-utterance latency several-fold at ~1pt WER cost (models/eval_stt.py --adaptive-ctx).
  p.audio_ctx = std::min(1500, static_cast<int>(n / 16000.0f * 50) + 128);

  const int rc = whisper_full(ctx, p, pcm, n);
  env->ReleaseFloatArrayElements(jpcm, pcm, JNI_ABORT);
  env->ReleaseStringUTFChars(jlang, lang);
  if (rc != 0) {
    env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), "whisper_full failed");
    return nullptr;
  }

  // WHY: a multibyte Cyrillic char can be split across segments; join raw bytes before decoding.
  std::string text;
  for (int i = 0; i < whisper_full_n_segments(ctx); ++i) text += whisper_full_get_segment_text(ctx, i);
  jbyteArray out = env->NewByteArray(static_cast<jsize>(text.size()));
  env->SetByteArrayRegion(out, 0, static_cast<jsize>(text.size()), reinterpret_cast<const jbyte*>(text.data()));
  return out;
}

extern "C" JNIEXPORT void JNICALL
Java_games_linn_translator_engine_WhisperEngine_nativeFree(JNIEnv*, jclass, jlong handle) {
  whisper_free(reinterpret_cast<whisper_context*>(handle));
}
