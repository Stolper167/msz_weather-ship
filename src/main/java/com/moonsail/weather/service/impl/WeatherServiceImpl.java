package com.moonsail.weather.service.impl;

import cn.hutool.core.date.DateUtil;
import com.moonsail.core.exception.CustomException;
import com.moonsail.core.exception.ResultCodeEnum;
import com.moonsail.weather.dto.WeatherDto;
import com.moonsail.weather.entity.Location;
import com.moonsail.weather.entity.WeatherEntity;
import com.moonsail.weather.entity.WeatherScalarData;
import com.moonsail.weather.entity.WeatherVectorData;
import com.moonsail.weather.enums.WeatherType;
import com.moonsail.weather.mapper.WeatherMapper;
import com.moonsail.weather.service.WeatherService;
import com.moonsail.weather.util.ParamValidatorUtil;
import com.moonsail.weather.util.VectorCalculatorUtil;
import com.moonsail.weather.vo.WeatherVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * @program: weather-ship
 * @description:
 * @author: 席璐伟
 * @create: 2025-11-25 10:45
 **/
@Service
@Slf4j
public class WeatherServiceImpl implements WeatherService {


    @Autowired
    private WeatherMapper weatherMapper;


    /**
     * 按经纬度查询对应时间的气象数据
     */
    @Override
    public WeatherVo queryByLatLonTime(WeatherDto weatherDto) {

        // 校验参数
        if (weatherDto.getTime() == null || weatherDto.getTime().isEmpty()){
            throw new CustomException(ResultCodeEnum.PARAMS_CHECK_FAIL.getCode(), "时间不能为空");
        }
        if (weatherDto.getLon() == null){
            throw new CustomException(ResultCodeEnum.PARAMS_CHECK_FAIL.getCode(), "经度不能为空");
        }
        if (weatherDto.getLat() == null){
            throw new CustomException(ResultCodeEnum.PARAMS_CHECK_FAIL.getCode(), "纬度不能为空");
        }

        if (!ParamValidatorUtil.isValidDateTimeFormat(weatherDto.getTime())){
            throw new CustomException(ResultCodeEnum.PARAM_FORMAT_ERROR.getCode(), "时间格式错误");
        }
        if (weatherDto.getLat() < -90 || weatherDto.getLat() > 90){
            throw new CustomException(ResultCodeEnum.PARAM_FORMAT_ERROR.getCode(), "纬度格式错误");
        }
        if (weatherDto.getLon() < -180 || weatherDto.getLon() > 180){
            throw new CustomException(ResultCodeEnum.PARAM_FORMAT_ERROR.getCode(), "经度格式错误");
        }


        String start  = weatherDto.getTime()+".001";
        String end  = weatherDto.getTime()+".999";

        Double lonMax = weatherDto.getLon();
        Double lonMin = weatherDto.getLon();
        Double latMax = weatherDto.getLat();
        Double latMin = weatherDto.getLat();

        // 补全精度
        if (!isValidDecimal(weatherDto.getLon())){
            lonMax = weatherDto.getLat()+0.25;
        }

        if (!isValidDecimal(weatherDto.getLat())){
            latMax = weatherDto.getLon()+0.25;
        }


        // 将字符串时间转换为适合数据库查询的格式
        WeatherEntity weatherEntity = weatherMapper.queryLatLonByTime(start,end, lonMax, lonMin, latMax, latMin);

        if (weatherEntity == null){
            throw new CustomException(ResultCodeEnum.UNKNOWN.getCode(), "未找到匹配的气象数据");
        }

        // 封装数据
        WeatherVo weatherVo = new WeatherVo();

        weatherVo.setTime( DateUtil.format(weatherEntity.getTs(), "yyyy-MM-dd HH:mm:ss"));
        weatherVo.setLocation(new Location(weatherEntity.getLongitude(), weatherEntity.getLatitude()));
        if (weatherEntity.getWindU()!= null && weatherEntity.getWindV()!= null){
            double speed = VectorCalculatorUtil.calculateSpeed(weatherEntity.getWindU(), weatherEntity.getWindV());
            double direction = VectorCalculatorUtil.calculateDirection(weatherEntity.getWindU(), weatherEntity.getWindV(), WeatherType.WIND.getTypeCode());
            weatherVo.setWind(new WeatherVectorData(speed, direction));
        }

        if (weatherEntity.getWaveHeight()!= null){
            WeatherScalarData waveData = new WeatherScalarData();
            waveData.setHeight(weatherEntity.getWaveHeight());
            weatherVo.setWave(waveData);
        }

        if (weatherEntity.getSwellHeight()!= null){
            WeatherScalarData swellData = new WeatherScalarData();
            swellData.setHeight(weatherEntity.getSwellHeight());
            weatherVo.setSwell(swellData);
        }

        if (weatherEntity.getCurrentU()!= null && weatherEntity.getCurrentV()!= null){
            double speed = VectorCalculatorUtil.calculateSpeed(weatherEntity.getCurrentU(), weatherEntity.getCurrentV());
            double direction = VectorCalculatorUtil.calculateDirection(weatherEntity.getCurrentU(), weatherEntity.getCurrentV(), WeatherType.CURRENT.getTypeCode());
            weatherVo.setCurrent(new WeatherVectorData(speed, direction));
        }

        return weatherVo;
    }

    public boolean isValidDecimal(Double value) {
        if (value == null) {
            return false;
        }
        double decimalPart = value - Math.floor(value);
        return decimalPart == 0 ||
                Math.abs(decimalPart - 0.25) < 1e-10 ||
                Math.abs(decimalPart - 0.5) < 1e-10 ||
                Math.abs(decimalPart - 0.75) < 1e-10;
    }
}