cmake_minimum_required(VERSION 3.22)
project(translator_native CXX C)

set(CMAKE_CXX_STANDARD 17)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
# WHY: CT2 unset()s the normal variable after adding ruy; a cache entry survives that.
set(CMAKE_POSITION_INDEPENDENT_CODE ON CACHE BOOL "" FORCE)

# CTranslate2: int8 GEMM via ruy on ARM64; its own thread pool instead of OpenMP.
set(WITH_MKL OFF CACHE BOOL "" FORCE)
set(WITH_RUY ON CACHE BOOL "" FORCE)
set(OPENMP_RUNTIME NONE CACHE STRING "" FORCE)
set(BUILD_CLI OFF CACHE BOOL "" FORCE)
set(BUILD_TESTS OFF CACHE BOOL "" FORCE)
# WHY: without dispatch CT2 compiles its elementwise kernels without USE_NEON -> scalar code, ~10x slower on ARM.
set(ENABLE_CPU_DISPATCH ON CACHE BOOL "" FORCE)
# WHY: bionic lacks pthread_setaffinity_np; apply our Android fixes to the pinned submodule (idempotent).
set(CT2_DIR ${CMAKE_CURRENT_SOURCE_DIR}/third_party/CTranslate2)
foreach(patch ${CMAKE_CURRENT_SOURCE_DIR}/patches/ctranslate2-android.patch)
  execute_process(COMMAND git apply --reverse --check ${patch} WORKING_DIRECTORY ${CT2_DIR}
                  RESULT_VARIABLE already_applied OUTPUT_QUIET ERROR_QUIET)
  if(NOT already_applied EQUAL 0)
    execute_process(COMMAND git apply ${patch} WORKING_DIRECTORY ${CT2_DIR} RESULT_VARIABLE rc)
    if(NOT rc EQUAL 0)
      message(FATAL_ERROR "failed to apply ${patch}")
    endif()
  endif()
endforeach()
add_subdirectory(third_party/CTranslate2 EXCLUDE_FROM_ALL)

set(SPM_ENABLE_TCMALLOC OFF CACHE BOOL "" FORCE)
set(SPM_ENABLE_SHARED OFF CACHE BOOL "" FORCE)
add_subdirectory(third_party/sentencepiece EXCLUDE_FROM_ALL)

set(WHISPER_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
# WHY: dotprod/fp16 roughly double whisper speed; SIGILLs on pure Cortex-A53 phones (pre-ARMv8.2), accepted for now.
set(GGML_CPU_ARM_ARCH "armv8.2-a+dotprod+fp16" CACHE STRING "" FORCE)
add_subdirectory(third_party/whisper.cpp EXCLUDE_FROM_ALL)

add_library(native SHARED translator_jni.cpp whisper_jni.cpp)
target_include_directories(native PRIVATE third_party/sentencepiece/src)
target_link_libraries(native PRIVATE ctranslate2 sentencepiece-static whisper android log)
target_compile_options(native PRIVATE -O3)
target_link_options(native PRIVATE -Wl,--gc-sections -Wl,-z,max-page-size=16384)
