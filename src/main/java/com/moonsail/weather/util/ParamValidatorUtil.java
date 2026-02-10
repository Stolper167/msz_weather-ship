package com.moonsail.weather.util;

import com.moonsail.weather.dto.TileDto;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * @program: weather-ship
 * @description: 参数校验工具
 * @author: 席璐伟
 * @create: 2025-11-28 14:30
 **/
public class ParamValidatorUtil {

    // 业务限制：Z的最小/最大值
    private static final int MIN_Z = 1;
    private static final int MAX_Z = 18;

    /**
     * 校验时间格式
     *
     * @param dateTimeStr 时间字符串
     * @return true/false
     */
    public  static boolean isValidDateTimeFormat(String dateTimeStr) {
        if (dateTimeStr == null || dateTimeStr.isEmpty()) {
            return false;
        }
        try {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            LocalDateTime.parse(dateTimeStr, formatter);
            return true;
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    /**
     * 验证XYZ参数，返回非法标识（空字符串=合法）
     * @param tileDto 瓦片参数
     * @return 非法标识：z→Z不合法；x→X不合法；y→Y不合法；xy→XY都不合法；""→全合法
     */
    public static String validateXY(TileDto tileDto) {

        int z = tileDto.getZ();
        int x = tileDto.getX();
        int y = tileDto.getY();


        // 1. 校验Z：不满足直接返回"z"
        if (z < MIN_Z || z > MAX_Z) {
            return "z";
        }

        // 2. 计算当前Z级下X/Y的最大允许值（2^Z - 1，位运算无精度误差）
        long maxXY = (1L << z) - 1;
        boolean xInvalid = false;
        boolean yInvalid = false;

        // 3. 校验X：非负 + 不超出maxXY
        if (x < 0 || (long) x > maxXY) {
            xInvalid = true;
        }

        // 4. 校验Y：非负 + 不超出maxXY
        if (y < 0 || (long) y > maxXY) {
            yInvalid = true;
        }

        // 5. 组合X/Y的非法标识
        if (xInvalid && yInvalid) {
            return "xy";
        } else if (xInvalid) {
            return "x";
        } else if (yInvalid) {
            return "y";
        }

        // 全合法返回空字符串
        return "";
    }


}
