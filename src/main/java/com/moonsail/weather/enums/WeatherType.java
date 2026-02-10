package com.moonsail.weather.enums;

import java.util.Arrays;

/**
 * @program: weather-ship
 * @description: 气象类型
 * @author: 席璐伟
 * @create: 2025-11-28 14:57
 **/
public enum WeatherType {

    WIND("wind", "风", "wind_u", "wind_v"),
    CURRENT("current", "水流", "current_u", "current_v"),
    WAVE("wave", "浪", "wave_height", "wave_direction"),
    SWELL("swell", "涌", "swell_height", "swell_direction"),
    ICE_CURRENT("iceCurrent", "冰流", "ice_current_u", "ice_current_v"),
    ICE_AGE("iceAge", "冰龄", "ice_age",""),
    ICE_THICKNESS("iceThickness", "冰厚", "ice_thickness",""),
    ICE_AREA_FRACTION("iceAreaFraction", "冰面积", "ice_area_fraction",""),
    TEMPERATURE("temperature", "温度", "temperature",""),
    RELATIVE_HUMIDITY("relativeHumidity", "相对湿度", "relative_humidity",""),
    PRESSURE("pressure", "气压", "pressure",""),
    VISIBILITY("visibility", "能见度", "visibility","");


    final String typeCode;// 类型编码
    final String typeName;// 类型名称
    final String uField;  // U分量字段名
    final String vField;  // V分量字段名

    WeatherType(String typeCode, String typeName, String uField, String vField) {
        this.typeCode = typeCode;
        this.typeName = typeName;
        this.uField = uField;
        this.vField = vField;
    }

    public String getTypeCode() {
        return typeCode;
    }

    public String getTypeName() {
        return typeName;
    }
    public String getUField() {
        return uField;
    }
    public String getVField() {
        return vField;
    }

    public static WeatherType fromCode(String code) {
        return Arrays.stream(values())
                .filter(t -> t.typeCode.equals(code))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("没有找到对应的气象类型: " + code));
    }

    // 判断是否为标量数据（只有单一值，没有V分量）
    public boolean isScalar() {
        return this.vField == null || this.vField.isEmpty();
    }
}
