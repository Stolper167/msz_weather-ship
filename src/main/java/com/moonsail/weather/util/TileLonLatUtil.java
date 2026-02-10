package com.moonsail.weather.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * @program: weather-ship
 * @description: 瓦片经纬度工具
 * @author: 席璐伟
 * @create: 2025-11-26 10:46
 **/
public class TileLonLatUtil {

    private static final double EARTH_RADIUS = 6378137.0;
    private static final double MAX_MERCATOR = EARTH_RADIUS * Math.PI;

    /**
     * XYZ → 瓦片覆盖的经纬度范围（WGS84，[west, south, east, north]）
     */
    public static double[] tileToBbox(int x, int y, int z) {
        double n = Math.pow(2, z);
        // 经度范围（-180~180）
        double lonWest = x / n * 360.0 - 180.0;
        double lonEast = (x + 1) / n * 360.0 - 180.0;
        // Web Mercator Y→纬度转换（北→南）
        double latNorth = Math.toDegrees(2 * Math.atan(Math.exp(Math.PI * (1 - 2 * y / n))) - Math.PI / 2);
        double latSouth = Math.toDegrees(2 * Math.atan(Math.exp(Math.PI * (1 - 2 * (y + 1) / n))) - Math.PI / 2);
        // 精度优化（6位小数）
        return new double[]{
                round(lonWest, 6), round(latSouth, 6),
                round(lonEast, 6), round(latNorth, 6)
        };
    }

    /**
     * 辅助：保留指定小数位数
     */
    private static double round(double value, int scale) {
        return new BigDecimal(value).setScale(scale, RoundingMode.HALF_UP).doubleValue();
    }

}
