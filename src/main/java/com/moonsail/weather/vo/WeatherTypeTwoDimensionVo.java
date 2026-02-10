package com.moonsail.weather.vo;

import com.baomidou.mybatisplus.annotation.TableField;
import lombok.Data;

/**
 * @program: weather-ship
 * @description:
 * @author: 席璐伟
 * @create: 2025-11-27 10:28
 **/
@Data
public class WeatherTypeTwoDimensionVo {
    private Double latitude;// 纬度

    private Double longitude;// 经度

    private Double weatherU;// 气象数据U分量

    private Double weatherV;// 气象数据V分量
}
