package com.moonsail.weather.entity;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * @program: weather-ship
 * @description: 位置
 * @author: 席璐伟
 * @create: 2025-11-28 13:36
 **/
@Data
@AllArgsConstructor
public class Location {
    private Double lon;
    private Double lat;
}
