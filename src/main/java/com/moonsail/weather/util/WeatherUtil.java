package com.moonsail.weather.util;

public class WeatherUtil {

    /**
     * 根据经纬度计算 10x10 网格 ID
     * 例如: 经度 120.5, 纬度 30.5 -> "G12_30"
     */
    public static String getGrid10x10(double latitude, double longitude) {
        // 纬度范围 -90 ~ 90 -> 映射到 0 ~ 18
        int latIndex = (int) Math.floor((latitude + 90) / 10);
        // 经度范围 -180 ~ 180 -> 映射到 0 ~ 36
        int lonIndex = (int) Math.floor((longitude + 180) / 10);

        return String.format("G%02d_%02d", latIndex, lonIndex);
    }

    /**
     * 根据网格 ID 生成子表名
     * 例如: "G12_30" -> "grib_G12_30"
     */
    public static String getSubTableName(String gridId) {
        return "grib_" + gridId;
    }
}