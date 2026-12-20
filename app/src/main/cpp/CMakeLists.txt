cmake_minimum_required(VERSION 3.22.1)
project("fluent_audio")

add_library(
    fluent_audio
    SHARED
    fluent_native_audio.cpp
)

find_library(log-lib log)
find_library(aaudio-lib aaudio)
find_library(opensles-lib OpenSLES)

target_compile_features(fluent_audio PRIVATE cxx_std_17)
target_compile_options(fluent_audio PRIVATE -O2 -Wall)

target_link_libraries(
    fluent_audio
    ${aaudio-lib}
    ${opensles-lib}
    ${log-lib}
)
