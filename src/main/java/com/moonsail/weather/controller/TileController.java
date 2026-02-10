package com.moonsail.weather.controller;

import com.moonsail.core.exception.CustomException;
import com.moonsail.core.exception.ResultCodeEnum;
import com.moonsail.weather.dto.TileDto;
import com.moonsail.weather.entity.WeatherGridDataModel;
import com.moonsail.weather.enums.WeatherType;
import com.moonsail.weather.service.StyleRgbaRenderService;
import com.moonsail.weather.service.TileWeatherService;
import com.moonsail.weather.util.ParamValidatorUtil;
import com.moonsail.weather.util.TileLonLatUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.concurrent.TimeUnit;

/**
 * @program: weather-ship
 * @description: 瓦片接口
 * @author: 席璐伟
 * @create: 2025-11-25 10:58
 **/
@Tag(name = "瓦片接口")
@RestController
@RequestMapping("/tile")
@Slf4j
public class TileController {

    @Autowired
    private StyleRgbaRenderService rgbaRenderService;

    @Autowired
    private TileWeatherService tileWeatherService;

    @Operation(summary = "根据传过来的xyz,返回一个rgba的图片")
    @GetMapping("/{weatherType}/{z}/{x}/{y}")
    public ResponseEntity<byte[]> getTileRgbaByXYZ(
            @Parameter(description = "气象类型：wind，current，wave，swell，iceCurrent，iceAge，iceThickness，iceAreaFraction，temperature，relativeHumidity，pressure，visibility")
            @PathVariable String weatherType,
            @Parameter(description = "缩放层级，取值范围 [1-18]")
            @PathVariable Integer z,
            @Parameter(description = "X 坐标")
            @PathVariable Integer x,
            @Parameter(description = "Y 坐标")
            @PathVariable Integer y,
            @Parameter(description = "时间戳，格式为 yyyy-MM-dd HH:mm:ss")
            @RequestParam String time) {

        // 创建TileDto对象并设置参数
        TileDto tileDto = new TileDto();
        tileDto.setX(x);
        tileDto.setY(y);
        tileDto.setZ(z);
        tileDto.setTime(time);
        tileDto.setWeatherType(weatherType);

        // 参数校验-----------由于数据库数据密度，z在10的级别下只会查询到一个点的数据，在6，7级别下勉强可以看到可以渲染出来的图片
        if (tileDto.getTime() == null || tileDto.getTime().isEmpty()) {
            throw new CustomException(ResultCodeEnum.PARAMS_CHECK_FAIL.getCode(), "时间不能为空");
        }
        if (!ParamValidatorUtil.isValidDateTimeFormat(tileDto.getTime())) {
            throw new CustomException(ResultCodeEnum.PARAM_FORMAT_ERROR.getCode(), "时间格式错误");
        }
        if (tileDto.getZ() == null || tileDto.getX() == null || tileDto.getY() == null) {
            throw new CustomException(ResultCodeEnum.PARAMS_CHECK_FAIL.getCode(), "XYZ参数不能为空");
        }
        if (tileDto.getZ() < 1 || tileDto.getZ() > 18) {
            throw new CustomException(ResultCodeEnum.PARAMS_CHECK_FAIL.getCode(), "Z轴参数错误");
        }
        if ("x".equals(ParamValidatorUtil.validateXY(tileDto))) {
            throw new CustomException(ResultCodeEnum.PARAMS_CHECK_FAIL.getCode(), "X轴参数错误");
        }
        if ("y".equals(ParamValidatorUtil.validateXY(tileDto))) {
            throw new CustomException(ResultCodeEnum.PARAMS_CHECK_FAIL.getCode(), "Y轴参数错误");
        }
        if ("xy".equals(ParamValidatorUtil.validateXY(tileDto))) {
            throw new CustomException(ResultCodeEnum.PARAMS_CHECK_FAIL.getCode(), "X轴Y轴参数错误");
        }

        // 气象数据类型
        if (weatherType == null || weatherType.isEmpty()) {
            throw new CustomException(ResultCodeEnum.PARAMS_CHECK_FAIL.getCode(), "气象类型不能为空");
        }
        boolean isValidWeatherType = true;
        for (WeatherType e : WeatherType.values()) {
            if (e.getTypeCode().equals(weatherType)) {
                isValidWeatherType = false;
                break;
            }
        }
        if (isValidWeatherType) {
            throw new CustomException(ResultCodeEnum.PARAMS_CHECK_FAIL.getCode(), "气象类型不匹配");
        }


        // 瓦片经纬度范围
        log.info("开始转换瓦片Z,X,Y：{}，{}，{}.气象类型: {}.时间：{}", tileDto.getZ(), tileDto.getX(), tileDto.getY(), weatherType, tileDto.getTime());
        double[] tileBbox = TileLonLatUtil.tileToBbox(tileDto.getX(), tileDto.getY(), tileDto.getZ());
        double lonMin = tileBbox[0], latMin = tileBbox[1];
        double lonMax = tileBbox[2], latMax = tileBbox[3];

        // 查询风场数据
        WeatherGridDataModel weatherGridDataModel = tileWeatherService.queryWeatherData(lonMin, lonMax, latMin, latMax, tileDto);

        byte[] imageData;
        try {
            log.info("开始渲染瓦片RGBA图片");
            // 渲染瓦片RGBA图片
            imageData = rgbaRenderService.renderRgbaTile(weatherGridDataModel, tileBbox, tileDto.getWeatherType());
        } catch (Exception e) {
            log.error("生成图片异常：", e);
            throw new CustomException(ResultCodeEnum.UNKNOWN.getCode(), "无法将 BufferedImage 转换为字节数组");
        }

        // 返回PNG字节流
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
//                .cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS))
                .body(imageData);

    }

}
