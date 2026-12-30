cmake_minimum_required(VERSION 3.22.1)
project(onlyplayer_native LANGUAGES C)

add_subdirectory(windows_media)

add_library(onlyplayer_surface SHARED surface_color_space.c)
target_compile_options(onlyplayer_surface PRIVATE -Wall -Wextra -fvisibility=hidden)
target_link_libraries(onlyplayer_surface PRIVATE android nativewindow)
