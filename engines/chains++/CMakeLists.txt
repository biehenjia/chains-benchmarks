cmake_minimum_required(VERSION 3.16)
project(chainspp_bench_dump CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

if(NOT CMAKE_BUILD_TYPE)
    set(CMAKE_BUILD_TYPE Release)
endif()

find_package(SymEngine CONFIG REQUIRED
    HINTS /opt/homebrew/lib/cmake/symengine)

set(CHAINSPP_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/../../../chains++"
    CACHE PATH "Path to chains++ source root")
set(CHAINSPP_LIB "${CHAINSPP_ROOT}/.build-mod/libchains.a"
    CACHE FILEPATH "Path to prebuilt libchains.a")

add_executable(bench_dump bench_dump.cpp)
target_include_directories(bench_dump PRIVATE
    ${CHAINSPP_ROOT}/include
    ${SYMENGINE_INCLUDE_DIRS})
target_link_libraries(bench_dump PRIVATE
    ${CHAINSPP_LIB}
    ${SYMENGINE_LIBRARIES})

# Put the output binary next to the source (matches STATUS.md's expectation).
set_target_properties(bench_dump PROPERTIES
    RUNTIME_OUTPUT_DIRECTORY ${CMAKE_CURRENT_SOURCE_DIR})
