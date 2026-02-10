package com.moonsail.weather.service;

import com.moonsail.weather.dto.WeatherDto;
import com.moonsail.weather.entity.WeatherEntity;
import com.moonsail.weather.vo.WeatherVo;

/**
 * @program: weather-ship
 * @description:
 * @author: 席璐伟
 * @create: 2025-11-24 16:13
 **/
public interface WeatherService {
    WeatherVo queryByLatLonTime(WeatherDto weatherDto);
}
