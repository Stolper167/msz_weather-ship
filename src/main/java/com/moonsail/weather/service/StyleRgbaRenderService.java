package com.moonsail.weather.service;

import com.moonsail.weather.entity.WeatherGridDataModel;
import com.moonsail.weather.enums.WeatherType;
import com.moonsail.weather.util.StyleRgbaUtil;
import com.moonsail.weather.util.VectorCalculatorUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;

/**
 * 风格RGBA瓦片渲染服务（核心流程复刻）
 */
@Service
@Slf4j
public class StyleRgbaRenderService {

    /**
     * 气象数据→PRGBA瓦片（257x265 PNG）
     *
     * @param weatherGridDataModel 时序数据库查询的风场数据
     * @param tileBbox             瓦片经纬度范围
     * @return PNG字节流
     */
    public byte[] renderRgbaTile(WeatherGridDataModel weatherGridDataModel, double[] tileBbox, String weatherType) throws IOException {
        // 1. 初始化257x265 RGBA图像（默认全透明）
        BufferedImage image = new BufferedImage(
                StyleRgbaUtil.WIDTH,
                StyleRgbaUtil.HEIGHT,
                BufferedImage.TYPE_INT_ARGB
        );

        log.info("开始渲染瓦片: {}", tileBbox);

        // 2. 计算瓦片内u/v的min/max（用于归一化）
        float uMin = weatherGridDataModel.getUTileMin(tileBbox);
        float uMax = weatherGridDataModel.getUTileMax(tileBbox);
        float vMin = weatherGridDataModel.getVTileMin(tileBbox);
        float vMax = weatherGridDataModel.getVTileMax(tileBbox);
        float uRange = uMax - uMin;
        float vRange = vMax - vMin;

        log.info("计算数据:uMin: {}, uMax: {}, vMin: {}, vMax: {}", uMin, uMax, vMin, vMax);

        // 3. 渲染头部（前8行，重复编码后的第0行）
        int[] headerRow = StyleRgbaUtil.encodeHeader(uMin, uMax, vMin, vMax);
        for (int ty = 0; ty < StyleRgbaUtil.HEADER_ROWS; ty++) {
            for (int tx = 0; tx < StyleRgbaUtil.WIDTH; tx++) {
                image.setRGB(tx, ty, headerRow[tx]);
            }
        }

        // 4. 渲染数据区（最近邻采样+编码）
        float[] lats = weatherGridDataModel.getLats();
        float[] lons = weatherGridDataModel.getLons();
        float[][] u10 = weatherGridDataModel.getU10();
        float[][] v10 = weatherGridDataModel.getV10();

        for (int ty = StyleRgbaUtil.HEADER_ROWS; ty < StyleRgbaUtil.HEIGHT; ty++) {
            int dataY = ty - StyleRgbaUtil.HEADER_ROWS; // 数据区行索引（0~256）
            for (int tx = 0; tx < StyleRgbaUtil.WIDTH; tx++) {


                // 最近邻采样获取u/v值
                float[] uv = StyleRgbaUtil.nearestNeighborSample(
                        tileBbox, lats, lons, u10, v10, tx, dataY
                );

                float uVal = uv[0], vVal = uv[1];

                // 处理NaN/无效值：透明（[128,128,0,0]）
                if (vRange == 0) {
                    if (Float.isNaN(uVal)) {
                        image.setRGB(tx, ty, new Color(128, 128, 0, 0).getRGB());
                        continue;
                    }
                }
                else if(weatherType.equals(WeatherType.WAVE.getTypeCode()) || weatherType.equals(WeatherType.SWELL.getTypeCode())){

                    // 判断选择a的值
                    if (Float.isNaN(uVal) || Float.isNaN(vVal)) {
                        image.setRGB(tx, ty, new Color(128, 128, 128, 0).getRGB());
                        continue;
                    }
                }
                else {
                    if (Float.isNaN(uVal) || Float.isNaN(vVal)) {
                        if (!Float.isNaN(uVal)) {
                            // 归一化到0-255（u→R，v→G，B=0）
                            int uNorm = uRange > 0 ? Math.round((uVal - uMin) / uRange * 255) : 0;
                            int r = StyleRgbaUtil.clamp(uNorm);
                            image.setRGB(tx, ty, new Color(r, 0, 0, 255).getRGB());
                        } else if (!Float.isNaN(vVal)) {
                            int vNorm = vRange > 0 ? Math.round((vVal - vMin) / vRange * 255) : 0;
                            int g = StyleRgbaUtil.clamp(vNorm);
                            image.setRGB(tx, ty, new Color(0, g, 0, 255).getRGB());
                        } else {
                            if(weatherType.equals(WeatherType.CURRENT.getTypeCode())){
                                image.setRGB(tx, ty, new Color(0, 0, 255, 255).getRGB());
                            }
                            if(weatherType.equals(WeatherType.WIND.getTypeCode())){
                                image.setRGB(tx, ty, new Color(128, 128, 0, 255).getRGB());
                            }

                        }
                        continue;
                    }
                }

                // 归一化到0-255（u→R，v→G，B=0）
                int uNorm = uRange > 0 ? Math.round((uVal - uMin) / uRange * 255) : 0;
                int vNorm = vRange > 0 ? Math.round((vVal - vMin) / vRange * 255) : 0;
                int r = StyleRgbaUtil.clamp(uNorm);
                int g = StyleRgbaUtil.clamp(vNorm);

                // 写入像素（Alpha=255）
                image.setRGB(tx, ty, new Color(r, g, 0, 255).getRGB());
            }
        }

        // 5. 数据区高斯平滑
        StyleRgbaUtil.gaussianSmooth(image);

//        // 6. 转换为PNG字节流
        return convertToByteArray(image);
    }


    private byte[] convertToByteArray(BufferedImage image) {
        try (org.apache.commons.io.output.ByteArrayOutputStream baos = new org.apache.commons.io.output.ByteArrayOutputStream()) {
            ImageIO.write(image, "PNG", baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException("无法将 BufferedImage 转换为字节数组", e);
        }
    }
}
