cmake_minimum_required(VERSION 3.22.1)
project(levyrajs C)

set(QUICKJS_NG_DIR ${CMAKE_CURRENT_SOURCE_DIR}/../../../../../third_party/quickjs-ng)

add_library(levyrajs SHARED
    levyra_js_jni.c
    ${QUICKJS_NG_DIR}/quickjs-amalgam.c
)
target_include_directories(levyrajs PRIVATE ${QUICKJS_NG_DIR})
target_compile_definitions(levyrajs PRIVATE _GNU_SOURCE NDEBUG)
target_compile_options(levyrajs PRIVATE -O2 -fvisibility=hidden -ffunction-sections -fdata-sections -w)
target_link_options(levyrajs PRIVATE -Wl,--gc-sections -Wl,-z,max-page-size=16384)
target_link_libraries(levyrajs PRIVATE m)
