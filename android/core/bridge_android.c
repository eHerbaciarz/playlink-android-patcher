#include <jni.h>
#include "_cgo_export.h"

JNIEXPORT jint JNICALL Java_pl_playlink_patcher_Engine_transform(JNIEnv *env, jclass cls, jstring path, jint kind) {
    const char *name = (*env)->GetStringUTFChars(env, path, NULL);
    if (!name) return -1;
    int result = transformFile((char *)name, kind);
    (*env)->ReleaseStringUTFChars(env, path, name);
    return result;
}
