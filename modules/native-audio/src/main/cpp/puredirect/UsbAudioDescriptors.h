#pragma once

#include <cstddef>
#include <cstdint>
#include <vector>

namespace puredirect {

enum class AudioClass { Uac1 = 1, Uac2 = 2 };
enum class Synchronization { Asynchronous = 1, Adaptive = 2, Synchronous = 3 };

struct RateRange {
    uint32_t minimum;
    uint32_t maximum;
    uint32_t resolution;

    bool contains(uint32_t rate) const;
};

struct Endpoint {
    uint8_t address = 0;
    uint8_t interval = 0;
    uint16_t packetSize = 0;
    uint8_t transactions = 0;

    uint32_t capacity(bool highSpeed) const;
};

struct StreamProfile {
    AudioClass audioClass = AudioClass::Uac1;
    uint8_t controlInterface = 0;
    uint8_t streamInterface = 0;
    uint8_t alternate = 0;
    uint8_t channels = 0;
    uint8_t subslotBytes = 0;
    uint8_t significantBits = 0;
    uint8_t clockSource = 0;
    uint8_t clockControls = 0;
    uint8_t volumeUnit = 0;
    Synchronization synchronization = Synchronization::Synchronous;
    Endpoint data;
    Endpoint feedback;
    bool endpointRateControl = false;
    std::vector<RateRange> rates;

    bool supports(uint32_t rate, uint8_t channelCount, uint8_t bits, bool highSpeed) const;
};

uint32_t readLittleEndian(const uint8_t* bytes, size_t count);
std::vector<RateRange> parseClockRanges(const uint8_t* bytes, size_t size);
std::vector<StreamProfile> parseDescriptors(
    const uint8_t* bytes, size_t size, uint8_t configuration);

}  // namespace puredirect
