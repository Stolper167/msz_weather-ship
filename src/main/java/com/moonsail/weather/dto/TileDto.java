package com.moonsail.weather.dto;

import lombok.Data;

/**
 * @program: weather-ship
 * @description: 瓦片dto
 * @author: 席璐伟
 * @create: 2025-11-25 11:01
 **/
@Data
public class TileDto {
    private Integer x;
    private Integer y;
    private Integer z;
    private String time;
    private String weatherType;//天气类型
}
