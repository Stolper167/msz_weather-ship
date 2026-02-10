package com.moonsail.weather.entity;

import com.moonsail.weather.vo.WeatherTypeTwoDimensionVo;
import lombok.Data;
import java.util.List;

/**
 * 时序数据库查询结果模型（适配点数据格式）
 * 包含：原始点数据列表 + 网格化后的数组（供渲染使用）
 */
@Data
public class WeatherGridDataModel {
    // 原始点数据列表
    private List<WeatherTypeTwoDimensionVo> pointDataList;

    // 网格化后的数据（与原模型一致，供渲染逻辑使用）
    private float[] lats;     // 纬度数组（北→南排序）
    private float[] lons;     // 经度数组（-180~180°排序）
    private float[][] u10;    // 网格化后的U分量（二维数组）
    private float[][] v10;    // 网格化后的V分量（二维数组）

    // 计算瓦片内u/v的min/max（完全复用原逻辑，无需修改）
    public float getUTileMin(double[] tileBbox) {
        return calculateMinMax(tileBbox, true, true);
    }

    public float getUTileMax(double[] tileBbox) {
        return calculateMinMax(tileBbox, true, false);
    }

    public float getVTileMin(double[] tileBbox) {
        return calculateMinMax(tileBbox, false, true);
    }

    public float getVTileMax(double[] tileBbox) {
        return calculateMinMax(tileBbox, false, false);
    }

    // 以下为复用原逻辑的辅助方法（无修改）
    private float calculateMinMax(double[] tileBbox, boolean isU, boolean isMin) {
        if (u10 == null || u10.length == 0 || u10[0].length == 0) {
            return isMin ? (float) getGlobalMin(isU) : (float) getGlobalMax(isU);
        }

        double lonWest = tileBbox[0], latSouth = tileBbox[1];
        double lonEast = tileBbox[2], latNorth = tileBbox[3];
        float result = isMin ? Float.MAX_VALUE : -Float.MAX_VALUE;

        int gridHeight = u10.length;
        int gridWidth = u10[0].length;
        float latMin = lats[lats.length - 1];
        float latMax = lats[0];
        float lonMin = lons[0];
        float lonMax = lons[lons.length - 1];

        float lonPerPixel = (gridWidth > 1) ? (lonMax - lonMin) / (gridWidth - 1) : 0;
        float latPerPixel = (gridHeight > 1) ? (latMax - latMin) / (gridHeight - 1) : 0;

        if (lonPerPixel <= 0 || latPerPixel <= 0) {
            return isMin ? (float) getGlobalMin(isU) : (float) getGlobalMax(isU);
        }

        double lonWest360 = lonWest % 360;
        double lonEast360 = lonEast % 360;
        int y0 = (int) Math.floor((latMax - latNorth) / latPerPixel);
        int y1 = (int) Math.ceil((latMax - latSouth) / latPerPixel);
        int yStart = Math.max(0, Math.min(gridHeight - 1, Math.min(y0, y1)));
        int yEnd = Math.max(0, Math.min(gridHeight - 1, Math.max(y0, y1)));

        int x0 = (int) Math.floor((lonWest360 - lonMin) / lonPerPixel);
        int x1 = (int) Math.ceil((lonEast360 - lonMin) / lonPerPixel);
        x0 = Math.max(0, Math.min(gridWidth - 1, x0));
        x1 = Math.max(0, Math.min(gridWidth - 1, x1));

        for (int y = yStart; y <= yEnd; y++) {
            for (int x = 0; x < gridWidth; x++) {
                if (x0 <= x1 && (x < x0 || x > x1)) continue;
                if (x0 > x1 && x >= x1 && x <= x0) continue;

                float value = isU ? u10[y][x] : v10[y][x];
                if (Float.isNaN(value)) continue;

                if (isMin) {
                    result = Math.min(result, value);
                } else {
                    result = Math.max(result, value);
                }
            }
        }

        if (result == (isMin ? Float.MAX_VALUE : -Float.MAX_VALUE)) {
            result = isMin ? (float) getGlobalMin(isU) : (float) getGlobalMax(isU);
        }
        return result;
    }

    private double getGlobalMin(boolean isU) {
        if (u10 == null || u10.length == 0) return 0;
        float[][] data = isU ? u10 : v10;

        double min = Double.MAX_VALUE;
        for (float[] row : data) {
            for (float value : row) {
                if (!Float.isNaN(value)) {
                    min = Math.min(min, value);
                }
            }
        }
        return min == Double.MAX_VALUE ? 0 : min;
    }

    private double getGlobalMax(boolean isU) {
        if (u10 == null || u10.length == 0) return 0;
        float[][] data = isU ? u10 : v10;

        double max = -Double.MAX_VALUE;
        for (float[] row : data) {
            for (float value : row) {
                if (!Float.isNaN(value)) {
                    max = Math.max(max, value);
                }
            }
        }
        return max == -Double.MAX_VALUE ? 0 : max;
    }
}
