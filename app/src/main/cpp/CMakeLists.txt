cmake_minimum_required(VERSION 3.22.1)

project(keepaccount_ocr LANGUAGES C CXX)

find_package(OpenCV REQUIRED CONFIG)

add_library(ncnn SHARED IMPORTED)
set_target_properties(
    ncnn
    PROPERTIES
    IMPORTED_LOCATION "${CMAKE_CURRENT_SOURCE_DIR}/../jniLibs/${ANDROID_ABI}/libncnn.so"
    INTERFACE_INCLUDE_DIRECTORIES "${CMAKE_CURRENT_SOURCE_DIR}/include/ncnn"
)

add_library(
    keepaccount_ocr
    SHARED
    ocr_jni.cpp
    ppocrv5.cpp
)

find_library(android-lib android)
find_library(jnigraphics-lib jnigraphics)
find_library(log-lib log)

target_compile_options(keepaccount_ocr PRIVATE -Wall -Wextra -Wno-unused-parameter)
target_link_options(keepaccount_ocr PRIVATE "-Wl,-z,max-page-size=16384")
target_link_libraries(
    keepaccount_ocr
    ncnn
    OpenCV::opencv_java4
    ${android-lib}
    ${jnigraphics-lib}
    ${log-lib}
)
