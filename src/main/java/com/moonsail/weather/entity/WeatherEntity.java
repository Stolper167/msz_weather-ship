package com.moonsail.weather.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.moonsail.orm.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.awt.*;
import java.sql.Timestamp;
import java.util.Date;

/**
 * @program: weather-ship
 * @description: 气象数据模型
 * @author: 席璐伟
 * @create: 2025-11-25 10:45
 **/
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("original_data")
public class WeatherEntity extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /**
     * 时间戳
     */
    @TableField(value = "ts")
    private Timestamp ts;

    @TableField(value = "location")
    private String location;// 位置

    @TableField(value = "latitude")
    private Double latitude;// 纬度-0~90°

    @TableField(value = "longitude")
    private Double longitude;// 经度-0~180°

    @TableField(value = "wind_u")
    private Double windU;// 东西风速U分量

    @TableField(value = "wind_v")
    private Double windV;// 南北风速V分量

    @TableField(value = "current_u")
    private Double currentU;// 海流U分量

    @TableField(value = "current_v")
    private Double currentV;// 海流V分量

    @TableField(value = "wave_direction")
    private Double waveDirection;// 海浪方向

    @TableField(value = "wave_height")
    private Double waveHeight;// 海浪高度

    @TableField(value = "swell_direction")
    private Double swellDirection;// 浪向

    @TableField(value = "swell_height")
    private Double swellHeight;// 浪高

    @TableField(value = "ice_current_u")
    private Double iceCurrent_u;// 冰流U分量

    @TableField(value = "ice_current_v")
    private Double iceCurrent_v;// 冰流V分量

    @TableField(value = "ice_age")
    private Double iceAge;// 冰龄

    @TableField(value = "ice_thickness")
    private Double iceThickness;// 冰厚

    @TableField(value = "ice_area_fraction")
    private Double iceAreaFraction;// 冰面积

    @TableField(value = "temperature")
    private Double temperature;// 温度

    @TableField(value = "relative_humidity")
    private Double relativeHumidity;// 相对湿度

    @TableField(value = "pressure")
    private Double pressure;// 气压

    @TableField(value = "visibility")
    private Double visibility;// 能见度

    /**
     * 表名tag(映射网格)
     */
    @TableField(value = "grid_10x10")
    private String grid_10x10;


}