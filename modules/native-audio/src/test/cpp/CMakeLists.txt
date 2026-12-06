cmake_minimum_required(VERSION 3.22)
project(levyra_puredirect_tests LANGUAGES CXX)

find_package(Threads REQUIRED)
enable_testing()
option(PUREDIRECT_SANITIZE "Enable AddressSanitizer and UndefinedBehaviorSanitizer" OFF)

set(driver ../../main/cpp/puredirect)
add_executable(puredirect_test
    PureDirectTest.cpp
    ${driver}/UsbAudioDescriptors.cpp
    ${driver}/PcmStream.cpp)
target_include_directories(puredirect_test PRIVATE ${driver})
target_compile_features(puredirect_test PRIVATE cxx_std_17)
target_compile_options(puredirect_test PRIVATE -Wall -Wextra -Werror)
target_link_libraries(puredirect_test PRIVATE Threads::Threads)
if(PUREDIRECT_SANITIZE)
    target_compile_options(puredirect_test PRIVATE -fno-omit-frame-pointer -fsanitize=address,undefined)
    target_link_options(puredirect_test PRIVATE -fsanitize=address,undefined)
endif()
add_test(NAME puredirect_virtual_dac COMMAND puredirect_test)
set_tests_properties(puredirect_virtual_dac PROPERTIES TIMEOUT 60)
