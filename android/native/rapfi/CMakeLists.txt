cmake_minimum_required(VERSION 3.18)
project(rapfi_jni CXX C)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

if(NOT RAPFI_DIR)
    message(FATAL_ERROR "RAPFI_DIR must point at the Rapfi source repository root (the one containing Rapfi/)")
endif()

add_subdirectory(${RAPFI_DIR}/Rapfi/external/cpptoml cpptoml)
add_subdirectory(${RAPFI_DIR}/Rapfi/external/cxxopts cxxopts)
add_subdirectory(${RAPFI_DIR}/Rapfi/external/lz4 lz4)
add_subdirectory(${RAPFI_DIR}/Rapfi/external/simde simde)

set(RAPFI_SOURCES
    ${RAPFI_DIR}/Rapfi/command/argutils.cpp
    ${RAPFI_DIR}/Rapfi/command/benchmark.cpp
    ${RAPFI_DIR}/Rapfi/command/command.cpp
    ${RAPFI_DIR}/Rapfi/command/dbcommand.cpp
    ${RAPFI_DIR}/Rapfi/command/gomocup.cpp
    ${RAPFI_DIR}/Rapfi/core/compressor.cpp
    ${RAPFI_DIR}/Rapfi/core/hash.cpp
    ${RAPFI_DIR}/Rapfi/core/iohelper.cpp
    ${RAPFI_DIR}/Rapfi/core/utils.cpp
    ${RAPFI_DIR}/Rapfi/core/platform.cpp
    ${RAPFI_DIR}/Rapfi/core/version.cpp
    ${RAPFI_DIR}/Rapfi/database/dbclient.cpp
    ${RAPFI_DIR}/Rapfi/database/dbconfig.cpp
    ${RAPFI_DIR}/Rapfi/database/dbutils.cpp
    ${RAPFI_DIR}/Rapfi/database/dbtypes.cpp
    ${RAPFI_DIR}/Rapfi/database/renlib.cpp
    ${RAPFI_DIR}/Rapfi/database/yxdbstorage.cpp
    ${RAPFI_DIR}/Rapfi/eval/classicalpolicy.cpp
    ${RAPFI_DIR}/Rapfi/eval/eval.cpp
    ${RAPFI_DIR}/Rapfi/eval/evalconfig.cpp
    ${RAPFI_DIR}/Rapfi/eval/evaluator.cpp
    ${RAPFI_DIR}/Rapfi/eval/mix9svqnnue.cpp
    ${RAPFI_DIR}/Rapfi/eval/mix10nnue.cpp
    ${RAPFI_DIR}/Rapfi/game/board.cpp
    ${RAPFI_DIR}/Rapfi/game/movegen.cpp
    ${RAPFI_DIR}/Rapfi/game/pattern.cpp
    ${RAPFI_DIR}/Rapfi/search/hashtable.cpp
    ${RAPFI_DIR}/Rapfi/search/movepick.cpp
    ${RAPFI_DIR}/Rapfi/search/opening.cpp
    ${RAPFI_DIR}/Rapfi/search/searchcommon.cpp
    ${RAPFI_DIR}/Rapfi/search/searchconfig.cpp
    ${RAPFI_DIR}/Rapfi/search/searchengine.cpp
    ${RAPFI_DIR}/Rapfi/search/searchoutput.cpp
    ${RAPFI_DIR}/Rapfi/search/searchthread.cpp
    ${RAPFI_DIR}/Rapfi/search/timecontrol.cpp
    ${RAPFI_DIR}/Rapfi/search/ab/history.cpp
    ${RAPFI_DIR}/Rapfi/search/ab/search.cpp
    ${RAPFI_DIR}/Rapfi/search/mcts/node.cpp
    ${RAPFI_DIR}/Rapfi/search/mcts/search.cpp
    ${RAPFI_DIR}/Rapfi/config.cpp
    ${RAPFI_DIR}/Rapfi/internalConfig.cpp
)

add_library(rapfi SHARED ${RAPFI_SOURCES} jni.cpp)

target_include_directories(rapfi PRIVATE ${RAPFI_DIR}/Rapfi)
target_compile_definitions(rapfi PRIVATE MULTI_THREADING USE_NEON USE_NEON_DOTPROD)
target_compile_options(rapfi PRIVATE -ffp-contract=off -march=armv8.2-a+dotprod -fexceptions)
target_link_libraries(rapfi PRIVATE cpptoml cxxopts lz4 simde atomic)
