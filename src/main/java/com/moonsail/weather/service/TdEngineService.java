package com.moonsail.weather.service;

import com.moonsail.weather.mapper.WeatherMapper;
import com.moonsail.weather.model.WeatherPoint;
import com.moonsail.weather.util.WeatherUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

@Slf4j
@Service
public class TdEngineService {

    private final WeatherMapper weatherMapper;
    private static final DateTimeFormatter ISO_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

    public TdEngineService(WeatherMapper weatherMapper) {
        this.weatherMapper = weatherMapper;
    }

    public void insertBatch(String dataType, List<WeatherPoint> points) {
        if (points == null || points.isEmpty()) {
            return;
        }

        long start = System.currentTimeMillis();
        Map<String, List<WeatherPoint>> groupedData = points.stream().collect(Collectors.groupingBy(p -> WeatherUtil.getGrid10x10(p.latitude(), p.longitude())));

        AtomicInteger totalSuccess = new AtomicInteger(0);

        groupedData.entrySet().parallelStream().forEach(entry -> {
            String gridTag = entry.getKey();
            List<WeatherPoint> batch = entry.getValue();
            String tableName = WeatherUtil.getSubTableName(gridTag);

            try {
                int subBatchSize = 1000;
                for (int i = 0; i < batch.size(); i += subBatchSize) {
                    int end = Math.min(i + subBatchSize, batch.size());
                    List<WeatherPoint> subList = batch.subList(i, end);

                    String sql = buildSql(tableName, gridTag, dataType, subList);
                    if (sql != null) {
                        weatherMapper.executeInsertSQL(sql);
                        totalSuccess.addAndGet(subList.size());
                    }
                }
            } catch (Exception e) {
                log.error("网格[{}]写入失败: {}", gridTag, e.getMessage());
            }
        });

        long cost = System.currentTimeMillis() - start;
        log.info("批次入库完成 | 类型: {} | 总点数: {} | 耗时: {} ms | 速度: {} points/sec", dataType, totalSuccess.get(), cost, (cost > 0 ? totalSuccess.get() * 1000L / cost : 0));
    }

    private String buildSql(String tableName, String tagValue, String dataType, List<WeatherPoint> points) {
        String columns = determineColumns(dataType);
        if (columns == null) {
            return null;
        }

        StringBuilder sb = new StringBuilder(points.size() * 100);
        sb.append("INSERT INTO ").append(tableName).append(" USING original_data TAGS ('").append(tagValue).append("') ").append("(").append(columns).append(") VALUES ");

        boolean first = true;
        for (WeatherPoint point : points) {
            if (isInvalid(point.uValue()) && isInvalid(point.vValue())) {
                continue;
            }

            if (!first) {
                sb.append(", ");
            }
            appendValueFragment(sb, dataType, point);
            first = false;
        }

        if (first) {
            return null;
        }
        return sb.toString();
    }

    private String determineColumns(String dataType) {
        String base = "ts, grid, location, latitude, longitude";

        if (dataType.contains("wave")) return base + ", wave_height, wave_direction";
        if (dataType.contains("swell")) return base + ", swell_height, swell_direction";
        if (dataType.contains("current") && !dataType.contains("ice")) return base + ", current_u, current_v";
        if (dataType.contains("wind") || dataType.contains("ori_wind")) return base + ", wind_u, wind_v";
        if (dataType.contains("velocity")) return base + ", ice_current_u, ice_current_v";
        if (dataType.contains("temperature") || dataType.equals("tmp"))
            return base + ", temperature, relative_humidity";
        if (dataType.contains("visibility")) return base + ", visibility, pressure";
        if (dataType.contains("thickness")) return base + ", ice_thickness";
        if (dataType.contains("fraction")) return base + ", ice_area_fraction";
        if (dataType.contains("age")) return base + ", ice_age";

        return null;
    }

    private void appendValueFragment(StringBuilder sb, String dataType, WeatherPoint point) {
        sb.append("('").append(point.ts().format(ISO_FMT)).append("'");
        sb.append(", '").append(point.grid()).append("'");
        sb.append(", 'POINT(").append(point.longitude()).append(" ").append(point.latitude()).append(")'");
        sb.append(", ").append(point.latitude());
        sb.append(", ").append(point.longitude());

        boolean isDoubleValue = dataType.contains("wave") || dataType.contains("swell") || (dataType.contains("current") && !dataType.contains("ice")) || dataType.contains("wind") || dataType.contains("velocity") || dataType.contains("ori_wind") || dataType.contains("temperature") || dataType.equals("tmp") || dataType.contains("visibility");

        if (isDoubleValue) {
            sb.append(", ");
            appendFloat(sb, point.uValue());
            sb.append(", ");
            appendFloat(sb, point.vValue());
        } else {
            sb.append(", ");
            appendFloat(sb, point.uValue());
        }
        sb.append(")");
    }

    private void appendFloat(StringBuilder sb, float val) {
        if (Float.isNaN(val) || Float.isInfinite(val)) {
            sb.append("NULL");
        } else {
            sb.append(val);
        }
    }

    private boolean isInvalid(float val) {
        return Float.isInfinite(val) || Math.abs(val + 9999.0) < 0.1;
    }
}