# Eggiku AI enhance: Real-CUGAN (conservative 2x) running on the phone's GPU through ncnn + Vulkan,
# with a CPU fallback. The prebuilt ncnn library is downloaded the first time this is configured.
cmake_minimum_required(VERSION 3.18.1)
project(eggiku_enhance CXX)

set(NCNN_VERSION 20220729)
set(NCNN_NAME ncnn-${NCNN_VERSION}-android-vulkan)
set(NCNN_ROOT ${CMAKE_CURRENT_BINARY_DIR}/ncnn-download/${NCNN_NAME})
set(NCNN_ZIP ${CMAKE_CURRENT_BINARY_DIR}/ncnn-download/${NCNN_NAME}.zip)

if(NOT EXISTS ${NCNN_ROOT}/${ANDROID_ABI}/lib/cmake/ncnn/ncnnConfig.cmake)
    if(NOT EXISTS ${NCNN_ZIP})
        message(STATUS "Downloading ${NCNN_NAME}")
        file(DOWNLOAD
            https://github.com/Tencent/ncnn/releases/download/${NCNN_VERSION}/${NCNN_NAME}.zip
            ${NCNN_ZIP}
            STATUS NCNN_DOWNLOAD_STATUS
            TLS_VERIFY ON)
        list(GET NCNN_DOWNLOAD_STATUS 0 NCNN_DOWNLOAD_CODE)
        if(NOT NCNN_DOWNLOAD_CODE EQUAL 0)
            file(REMOVE ${NCNN_ZIP})
            message(FATAL_ERROR "Couldn't download ${NCNN_NAME}: ${NCNN_DOWNLOAD_STATUS}")
        endif()
    endif()
    file(ARCHIVE_EXTRACT INPUT ${NCNN_ZIP} DESTINATION ${CMAKE_CURRENT_BINARY_DIR}/ncnn-download)
endif()

set(ncnn_DIR ${NCNN_ROOT}/${ANDROID_ABI}/lib/cmake/ncnn)
find_package(ncnn REQUIRED)

add_library(eggiku_enhance SHARED
    eggiku_enhance.cpp
    realcugan/realcugan.cpp)

target_include_directories(eggiku_enhance PRIVATE realcugan)
target_compile_options(eggiku_enhance PRIVATE -O2 -fno-rtti -fno-exceptions -Wno-unused-variable)
target_link_libraries(eggiku_enhance ncnn jnigraphics android log)
# Pack OpenMP into the library itself, so there's no extra libomp.so to ship
target_link_options(eggiku_enhance PRIVATE -fopenmp -static-openmp)
