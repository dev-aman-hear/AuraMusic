#include <jni.h>
#include <dlfcn.h>
#include <stdint.h>
#include <string.h>

// LibVLC audio callbacks. Only the numeric stream ID crosses the native lifetime
// boundary. A late callback cannot retain a player or a released AudioTrack.
static JavaVM *vm;
static jclass sink;
static jmethodID callback;

static int event(void *id, int op, const void *samples, unsigned frames) {
    JNIEnv *env = NULL;
    int attach = (*vm)->GetEnv(vm, (void **)&env, JNI_VERSION_1_6) == JNI_EDETACHED;
    if (attach && (*vm)->AttachCurrentThread(vm, &env, NULL) != JNI_OK) return 0;
    if (!env) return 0;
    jobject data = samples ? (*env)->NewDirectByteBuffer(env, (void *)samples, (jlong)frames * 8) : NULL;
    int result = (*env)->CallStaticIntMethod(env, sink, callback, (jlong)(uintptr_t)id, op, data, (jint)frames);
    if ((*env)->ExceptionCheck(env)) {
        (*env)->ExceptionDescribe(env);
        (*env)->ExceptionClear(env);
        result = 0;
    }
    if (data) (*env)->DeleteLocalRef(env, data);
    if (attach) (*vm)->DetachCurrentThread(vm);
    return result;
}
static int setup(void **id, char *format, unsigned *rate, unsigned *channels) {
    memcpy(format, "FL32", 4);
    *channels = 2;
    *rate = event(*id, 0, NULL, *rate);
    return *rate ? 0 : -1;
}
static void play(void *id, const void *data, unsigned n, int64_t pts) { event(id, 1, data, n); }
static void pause_audio(void *id, int64_t pts) { event(id, 2, NULL, 0); }
static void resume_audio(void *id, int64_t pts) { event(id, 3, NULL, 0); }
static void flush(void *id, int64_t pts) { event(id, 4, NULL, 0); }
static void drain(void *id) { event(id, 5, NULL, 0); }
static void cleanup(void *id) { event(id, 6, NULL, 0); }

JNIEXPORT jboolean JNICALL Java_com_aman_auramusic_playback_VlcPcm_install(
    JNIEnv *env, jclass cls, jlong player, jlong id) {
    static void *lib;
    if (!player) return JNI_FALSE;
    if (!lib) lib = dlopen("libvlc.so", RTLD_NOW);
    if (!lib) return JNI_FALSE;
    void (*set_callbacks)(void *, typeof(play)*, typeof(pause_audio)*, typeof(resume_audio)*,
        typeof(flush)*, typeof(drain)*, void *) = dlsym(lib, "libvlc_audio_set_callbacks");
    void (*set_format)(void *, typeof(setup)*, typeof(cleanup)*) =
        dlsym(lib, "libvlc_audio_set_format_callbacks");
    if (!set_callbacks || !set_format) return JNI_FALSE;
    if (!sink) {
        (*env)->GetJavaVM(env, &vm);
        sink = (*env)->NewGlobalRef(env, cls);
        callback = (*env)->GetStaticMethodID(env, cls, "dispatch", "(JILjava/nio/ByteBuffer;I)I");
    }
    if (!callback) return JNI_FALSE;
    void *mp = (void *)(uintptr_t)player;
    set_callbacks(mp, play, pause_audio, resume_audio, flush, drain, (void *)(uintptr_t)id);
    set_format(mp, setup, cleanup);
    return JNI_TRUE;
}
