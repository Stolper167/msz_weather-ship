package com.moonsail.weather.service;

import com.moonsail.weather.dto.TileDto;
import com.moonsail.weather.entity.WeatherGridDataModel;

/**
 * @program: weather-ship
 * @description: 瓦片获取气象数据服务
 * @author: 席璐伟
 * @create: 2025-11-26 17:59
 **/
public interface TileWeatherService {
    WeatherGridDataModel queryWeatherData(double lonMin, double lonMax, double latMin, double latMax, TileDto tileDto);
}
