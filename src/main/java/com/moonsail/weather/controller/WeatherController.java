package com.moonsail.weather.controller;

import com.moonsail.core.bean.Result;
import com.moonsail.weather.dto.WeatherDto;
import com.moonsail.weather.entity.WeatherEntity;
import com.moonsail.weather.service.WeatherService;
import com.moonsail.weather.vo.WeatherVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * @program: weather-ship
 * @description: 气象接口
 * @author: 席璐伟
 * @create: 2025-11-24 15:59
 **/
@Tag(name = "气象接口")
@RestController
@RequestMapping("/weather")
@Slf4j
public class WeatherController {

    @Autowired
    private WeatherService weatherService;

    /**
     * 按经纬度查询对应时间的气象数据
     */
    @Operation(summary = "按经纬度查询对应时间的气象数据")
    @PostMapping("/queryByLatLonTime")
    public Result<WeatherVo> queryByLatLonTime(@RequestBody WeatherDto weatherDto){

        log.info("按经纬度查询对应时间的气象数据：{}", weatherDto);
        WeatherVo weatherVo = weatherService.queryByLatLonTime(weatherDto);

        return Result.ok(weatherVo);
    }
}
