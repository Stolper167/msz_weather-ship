package com.moonsail.weather.model;

import java.time.LocalDateTime;

public record WeatherPoint(
        LocalDateTime ts,   // 时间戳
        String grid,
        double longitude,   // 经度
        double latitude,    // 纬度
        float uValue,       // U分量 (海流东向速度)
        float vValue        // V分量 (海流北向速度)
) {}