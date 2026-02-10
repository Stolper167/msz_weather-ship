package com.moonsail.weather.service.impl;

import com.moonsail.core.exception.CustomException;
import com.moonsail.core.exception.ResultCodeEnum;
import com.moonsail.weather.dto.TileDto;
import com.moonsail.weather.entity.WeatherGridDataModel;
import com.moonsail.weather.enums.WeatherType;
import com.moonsail.weather.mapper.WeatherMapper;
import com.moonsail.weather.service.TileWeatherService;
import com.moonsail.weather.util.DiscretePointConversionGridUtil;
import com.moonsail.weather.util.VectorCalculatorUtil;
import com.moonsail.weather.vo.WeatherTypeTwoDimensionVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static java.lang.Double.NaN;

/**
 * @program: weather-ship
 * @description: 瓦片获取气象数据服务
 * @author: 席璐伟
 * @create: 2025-11-26 18:00
 **/
@Service
@Slf4j
public class TileWeatherServiceImpl implements TileWeatherService {


    @Autowired
    private WeatherMapper weatherMapper;

    @Override
    public WeatherGridDataModel queryWeatherData(double lonMin, double lonMax, double latMin, double latMax, TileDto tileDto) {

        String userTime = tileDto.getTime();

        DateTimeFormatter inputFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        LocalDateTime userDateTime = LocalDateTime.parse(userTime, inputFormatter);

        // 截断到小时（去掉分钟和秒）
        LocalDateTime hourTime = userDateTime.truncatedTo(ChronoUnit.HOURS);


        // 格式化为数据库查询需要的格式
        DateTimeFormatter dbFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
        String time = hourTime.format(dbFormatter);

        // 查询时序数据库-气象数据
        log.info("查询经度范围：[{},{}]\n - 查询纬度范围：[{},{}]", lonMin, lonMax, latMin, latMax);
        WeatherType type = WeatherType.fromCode(tileDto.getWeatherType());
        List<WeatherTypeTwoDimensionVo> result;
        if (type.isScalar()) {
            log.info("查询标量数据: {}", type.getTypeName());
            result = weatherMapper.queryOneByWeatherType(
                    type.getUField(),
                    latMin - 1, latMax + 1, lonMin - 1, lonMax + 1, time
            );
        } else {
            log.info("查询矢量数据: {}", type.getTypeName());
            result = weatherMapper.queryTowByWeatherType(
                    type.getUField(),
                    type.getVField(),
                    latMin - 1, latMax + 1, lonMin - 1, lonMax + 1, time
            );
        }

        if (result == null || result.size() == 0) {
            throw new CustomException(ResultCodeEnum.UNKNOWN.getCode(), "获取不到气象数据");
        }



        // 浪和涌的数据处理
        if (type == WeatherType.WAVE || type == WeatherType.SWELL) {

            result.forEach(item -> {
                if (item.getWeatherU() == null || item.getWeatherV() == null) {
                    item.setWeatherU(NaN);
                    item.setWeatherV(NaN);
                }else {

                    double[] uv = VectorCalculatorUtil.calculateUV(type.getTypeCode(), item.getWeatherU(), item.getWeatherV());
                    item.setWeatherU(uv[0]);
                    item.setWeatherV(uv[1]);
                }
            });
        }



        WeatherGridDataModel weatherGridDataModel = new WeatherGridDataModel();

        // 离散点数据转换网格数据(渲染逻辑（最近邻采样、高斯平滑、头部编码）依赖「经纬度网格」)
        DiscretePointConversionGridUtil.gridPointData(weatherGridDataModel, result, type);

        return weatherGridDataModel;
    }
}
