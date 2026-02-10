package com.moonsail.weather.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * @program: weather-ship
 * @description: 气象dto
 * @author: 席璐伟
 * @create: 2025-11-24 16:05
 **/
@Data
public class WeatherDto {

    @Schema(description = "经度", example = "116.3975")
    private Double lon;//经度

    @Schema(description = "纬度", example = "39.9085")
    private Double lat;//纬度

    @Schema(description = "时间戳，格式为 yyyy-MM-dd HH:mm:ss", example = "2025-11-25 12:00:00")
    private String time;// 时间

}
