package com.moonsail.weather.mapper;

import com.moonsail.orm.mapper.BaseMapperPlus;
import com.moonsail.weather.entity.WeatherEntity;
import com.moonsail.weather.vo.WeatherTypeTwoDimensionVo;
import org.apache.ibatis.annotations.*;

import java.util.List;
import org.apache.ibatis.annotations.Insert;

/**
 * @program: weather-ship
 * @description: 气象数据Mapper
 * @author: 席璐伟
 * @create: 2025-11-25 10:45
 **/
@Mapper
public interface WeatherMapper extends BaseMapperPlus<WeatherEntity, WeatherEntity> {

    @Select("select ts,latitude,longitude,wind_u,wind_v,current_u,current_v,wave_direction,wave_height,swell_direction,swell_height,ice_current_u,ice_current_v,ice_age,ice_thickness,ice_area_fraction,temperature,relative_humidity,pressure,visibility" +
            " from original_data " +
            "where ts between #{start} AND #{end} " +
            "AND longitude BETWEEN #{lonMin} AND #{lonMax} " +
            "AND latitude BETWEEN #{latMin} AND #{latMax}" +
            "order by ts desc limit 1")
    WeatherEntity queryLatLonByTime(@Param("start") String start,
                                    @Param("end") String end,
                                    @Param("lonMax") double lonMax,
                                    @Param("lonMin") double lonMin,
                                    @Param("latMax") double latMax,
                                    @Param("latMin") double latMin);



    /**
     * 查询二维气象数据
     * @param latMin
     * @param latMax
     * @param lonMin
     * @param lonMax
     * @param uField
     * @param vField
     * @return
     */
    @Select("SELECT latitude, longitude, " +
            "${uField} AS weatherU, " +
            "${vField} AS weatherV " +
            "FROM original_data " +
            "WHERE latitude BETWEEN #{latMin} AND #{latMax} " +
            "AND longitude BETWEEN #{lonMin} AND #{lonMax} " +
            "AND ts = #{time} " +
            "ORDER BY ts ASC")
    List<WeatherTypeTwoDimensionVo> queryTowByWeatherType(
            @Param("uField") String uField,
            @Param("vField") String vField,
            @Param("latMin") double latMin,
            @Param("latMax") double latMax,
            @Param("lonMin") double lonMin,
            @Param("lonMax") double lonMax,
            @Param("time")  String time
    );
    /**
     * 查询一维气象数据
     * @param latMin
     * @param latMax
     * @param lonMin
     * @param lonMax
     * @param uField
     * @return
     */
    @Select("SELECT latitude, longitude, " +
            "${uField} AS weatherU " +
            "FROM original_data " +
            "WHERE latitude BETWEEN #{latMin} AND #{latMax} " +
            "AND longitude BETWEEN #{lonMin} AND #{lonMax} " +
            "AND ts = #{time} " +
            "ORDER BY ts ASC")
    List<WeatherTypeTwoDimensionVo> queryOneByWeatherType(
            @Param("uField") String uField,
            @Param("latMin") double latMin,
            @Param("latMax") double latMax,
            @Param("lonMin") double lonMin,
            @Param("lonMax") double lonMax,
            @Param("time")  String time
    );


    @Insert("${sql}")
    void executeInsertSQL(@Param("sql") String sql);
}