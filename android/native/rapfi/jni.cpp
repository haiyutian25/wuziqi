#include <jni.h>

#include <algorithm>
#include <cstring>
#include <filesystem>
#include <iostream>
#include <mutex>
#include <streambuf>
#include <string>
#include <vector>

#include "command/command.h"
#include "core/version.h"
#include "search/searchengine.h"

/// Implemented in command/gomocup.cpp (one protocol iteration).
extern "C" bool rapfi_protocol_once();

namespace {

/// 把一条命令喂给引擎的 std::cin。
class StringInputBuf : public std::streambuf
{
public:
    void set(std::string data)
    {
        data_ = std::move(data);
        pos_  = 0;
    }

protected:
    int_type underflow() override
    {
        if (pos_ >= data_.size())
            return traits_type::eof();
        return traits_type::to_int_type(data_[pos_]);
    }

    int_type uflow() override
    {
        if (pos_ >= data_.size())
            return traits_type::eof();
        return traits_type::to_int_type(data_[pos_++]);
    }

    std::streamsize xsgetn(char *dst, std::streamsize n) override
    {
        const size_t available = data_.size() - pos_;
        const size_t count     = std::min<size_t>(available, static_cast<size_t>(n));
        std::memcpy(dst, data_.data() + pos_, count);
        pos_ += count;
        return static_cast<std::streamsize>(count);
    }

private:
    std::string data_;
    size_t      pos_ = 0;
};

/// 收集引擎输出，按行存起来（搜索线程也会写）。
class LineOutputBuf : public std::streambuf
{
public:
    void clear()
    {
        std::lock_guard<std::mutex> lock(mutex_);
        current_.clear();
        lines_.clear();
    }

    std::vector<std::string> take()
    {
        std::lock_guard<std::mutex> lock(mutex_);
        if (!current_.empty())
            flushLineLocked();
        std::vector<std::string> lines;
        lines.swap(lines_);
        return lines;
    }

protected:
    int_type overflow(int_type ch) override
    {
        if (ch != traits_type::eof()) {
            std::lock_guard<std::mutex> lock(mutex_);
            current_.push_back(static_cast<char>(ch));
            if (ch == '\n')
                flushLineLocked();
        }
        return ch;
    }

    std::streamsize xsputn(const char *src, std::streamsize n) override
    {
        std::lock_guard<std::mutex> lock(mutex_);
        for (std::streamsize i = 0; i < n; i++) {
            current_.push_back(src[i]);
            if (src[i] == '\n')
                flushLineLocked();
        }
        return n;
    }

    int sync() override { return 0; }

private:
    void flushLineLocked()
    {
        if (!current_.empty() && current_.back() == '\r')
            current_.pop_back();
        if (!current_.empty())
            lines_.push_back(current_);
        current_.clear();
    }

    std::mutex               mutex_;
    std::string              current_;
    std::vector<std::string> lines_;
};

StringInputBuf             g_input;
LineOutputBuf              g_output;
std::streambuf            *g_originalIn  = nullptr;
std::streambuf            *g_originalOut = nullptr;
bool                       g_streamsInstalled = false;
std::mutex                 g_execMutex;

void installStreams()
{
    if (g_streamsInstalled)
        return;
    g_originalIn       = std::cin.rdbuf(&g_input);
    g_originalOut      = std::cout.rdbuf(&g_output);
    g_streamsInstalled = true;
}

void restoreStreams()
{
    if (!g_streamsInstalled)
        return;
    std::cin.rdbuf(g_originalIn);
    std::cout.rdbuf(g_originalOut);
    g_streamsInstalled = false;
}

std::string joinLines(const std::vector<std::string> &lines)
{
    std::string joined;
    for (size_t i = 0; i < lines.size(); i++) {
        if (i > 0)
            joined.push_back('\n');
        joined += lines[i];
    }
    return joined;
}

}  // namespace

extern "C" JNIEXPORT jboolean JNICALL
Java_com_jasmine_data_engine_RapfiNative_nativeInit(JNIEnv *env, jclass, jstring configPath)
{
    std::lock_guard<std::mutex> lock(g_execMutex);
    installStreams();

    const char *path = env->GetStringUTFChars(configPath, nullptr);
    if (path == nullptr)
        return JNI_FALSE;

    Command::configPath          = std::filesystem::path(path);
    Command::allowInternalConfig = false;
    env->ReleaseStringUTFChars(configPath, path);

    return Command::loadConfig() ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_jasmine_data_engine_RapfiNative_nativeExec(JNIEnv *env, jclass, jstring command)
{
    std::lock_guard<std::mutex> lock(g_execMutex);
    installStreams();

    const char *raw = env->GetStringUTFChars(command, nullptr);
    if (raw == nullptr)
        return env->NewStringUTF("");
    std::string text(raw);
    env->ReleaseStringUTFChars(command, raw);

    g_output.clear();
    g_input.set(text + "\n");
    rapfi_protocol_once();
    // BOARD starts an async search; wait here so the caller gets the final move line.
    Search::Engine.waitForIdle();

    return env->NewStringUTF(joinLines(g_output.take()).c_str());
}

extern "C" JNIEXPORT void JNICALL
Java_com_jasmine_data_engine_RapfiNative_nativeStop(JNIEnv *, jclass)
{
    Search::Engine.stopThinking();
}

extern "C" JNIEXPORT void JNICALL
Java_com_jasmine_data_engine_RapfiNative_nativeRelease(JNIEnv *, jclass)
{
    std::lock_guard<std::mutex> lock(g_execMutex);
    Search::Engine.stopThinking();
    Search::Engine.waitForIdle();
    Search::Engine.setNumThreads(0);
    restoreStreams();
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_jasmine_data_engine_RapfiNative_nativeVersion(JNIEnv *env, jclass)
{
    return env->NewStringUTF(getVersionInfo().c_str());
}
