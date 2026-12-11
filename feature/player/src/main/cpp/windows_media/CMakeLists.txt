cmake_minimum_required(VERSION 3.22.1)
project(onlyplayer_windows_media LANGUAGES C)

include(ExternalProject)

if(CMAKE_HOST_WIN32)
    find_package(Git REQUIRED)
    get_filename_component(git_bin "${GIT_EXECUTABLE}" DIRECTORY)
    find_program(ffmpeg_bash NAMES bash.exe
        HINTS "${git_bin}/../usr/bin" "${git_bin}/../../usr/bin"
        NO_DEFAULT_PATH REQUIRED)
    set(exe_suffix ".exe")
else()
    find_program(ffmpeg_bash NAMES bash REQUIRED)
endif()

set(ndk_bin "${CMAKE_ANDROID_NDK}/toolchains/llvm/prebuilt/${ANDROID_HOST_TAG}/bin")
set(ndk_make "${CMAKE_ANDROID_NDK}/prebuilt/${ANDROID_HOST_TAG}/bin/make${exe_suffix}")
set(ffmpeg_script "${CMAKE_CURRENT_LIST_DIR}/configure_ffmpeg.sh")
set(ffmpeg_prefix "${CMAKE_CURRENT_BINARY_DIR}/ffmpeg")
set(ffmpeg_install "${ffmpeg_prefix}/install")
set(ffmpeg_libraries
    "${ffmpeg_install}/lib/libavformat.a"
    "${ffmpeg_install}/lib/libavcodec.a"
    "${ffmpeg_install}/lib/libswscale.a"
    "${ffmpeg_install}/lib/libswresample.a"
    "${ffmpeg_install}/lib/libavutil.a")

ExternalProject_Add(windows_media_ffmpeg
    URL "https://ffmpeg.org/releases/ffmpeg-9.0.1.tar.xz"
    URL_HASH SHA256=cf38e0e28c7e5605942c4a77755349b0145804a397af37eb1fb4c77cb237f635
    PREFIX "${ffmpeg_prefix}"
    INSTALL_DIR "${ffmpeg_install}"
    BUILD_IN_SOURCE TRUE
    CONFIGURE_COMMAND "${ffmpeg_bash}" "${ffmpeg_script}" configure "${ndk_bin}"
        "${ANDROID_ABI}" "${ANDROID_PLATFORM_LEVEL}" "<INSTALL_DIR>"
    BUILD_COMMAND "${ffmpeg_bash}" "${ffmpeg_script}" build "${ndk_bin}" "${ndk_make}"
    BUILD_BYPRODUCTS ${ffmpeg_libraries}
    INSTALL_COMMAND "")
ExternalProject_Add_StepDependencies(windows_media_ffmpeg configure "${ffmpeg_script}")

add_library(onlyplayer_windows_media SHARED windows_media_decoder.c windows_media_thumbnail.c)
add_dependencies(onlyplayer_windows_media windows_media_ffmpeg)
target_include_directories(onlyplayer_windows_media PRIVATE "${ffmpeg_install}/include")
target_compile_options(onlyplayer_windows_media PRIVATE -Wall -Wextra -fvisibility=hidden)
target_link_options(onlyplayer_windows_media PRIVATE -Wl,--exclude-libs,ALL)
target_link_libraries(onlyplayer_windows_media PRIVATE ${ffmpeg_libraries} android log m)
