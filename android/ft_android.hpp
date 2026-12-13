#pragma once
#include <jni.h>
#include <algorithm>
#include <cmath>
#include <cstdio>
#include <cstring>
#include <string>

namespace ft {
namespace android_detail {
// The Java host owns the event loop. Never retain a JNI local reference past draw().
struct Frame {
    JNIEnv* env;
    jobject host;
    jmethodID emit;
    std::string action;
    std::string edit;
    float amount;
    int disabled=0;
};
inline thread_local Frame* current=nullptr;

inline std::string bytes(JNIEnv* env,jbyteArray a) {
    if (!a) return {};
    std::string str(env->GetArrayLength(a),'\0');
    env->GetByteArrayRegion(a,0,str.size(),reinterpret_cast<jbyte*>(str.data()));
    return str;
}
inline jbyteArray utf8(JNIEnv* env,const char* s) {
    auto n=static_cast<jsize>(std::strlen(s));
    auto data=env->NewByteArray(n);
    if (data) env->SetByteArrayRegion(data,0,n,reinterpret_cast<const jbyte*>(s));
    return data;
}
inline bool consume(const char* label) {
    if (!current || current->disabled || !label || !*label || current->action!=label) return false;
    current->action.clear();
    return true;
}
enum Kind { Heading, Text, Check, Slider, Button, Field, Divider, Progress, Toast };
inline void item(Kind kind,const char* label,float amount=0,const char* value="") {
    if (!current) return;
    auto& f=*current;
    auto* env=f.env;
    if (env->ExceptionCheck()) return;
    auto name=utf8(env,label?label:"");
    if (!name) return;
    auto data=utf8(env,value);
    if (data) {
        env->CallVoidMethod(f.host,f.emit,jint(kind),name,amount,data,jboolean(!f.disabled));
        env->DeleteLocalRef(data);
    }
    env->DeleteLocalRef(name);
}
inline void draw(JNIEnv* env,jobject host,jbyteArray action,jfloat amount,jbyteArray value,void (*ui)()) {
    auto cls=env->GetObjectClass(host);
    auto emit=env->GetMethodID(cls,"emit","(I[BF[BZ)V");
    if (!emit) return;
    Frame frame{env,host,emit,bytes(env,action),bytes(env,value),amount};
    auto* saved=current;
    current=&frame;
    try { ui(); }
    catch (...) {
        if (!env->ExceptionCheck())
            env->ThrowNew(env->FindClass("java/lang/RuntimeException"),"FT Android UI callback failed");
    }
    current=saved;
}
} // namespace android_detail

inline void begin() {}
inline void end() {}
inline void heading(const char* s) { android_detail::item(android_detail::Heading,s); }
inline void text(const char* s) { android_detail::item(android_detail::Text,s); }
inline void text_wrapped(const char* s) { text(s); }
inline void separator() { android_detail::item(android_detail::Divider,""); }
inline void begin_disabled() { if (android_detail::current) ++android_detail::current->disabled; }
inline void end_disabled() {
    auto* f=android_detail::current;
    if (f && f->disabled) --f->disabled;
}
inline bool button(const char* label) {
    android_detail::item(android_detail::Button,label);
    return android_detail::consume(label);
}
inline bool checkbox(const char* label,bool* checked) {
    if (!checked) return false;
    bool before=*checked;
    if (android_detail::consume(label)) *checked=android_detail::current->amount!=0;
    android_detail::item(android_detail::Check,label,*checked);
    return before!=*checked;
}
inline bool slider_float(const char* label,float* value,float low,float high) {
    if (!value) return false;
    if (low>high) std::swap(low,high);
    float before=*value;
    if (android_detail::consume(label))
        *value=low+(high-low)*std::clamp(android_detail::current->amount,0.f,1.f);
    float position=high==low?0:std::clamp((*value-low)/(high-low),0.f,1.f);
    char formatted[48];
    std::snprintf(formatted,sizeof(formatted),"%.2f",*value);
    android_detail::item(android_detail::Slider,label,position,formatted);
    return *value!=before;
}
enum class InputFlags { Default, CharsDecimal };
inline bool input(const char* label,char* buffer,int capacity,InputFlags flags=InputFlags::Default) {
    if (!buffer || capacity<1) return false;
    bool changed=false;
    if (android_detail::consume(label)) {
        const auto& edit=android_detail::current->edit;
        size_t n=std::min(edit.size(),size_t(capacity-1));
        while (n && n<edit.size() && (edit[n]&0xc0)==0x80) --n;
        changed=edit.compare(0,n,buffer)!=0;
        std::memcpy(buffer,edit.data(),n);
        buffer[n]=0;
    }
    android_detail::item(android_detail::Field,label,flags==InputFlags::CharsDecimal?1.f:0.f,buffer);
    return changed;
}
inline void progress_bar(float fraction,const char* label="") {
    android_detail::item(android_detail::Progress,label,std::clamp(fraction,0.f,1.f));
}
inline void toast_success(const char* message) { android_detail::item(android_detail::Toast,message); }
} // namespace ft

#define FT_ANDROID_APP(callback) \
extern "C" JNIEXPORT void JNICALL Java_dev_ft_FtActivity_drawNative( \
    JNIEnv* env,jobject host,jbyteArray key,jfloat amount,jbyteArray data) { \
    ft::android_detail::draw(env,host,key,amount,data,callback); \
}
