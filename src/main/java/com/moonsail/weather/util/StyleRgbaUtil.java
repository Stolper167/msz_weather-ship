package com.moonsail.weather.util;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * @program: weather-ship
 * @description: 气象数据样式编码工具
 * @author: 席璐伟
 * @create: 2025-11-26 10:47
 **/
public class StyleRgbaUtil {
    // 图片固定参数
    public static final int WIDTH = 257;    // 总宽度
    public static final int HEIGHT = 265;   // 总高度
    public static final int HEADER_ROWS = 8; // 头部行数
    public static final int DATA_ROWS = HEIGHT - HEADER_ROWS; // 数据区行数（257）
    // 高斯核（3x3）
    private static final float[][] GAUSSIAN_KERNEL = {{1, 2, 1}, {2, 4, 2}, {1, 2, 1}};
    private static final float KERNEL_SUM = 16.0f;

    /**
     * 1. 头部编码：28个float32（小端）→ RGB像素（2/4/2位编码）
     * @param uMin 瓦片内u10最小值
     * @param uMax 瓦片内u10最大值
     * @param vMin 瓦片内v10最小值
     * @param vMax 瓦片内v10最大值
     * @return 头部第0行的RGBA数组（257个像素）
     */
    public static int[] encodeHeader(float uMin, float uMax, float vMin, float vMax) {
        // 28个float32值（与Python一致：uMin/uMax/vMin/vMax/minB/maxB + 22个0）
        float[] headerVals = new float[28];
        headerVals[0] = uMin;
        headerVals[1] = uMax;
        headerVals[2] = vMin;
        headerVals[3] = vMax;
        headerVals[4] = 0.0f; // minB固定0
        headerVals[5] = 0.0f; // maxB固定0

        // 转换为小端字节数组
        ByteBuffer byteBuffer = ByteBuffer.allocate(headerVals.length * 4)
                .order(ByteOrder.LITTLE_ENDIAN);
        for (float val : headerVals) {
            byteBuffer.putFloat(val);
        }
        byte[] byteView = byteBuffer.array();

        // 字节→RGB像素（每字节对应4个像素，2/4/2位拆分）
        int[] headerRow = new int[WIDTH];
        for (int i = 0; i < byteView.length; i++) {
            int baseX = i * 4;
            if (baseX + 3 >= WIDTH) break;

            byte b = byteView[i];
            int rBits = (b >> 6) & 0x03; // 高2位
            int gBits = (b >> 2) & 0x0F; // 中4位
            int bBits = b & 0x03;        // 低2位

            // 编码为0-255（R=*64，G=*16，B=*64）
            int r = rBits * 64;
            int g = gBits * 16;
            int bVal = bBits * 64;
            int rgba = new Color(r, g, bVal, 255).getRGB();

            // 每字节填充4个像素
            for (int repeat = 0; repeat < 4; repeat++) {
                headerRow[baseX + repeat] = rgba;
            }
        }

        // 填充剩余像素为黑色不透明
        for (int x = 0; x < WIDTH; x++) {
            if (headerRow[x] == 0) {
                headerRow[x] = new Color(0, 0, 0, 255).getRGB();
            }
        }
        return headerRow;
    }

    /**
     * 2. 最近邻采样：像素坐标→源网格u/v值
     * @param tileBbox 瓦片经纬度范围（[west, south, east, north]）
     * @param lats 源数据纬度数组（北→南）
     * @param lons 源数据经度数组（-180~180）
     * @param u10 源数据u10网格（二维数组）
     * @param v10 源数据v10网格（二维数组）
     * @param tx 像素X坐标（0~256）
     * @param dataY 数据区行索引（0~256）
     * @return [uVal, vVal]，NaN表示无效值
     */
    public static float[] nearestNeighborSample(
            double[] tileBbox, float[] lats, float[] lons,
            float[][] u10, float[][] v10, int tx, int dataY
    ) {
        double lonWest = tileBbox[0], latSouth = tileBbox[1];
        double lonEast = tileBbox[2], latNorth = tileBbox[3];

        // 像素中心相对位置（0~1）
        float fracX = (tx + 0.5f) / WIDTH;
        float fracY = (dataY + 0.5f) / DATA_ROWS;

        // 计算像素中心经纬度（复刻Python Web Mercator Y反算逻辑）
        double yMercNorth = Math.log(Math.tan(Math.PI / 4 + Math.toRadians(latNorth) / 2));
        double yMercSouth = Math.log(Math.tan(Math.PI / 4 + Math.toRadians(latSouth) / 2));
        double yMerc = yMercNorth - (yMercNorth - yMercSouth) * fracY;
        double latRad = 2 * Math.atan(Math.exp(yMerc)) - Math.PI / 2;
        float lat = (float) Math.toDegrees(latRad);
        float lon = (float) (lonWest + (lonEast - lonWest) * fracX);

        // 源网格参数
        int gridHeight = u10.length;
        int gridWidth = u10[0].length;
        float latMin = lats[lats.length - 1]; // 纬度北→南，最小值在最后
        float latMax = lats[0];               // 纬度最大值在最前
        
        // 重新计算实际的最小和最大经度值，因为lons数组可能已经被重新排序
        float lonMin = Float.MAX_VALUE;
        float lonMax = Float.MIN_VALUE;
        for (float currentLon : lons) {
            if (currentLon < lonMin) lonMin = currentLon;
            if (currentLon > lonMax) lonMax = currentLon;
        }
        
        float lonPerPixel = (gridWidth > 1) ? (lonMax - lonMin) / (gridWidth - 1) : 0;
        float latPerPixel = (gridHeight > 1) ? (latMax - latMin) / (gridHeight - 1) : 0;

        if (lonPerPixel <= 0 || latPerPixel <= 0) {
            return new float[]{Float.NaN, Float.NaN};
        }

        // 计算源网格浮点索引，确保经度在有效范围内
        float fx;
        
        // 处理跨越180°经线的情况（如白令海峡附近）
        if (lonMax - lonMin > 180.0) {
            // 对于跨越180°经线的情况，我们需要找到最接近目标经度的点
            // 而不是简单地使用线性映射
            int closestIndex = -1;
            float minDistance = Float.MAX_VALUE;
            
            for (int i = 0; i < lons.length; i++) {
                float currentLon = lons[i];
                float distance;
                
                // 计算两个经度之间的最短距离（考虑地球是球体）
                if (Math.abs(currentLon - lon) > 180.0f) {
                    // 跨越180°经线的距离
                    distance = Math.abs(currentLon - lon - 360.0f * Math.signum(currentLon - lon));
                } else {
                    // 普通距离
                    distance = Math.abs(currentLon - lon);
                }
                
                if (distance < minDistance) {
                    minDistance = distance;
                    closestIndex = i;
                }
            }
            
            fx = closestIndex;
        } else {
            // 不跨越180°经线的情况，使用正常计算
            fx = (lon - lonMin) / lonPerPixel;
        }
        float fy = (latMax - lat) / latPerPixel; // 北→南对应网格Y轴

        // 边界检查（纬度不环绕，经度环绕）
        if (fy < 0 || fy > gridHeight - 1) {
            return new float[]{Float.NaN, Float.NaN};
        }

        // 最近邻索引（经度取模处理环绕）
        int xRound = Math.round(fx);
        int xNn = ((xRound % gridWidth) + gridWidth) % gridWidth; // 确保结果为正数
        int yNn = Math.max(0, Math.min(gridHeight - 1, Math.round(fy)));

        // 添加额外的边界检查
        if (xNn < 0 || xNn >= gridWidth || yNn < 0 || yNn >= gridHeight) {
            return new float[]{Float.NaN, Float.NaN};
        }

        // 返回u/v值（可能为NaN）
        return new float[]{u10[yNn][xNn], v10[yNn][xNn]};
    }

    /**
     * 3. 高斯平滑（带权，忽略透明邻居，复刻Python逻辑）
     * @param image 待平滑的图像（257x265）
     */
    public static void gaussianSmooth(BufferedImage image) {
        // 复制数据区（避免边算边改）
        int[][] dataCopy = new int[DATA_ROWS][WIDTH];
        for (int y = HEADER_ROWS; y < HEIGHT; y++) {
            int dataY = y - HEADER_ROWS;
            for (int x = 0; x < WIDTH; x++) {
                dataCopy[dataY][x] = image.getRGB(x, y);
            }
        }

        // 遍历数据区每个像素
        for (int dataY = 0; dataY < DATA_ROWS; dataY++) {
            for (int x = 0; x < WIDTH; x++) {
                int originalRgb = dataCopy[dataY][x];
                int alpha = (originalRgb >> 24) & 0xFF;
                if (alpha == 0) continue; // 透明像素不处理

                // 3x3邻域加权计算
                float rSum = 0, gSum = 0, weightSum = 0;
                for (int ky = -1; ky <= 1; ky++) {
                    for (int kx = -1; kx <= 1; kx++) {
                        // 邻域坐标（nearest边界处理）
                        int ny = dataY + ky;
                        int nx = x + kx;
                        ny = Math.max(0, Math.min(DATA_ROWS - 1, ny));
                        nx = Math.max(0, Math.min(WIDTH - 1, nx));

                        int neighborRgb = dataCopy[ny][nx];
                        int neighborAlpha = (neighborRgb >> 24) & 0xFF;
                        if (neighborAlpha == 0) continue; // 忽略透明邻居

                        // 高斯权重
                        float weight = GAUSSIAN_KERNEL[ky + 1][kx + 1];
                        // 提取R/G通道
                        int r = (neighborRgb >> 16) & 0xFF;
                        int g = (neighborRgb >> 8) & 0xFF;

                        rSum += r * weight;
                        gSum += g * weight;
                        weightSum += weight;
                    }
                }

                // 计算平滑后的值
                int smoothR = (originalRgb >> 16) & 0xFF;
                int smoothG = (originalRgb >> 8) & 0xFF;
                int smoothB = (originalRgb >> 0) & 0xFF;  // 新增蓝色初始化
                if (weightSum > 0) {
                    smoothR = Math.round(rSum / weightSum);
                    smoothG = Math.round(gSum / weightSum);
                }

                // 写回图像（B=0，Alpha=255）
                int smoothRgb = (255 << 24) | (clamp(smoothR) << 16) | (clamp(smoothG) << 8) | clamp(smoothB);
                image.setRGB(x, dataY + HEADER_ROWS, smoothRgb);
            }
        }
    }

    /**
     * 辅助：限制值在0-255
     */
    public static int clamp(int val) {
        return Math.max(0, Math.min(255, val));
    }
}
