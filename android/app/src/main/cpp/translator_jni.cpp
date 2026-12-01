#include <jni.h>
#include <android/log.h>

#include <memory>
#include <string>
#include <vector>

#include <ctranslate2/translator.h>
#include <sentencepiece_processor.h>

#define LOG_TAG "TranslatorNative"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

struct Engine {
  std::unique_ptr<ctranslate2::Translator> model;
  sentencepiece::SentencePieceProcessor src;
  sentencepiece::SentencePieceProcessor tgt;
  std::string source_prefix;
};

// WHY: JNI's *StringUTF* use "modified UTF-8" which mangles 4-byte chars (emoji); raw bytes keep real UTF-8.
std::string from_bytes(JNIEnv* env, jbyteArray a) {
  const jsize len = env->GetArrayLength(a);
  std::string out(static_cast<size_t>(len), '\0');
  env->GetByteArrayRegion(a, 0, len, reinterpret_cast<jbyte*>(out.data()));
  return out;
}

jbyteArray to_bytes(JNIEnv* env, const std::string& s) {
  jbyteArray a = env->NewByteArray(static_cast<jsize>(s.size()));
  env->SetByteArrayRegion(a, 0, static_cast<jsize>(s.size()), reinterpret_cast<const jbyte*>(s.data()));
  return a;
}

std::string to_std(JNIEnv* env, jstring s) {
  const char* c = env->GetStringUTFChars(s, nullptr);
  std::string out(c);
  env->ReleaseStringUTFChars(s, c);
  return out;
}

void throw_java(JNIEnv* env, const std::string& msg) {
  LOGE("%s", msg.c_str());
  env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), msg.c_str());
}

}  // namespace

extern "C" JNIEXPORT jlong JNICALL
Java_games_linn_translator_engine_TranslatorEngine_nativeCreate(
    JNIEnv* env, jclass, jstring jdir, jstring jprefix, jint threads) {
  const std::string dir = to_std(env, jdir);
  try {
    auto e = std::make_unique<Engine>();
    ctranslate2::models::ModelLoader loader(dir);
    loader.device = ctranslate2::Device::CPU;
    loader.compute_type = ctranslate2::ComputeType::INT8;
    ctranslate2::ReplicaPoolConfig cfg;
    cfg.num_threads_per_replica = static_cast<size_t>(threads);
    e->model = std::make_unique<ctranslate2::Translator>(loader, cfg);

    for (auto [proc, file] : {std::pair{&e->src, "/source.spm"}, std::pair{&e->tgt, "/target.spm"}}) {
      auto status = proc->Load(dir + file);
      if (!status.ok()) throw std::runtime_error("spm load " + dir + file + ": " + status.ToString());
    }
    if (jprefix) e->source_prefix = to_std(env, jprefix);
    return reinterpret_cast<jlong>(e.release());
  } catch (const std::exception& ex) {
    throw_java(env, "load " + dir + ": " + ex.what());
    return 0;
  }
}

extern "C" JNIEXPORT jobjectArray JNICALL
Java_games_linn_translator_engine_TranslatorEngine_nativeTranslate(
    JNIEnv* env, jclass, jlong handle, jobjectArray jsentences, jint beam) {
  auto* e = reinterpret_cast<Engine*>(handle);
  const jsize n = env->GetArrayLength(jsentences);
  try {
    std::vector<std::vector<std::string>> batch(n);
    for (jsize i = 0; i < n; ++i) {
      auto js = static_cast<jbyteArray>(env->GetObjectArrayElement(jsentences, i));
      auto& toks = batch[i];
      if (!e->source_prefix.empty()) toks.push_back(e->source_prefix);
      std::vector<std::string> pieces;
      e->src.Encode(from_bytes(env, js), &pieces);
      toks.insert(toks.end(), pieces.begin(), pieces.end());
      // WHY: Marian was trained with </s> terminating every source; omitting it degrades output.
      toks.emplace_back("</s>");
      env->DeleteLocalRef(js);
    }

    ctranslate2::TranslationOptions opt;
    opt.beam_size = static_cast<size_t>(beam);
    opt.max_decoding_length = 256;
    auto results = e->model->translate_batch(batch, opt, /*max_batch_size=*/16);

    jobjectArray out = env->NewObjectArray(n, env->FindClass("[B"), nullptr);
    for (jsize i = 0; i < n; ++i) {
      std::string text;
      e->tgt.Decode(results[i].output(), &text);
      jbyteArray jt = to_bytes(env, text);
      env->SetObjectArrayElement(out, i, jt);
      env->DeleteLocalRef(jt);
    }
    return out;
  } catch (const std::exception& ex) {
    throw_java(env, std::string("translate: ") + ex.what());
    return nullptr;
  }
}

extern "C" JNIEXPORT void JNICALL
Java_games_linn_translator_engine_TranslatorEngine_nativeDestroy(JNIEnv*, jclass, jlong handle) {
  delete reinterpret_cast<Engine*>(handle);
}
