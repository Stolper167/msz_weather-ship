package com.moonsail.weather.util;

import com.moonsail.weather.enums.WeatherType;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * @program: weather-ship
 * @description:
 * 气象矢量计算工具类：通过u、v分量计算风速和风向
 *  - u：东西风分量（正=东风，负=西风）
 *  - v：南北风分量（正=北风，负=南风）
 * @author: 席璐伟
 * @create: 2025-12-08 14:49
 **/
public class VectorCalculatorUtil {
    /**
     * 计算速度（保留4位小数）
     * @param u 分量（m/s）
     * @param v 分量（m/s）
     * @return 速度（m/s，4位小数），无效值返回NaN
     */
    public static double calculateSpeed(Double u, Double v) {
        // 处理无效值
        if (u == null || v == null || Double.isNaN(u) || Double.isNaN(v)) {
            return Double.NaN;
        }
        // 计算原始风速
        double rawSpeed = Math.sqrt(u * u + v * v);
        // 保留4位小数（四舍五入）
        return new BigDecimal(rawSpeed)
                .setScale(4, RoundingMode.HALF_UP)
                .doubleValue();
    }

    /**
     * 计算方向向（保留4位小数，气象学标准）
     * @param u 分量（m/s）
     * @param v 分量（m/s）
     * @return 方向（°，4位小数）
     */
    public static double calculateDirection(Double u, Double v, String  type) {
        // 处理无效值
        if (u == null || v == null || Double.isNaN(u) || Double.isNaN(v)) {
            return Double.NaN;
        }

        // 计算风速，判断静风（风速<0.5m/s）
        double speed = calculateSpeed(u, v);
        if (type.equals(WeatherType.WIND.getTypeCode())){
            if (speed < 0.5) {
                return -1; // 静风不保留小数，直接返回-1
            }
        }
        if (type.equals(WeatherType.CURRENT.getTypeCode())){
            if (speed < 0.05) {
                return -1; // 静流标记
            }
        }

        // 计算原始风向（弧度→角度）
        double radian = Math.atan2(u, v);
        double degree = Math.toDegrees(radian);
        double rawDirection = (degree + 360) % 360; // 映射到0-360°

        // 保留4位小数（四舍五入）
        return new BigDecimal(rawDirection)
                .setScale(4, RoundingMode.HALF_UP)
                .doubleValue();
    }

    // 物理常量+经验系数
    private static final double GRAVITY = 9.81;
    private static final double PI = Math.PI;
    private static final double SEA_PERIOD_COEFF = 3.86;  // 浪的周期估算系数
    private static final double SWELL_PERIOD_COEFF = 4.2; // 涌的周期估算系数

    /**
     * 核心计算方法（一行调用）
     * @param type 类型（Type.SEA=浪，Type.SWELL=涌）
     * @param height 高度（m，NaN/负数均返回NaN）
     * @param direction 方向（来向，0~360°，NaN/超范围均返回NaN）
     * @return UV分量数组 [U(东向), V(北向)]（m/s）：
     *         - 高度/方向为NaN → [NaN, NaN]
     *         - 高度<0/方向超范围 → 抛IllegalArgumentException
     *         - 正常输入 → 计算值（保留4位小数）
     */
    public static double[] calculateUV(String type, double height, double direction) {
        // 1. 优先处理NaN：高度/方向任一为NaN，直接返回[NaN, NaN]
        if (Double.isNaN(height) || Double.isNaN(direction)) {
            return new double[]{Double.NaN, Double.NaN};
        }

        // 2. 参数合法性校验（非NaN但非法的情况）
        if (height < 0) {
            throw new IllegalArgumentException("高度不能为负数（输入值：" + height + "m）");
        }
        if (direction < 0 || direction > 360) {
            throw new IllegalArgumentException("方向必须在0~360°之间（输入值：" + direction + "°）");
        }

        // 3. 高度为0时，速度为0
        if (height == 0) {
            return new double[]{0.0, 0.0};
        }

        // 2. 自动估算周期（经验公式 T=系数×√H）
        double period=0.0;

        if(type.equals(WeatherType.WAVE.getTypeCode())){
            period=SEA_PERIOD_COEFF* Math.sqrt(height);
        }else if(type.equals(WeatherType.SWELL.getTypeCode())){
            period=SWELL_PERIOD_COEFF* Math.sqrt(height);
        }

        // 5. 来向 → 波浪传播方向（去向=来向+180°，标准化到0~360°）
        double propagateDir = (direction + 180) % 360;
        if (propagateDir < 0) propagateDir += 360; // 处理负数情况
        double angleRad = Math.toRadians(propagateDir);

        // 6. 深水+水面处速度振幅（线性波浪理论简化公式）
        double velocityAmplitude = (PI * height) / period;

        // 7. 计算UV分量并保留4位小数
        double U = round(velocityAmplitude * Math.sin(angleRad), 4);
        double V = round(velocityAmplitude * Math.cos(angleRad), 4);

        return new double[]{U, V};
    }

    /** 浮点精度控制（四舍五入保留指定小数位） */
    private static double round(double value, int scale) {
        return Math.round(value * Math.pow(10, scale)) / Math.pow(10, scale);
    }


}
