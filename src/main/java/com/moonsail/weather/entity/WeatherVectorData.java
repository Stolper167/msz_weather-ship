package com.moonsail.weather.entity;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * @program: weather-ship
 * @description: 气象矢量数据
 * @author: 席璐伟
 * @create: 2025-11-28 11:50
 **/
@Data
@AllArgsConstructor
public class WeatherVectorData {
    private Double speed;//速度
    private Double direction;//方向
}
