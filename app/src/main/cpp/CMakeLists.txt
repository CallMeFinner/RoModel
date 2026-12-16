cmake_minimum_required(VERSION 3.22.1)

project("romodel_native" LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

add_library(
    romodel_native
    SHARED
    romodel_native.cpp
)

target_compile_options(
    romodel_native
    PRIVATE
    -Wall
    -Wextra
    -Wno-unused-parameter
    $<$<CONFIG:Release>:-O3>
    $<$<CONFIG:Release>:-ffast-math>
)

find_library(
    log-lib
    log
)

find_library(
    android-lib
    android
)

target_link_libraries(
    romodel_native
    ${log-lib}
    ${android-lib}
)

# 16 KB page-size alignment (required on newer Android devices / Google Play)
target_link_options(romodel_native PRIVATE -Wl,-z,max-page-size=16384)
