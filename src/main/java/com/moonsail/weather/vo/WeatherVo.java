package com.moonsail.weather.vo;

import com.moonsail.weather.entity.Location;
import com.moonsail.weather.entity.WeatherScalarData;
import com.moonsail.weather.entity.WeatherVectorData;
import lombok.Data;

import java.sql.Timestamp;

/**
 * @program: weather-ship
 * @description:
 * @author: 席璐伟
 * @create: 2025-11-26 17:19
 **/
@Data
public class WeatherVo {

    private String time;

    private Location location;// 位置

    private WeatherVectorData wind;// 风矢量数据

    private WeatherScalarData wave;// 浪数据

    private WeatherScalarData swell;// 涌数据

    private WeatherVectorData current;// 海流数据
}
