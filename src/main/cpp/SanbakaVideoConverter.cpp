#include <algorithm>
#include <cmath>
#include <cstdint>
#include <memory>
#include <thread>
#include <vector>

namespace {

struct AxisWeights {
    int i0, i1, i2, i3;
    int w0, w1, w2, w3;
};

struct ChromaWeights {
    int i0, i1, weight;
};

template <typename Work>
void parallelRows(int rowCount, Work&& work) {
    static const unsigned available = std::thread::hardware_concurrency();
    static const int workerCount = available > 2
        ? static_cast<int>(std::min(4u, available - 2))
        : 1;
    if (workerCount <= 1 || rowCount < workerCount * 64) {
        work(0, rowCount);
        return;
    }

    const int rowsPerWorker = (rowCount + workerCount - 1) / workerCount;
    std::vector<std::thread> workers;
    workers.reserve(workerCount - 1);
    for (int worker = 1; worker < workerCount; ++worker) {
        const int first = worker * rowsPerWorker;
        const int last = std::min(rowCount, first + rowsPerWorker);
        if (first < last) workers.emplace_back([&work, first, last] { work(first, last); });
    }
    work(0, std::min(rowCount, rowsPerWorker));
    for (std::thread& worker : workers) worker.join();
}

struct VideoConverter {
    int sourceWidth;
    int sourceHeight;
    int stride;
    int targetWidth;
    int targetHeight;
    std::vector<AxisWeights> lumaX;
    std::vector<AxisWeights> lumaY;
    std::vector<ChromaWeights> chromaX;
    std::vector<ChromaWeights> chromaY;
    std::vector<int> luma;

    VideoConverter(int sw, int sh, int rowStride, int tw, int th)
        : sourceWidth(sw), sourceHeight(sh), stride(rowStride), targetWidth(tw), targetHeight(th),
          lumaX(tw), lumaY(th), chromaX(tw), chromaY(th),
          luma(static_cast<size_t>(tw) * th) {
        const double scale = std::min(sw / static_cast<double>(tw), sh / static_cast<double>(th));
        const double startX = (sw - tw * scale) * 0.5;
        const double startY = (sh - th * scale) * 0.5;
        const int uvPairsWidth = (sw >> 1) - 1;
        const int uvRowsHeight = (sh >> 1) - 1;

        for (int x = 0; x < tw; ++x) {
            double position = startX + (x + 0.5) * scale - 0.5;
            position = std::clamp(position, 0.0, static_cast<double>(sw - 1));
            const int center = static_cast<int>(std::floor(position));
            const auto weights = cubicWeights(position - center);
            lumaX[x] = {
                std::max(0, center - 1), std::clamp(center, 0, sw - 1),
                std::min(sw - 1, center + 1), std::min(sw - 1, center + 2),
                weights[0], weights[1], weights[2], weights[3]
            };

            double chromaPosition = (startX + (x + 0.5) * scale) * 0.5 - 0.5;
            chromaPosition = std::clamp(chromaPosition, 0.0, static_cast<double>(uvPairsWidth));
            const int first = static_cast<int>(chromaPosition);
            chromaX[x] = { first << 1, std::min(first + 1, uvPairsWidth) << 1,
                           static_cast<int>(std::round((chromaPosition - first) * 256.0)) };
        }

        for (int y = 0; y < th; ++y) {
            double position = startY + (y + 0.5) * scale - 0.5;
            position = std::clamp(position, 0.0, static_cast<double>(sh - 1));
            const int center = static_cast<int>(std::floor(position));
            const auto weights = cubicWeights(position - center);
            lumaY[y] = {
                std::max(0, center - 1) * rowStride,
                std::clamp(center, 0, sh - 1) * rowStride,
                std::min(sh - 1, center + 1) * rowStride,
                std::min(sh - 1, center + 2) * rowStride,
                weights[0], weights[1], weights[2], weights[3]
            };

            double chromaPosition = (startY + (y + 0.5) * scale) * 0.5 - 0.5;
            chromaPosition = std::clamp(chromaPosition, 0.0, static_cast<double>(uvRowsHeight));
            const int first = static_cast<int>(chromaPosition);
            chromaY[y] = { (sh + first) * rowStride,
                           (sh + std::min(first + 1, uvRowsHeight)) * rowStride,
                           static_cast<int>(std::round((chromaPosition - first) * 256.0)) };
        }
    }

    static std::vector<int> cubicWeights(double t) {
        constexpr double a = -0.60;
        const double t2 = t * t;
        const double t3 = t2 * t;
        const int w0 = static_cast<int>(std::round(a * (-t3 + 2.0 * t2 - t) * 256.0));
        const int w1 = static_cast<int>(std::round(((a + 2.0) * t3 - (a + 3.0) * t2 + 1.0) * 256.0));
        const int w2 = static_cast<int>(std::round((-(a + 2.0) * t3 + (2.0 * a + 3.0) * t2 - a * t) * 256.0));
        return {w0, w1, w2, 256 - w0 - w1 - w2};
    }

    void convert(const uint8_t* nv12, uint32_t* output) {
        parallelRows(targetHeight, [&](int firstRow, int lastRow) {
            for (int y = firstRow; y < lastRow; ++y) {
                const AxisWeights& wy = lumaY[y];
                const size_t rowOffset = static_cast<size_t>(y) * targetWidth;
                for (int x = 0; x < targetWidth; ++x) {
                    const AxisWeights& wx = lumaX[x];
                    const int r0 = nv12[wy.i0 + wx.i0] * wx.w0 + nv12[wy.i0 + wx.i1] * wx.w1
                                 + nv12[wy.i0 + wx.i2] * wx.w2 + nv12[wy.i0 + wx.i3] * wx.w3;
                    const int r1 = nv12[wy.i1 + wx.i0] * wx.w0 + nv12[wy.i1 + wx.i1] * wx.w1
                                 + nv12[wy.i1 + wx.i2] * wx.w2 + nv12[wy.i1 + wx.i3] * wx.w3;
                    const int r2 = nv12[wy.i2 + wx.i0] * wx.w0 + nv12[wy.i2 + wx.i1] * wx.w1
                                 + nv12[wy.i2 + wx.i2] * wx.w2 + nv12[wy.i2 + wx.i3] * wx.w3;
                    const int r3 = nv12[wy.i3 + wx.i0] * wx.w0 + nv12[wy.i3 + wx.i1] * wx.w1
                                 + nv12[wy.i3 + wx.i2] * wx.w2 + nv12[wy.i3 + wx.i3] * wx.w3;
                    const int value = (r0 * wy.w0 + r1 * wy.w1 + r2 * wy.w2 + r3 * wy.w3 + 32768) >> 16;
                    luma[rowOffset + x] = std::clamp(value, 0, 255);
                }
            }
        });

        const int lastRow = targetHeight - 1;
        const int lastColumn = targetWidth - 1;
        parallelRows(targetHeight, [&](int firstRow, int endRow) {
            for (int y = firstRow; y < endRow; ++y) {
                const ChromaWeights& cy = chromaY[y];
                const int invY = 256 - cy.weight;
                const bool innerY = y > 0 && y < lastRow;
                const size_t rowOffset = static_cast<size_t>(y) * targetWidth;
                for (int x = 0; x < targetWidth; ++x) {
                    const size_t index = rowOffset + x;
                    int yValue = luma[index];
                    if (innerY && x > 0 && x < lastColumn) {
                        const int n = luma[index - targetWidth];
                        const int s = luma[index + targetWidth];
                        const int w = luma[index - 1];
                        const int e = luma[index + 1];
                        const int nw = luma[index - targetWidth - 1];
                        const int ne = luma[index - targetWidth + 1];
                        const int sw = luma[index + targetWidth - 1];
                        const int se = luma[index + targetWidth + 1];
                        const int localAverage = (4 * yValue + 2 * (n + s + w + e) + nw + ne + sw + se + 8) >> 4;
                        const int detail = yValue - localAverage;
                        if (detail > 1 || detail < -1) {
                            const int minCross = std::min(yValue, std::min(std::min(n, s), std::min(w, e)));
                            const int maxCross = std::max(yValue, std::max(std::max(n, s), std::max(w, e)));
                            const int headroom = std::min(minCross, 255 - maxCross);
                            const int gain = 176 + ((headroom * 140) >> 8);
                            const int sharpened = yValue + ((detail * gain) >> 8);
                            yValue = std::clamp(sharpened, std::max(0, minCross - 7), std::min(255, maxCross + 7));
                        }
                    }

                    const ChromaWeights& cx = chromaX[x];
                    const int invX = 256 - cx.weight;
                    const int u00 = nv12[cy.i0 + cx.i0];
                    const int u01 = nv12[cy.i0 + cx.i1];
                    const int u10 = nv12[cy.i1 + cx.i0];
                    const int u11 = nv12[cy.i1 + cx.i1];
                    const int u = (((u00 * invX + u01 * cx.weight) * invY
                                  + (u10 * invX + u11 * cx.weight) * cy.weight + 32768) >> 16) - 128;
                    const int v00 = nv12[cy.i0 + cx.i0 + 1];
                    const int v01 = nv12[cy.i0 + cx.i1 + 1];
                    const int v10 = nv12[cy.i1 + cx.i0 + 1];
                    const int v11 = nv12[cy.i1 + cx.i1 + 1];
                    const int v = (((v00 * invX + v01 * cx.weight) * invY
                                  + (v10 * invX + v11 * cx.weight) * cy.weight + 32768) >> 16) - 128;

                    int c = std::max(0, yValue - 16);
                    const int c298 = 298 * c + 128;
                    const int red = std::clamp((c298 + 459 * v) >> 8, 0, 255);
                    const int green = std::clamp((c298 - 55 * u - 136 * v) >> 8, 0, 255);
                    const int blue = std::clamp((c298 + 541 * u) >> 8, 0, 255);
                    output[index] = 0xFF000000u | (red << 16) | (green << 8) | blue;
                }
            }
        });
    }
};

} // namespace

extern "C" {
__declspec(dllexport) void* create_video_converter(int sourceWidth, int sourceHeight, int stride,
                                                    int targetWidth, int targetHeight) {
    if (sourceWidth < 2 || sourceHeight < 2 || targetWidth < 1 || targetHeight < 1 || stride < sourceWidth) return nullptr;
    try {
        return new VideoConverter(sourceWidth, sourceHeight, stride, targetWidth, targetHeight);
    } catch (...) {
        return nullptr;
    }
}

__declspec(dllexport) int convert_video_frame(void* handle, const uint8_t* nv12, uint32_t* output) {
    if (handle == nullptr || nv12 == nullptr || output == nullptr) return -1;
    static_cast<VideoConverter*>(handle)->convert(nv12, output);
    return 0;
}

__declspec(dllexport) void destroy_video_converter(void* handle) {
    delete static_cast<VideoConverter*>(handle);
}
}
