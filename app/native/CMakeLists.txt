cmake_minimum_required(VERSION 3.22)
project(agentchat LANGUAGES C CXX)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)
foreach(option BUILD_SHARED_LIBS GGML_NATIVE GGML_OPENMP GGML_METAL GGML_BLAS
               LLAMA_BUILD_COMMON LLAMA_BUILD_TESTS LLAMA_BUILD_TOOLS LLAMA_BUILD_EXAMPLES
               LLAMA_BUILD_SERVER LLAMA_BUILD_APP LLAMA_OPENSSL)
    set(${option} OFF CACHE BOOL "" FORCE)
endforeach()
# Audio transcription only: libmtmd without the ffmpeg video decoder.
set(LLAMA_BUILD_MTMD ON CACHE BOOL "" FORCE)
set(MTMD_VIDEO OFF CACHE BOOL "" FORCE)

add_subdirectory("${LLAMA_DIR}" llama EXCLUDE_FROM_ALL)
add_library(agentchat SHARED chat.cpp)
target_link_libraries(agentchat PRIVATE mtmd)
if(ANDROID)
    target_link_libraries(agentchat PRIVATE log)
    target_link_options(agentchat PRIVATE -Wl,--exclude-libs,ALL -Wl,-z,max-page-size=16384)
else()
    find_package(JNI REQUIRED)
    target_include_directories(agentchat PRIVATE ${JNI_INCLUDE_DIRS})
endif()
