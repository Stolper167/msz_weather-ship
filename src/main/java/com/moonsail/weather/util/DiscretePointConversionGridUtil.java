package com.moonsail.weather.util;

import com.moonsail.weather.entity.WeatherGridDataModel;
import com.moonsail.weather.enums.WeatherType;
import com.moonsail.weather.vo.WeatherTypeTwoDimensionVo;

import java.util.*;
import java.util.stream.*;

/**
 * @program: weather-ship
 * @description: 离散点数据转换网格数据
 * @author: 席璐伟
 * @create: 2025-11-27 10:37
 **/
public class DiscretePointConversionGridUtil {
    public static void gridPointData(WeatherGridDataModel result, List<WeatherTypeTwoDimensionVo> pointDataList, WeatherType type) {

        if (pointDataList == null || pointDataList.isEmpty()) {
            result.setLats(new float[0]);
            result.setLons(new float[0]);
            result.setU10(new float[0][0]);
            result.setV10(new float[0][0]);
            return;
        }

        // 1. 提取唯一纬度（北→南）和经度（从小到大）
        Set<Double> latSet = pointDataList.stream()
                .filter(p -> p.getLatitude() != null)
                .map(WeatherTypeTwoDimensionVo::getLatitude)
                .collect(Collectors.toSet());
        List<Double> latList = latSet.stream()
                .sorted(Collections.reverseOrder()) // 北→南：纬度从大到小
                .collect(Collectors.toList());

        // 1. 提取唯一纬度（北→南）和经度（需要处理原始值和转换后的值）
        Set<Double> lonSet = pointDataList.stream()
                .filter(p -> p.getLongitude() != null)
                .map(WeatherTypeTwoDimensionVo::getLongitude)
                .collect(Collectors.toSet());
        
        // 2. 构建原始经度值到转换后经度值的映射
        Map<Double, Double> originalToConvertedLonMap = new HashMap<>();
        for (Double originalLon : lonSet) {
            double normalized = ((originalLon % 360) + 360) % 360;
            boolean use360Format = isUse360LongitudeFormat(type);
            double convertedLon = use360Format ? normalized : (normalized > 180 ? normalized - 360 : normalized);
            originalToConvertedLonMap.put(originalLon, convertedLon);
        }
        
        // 3. 获取所有转换后的经度值并排序
        List<Double> convertedLonList = originalToConvertedLonMap.values().stream()
                .sorted()
                .collect(Collectors.toList());
        
        // 4. 检查是否跨越0°经线
        boolean is360Format = isUse360LongitudeFormat(type);
        boolean crossesZero = isCrossingZeroMeridian(convertedLonList, is360Format);
        
        List<Double> lonList;
        if (crossesZero) {
            lonList = sortCrossingLongitudes(convertedLonList, is360Format);
        } else {
            lonList = convertedLonList;
        }

        // 2. 构建网格坐标数组 + 经纬度→索引映射
        float[] lats = new float[latList.size()];
        float[] lons = new float[lonList.size()];
        Map<Double, Integer> latIndexMap = new HashMap<>();
        Map<Double, Integer> lonIndexMap = new HashMap<>();

        for (int i = 0; i < latList.size(); i++) {
            double latVal = latList.get(i);   // 使用原始 Double
            lats[i] = (float) latVal;
            latIndexMap.put(latVal, i);       // key 也是原始 Double
        }

        for (int i = 0; i < lonList.size(); i++) {
            double lonVal = lonList.get(i);
            lons[i] = (float) lonVal;
            lonIndexMap.put(lonVal, i);
        }
        
        // 构建原始经度值到索引的映射
        Map<Double, Integer> originalLonToIndexMap = new HashMap<>();
        for (Map.Entry<Double, Double> entry : originalToConvertedLonMap.entrySet()) {
            Double originalLon = entry.getKey();
            Double convertedLon = entry.getValue();
            Integer index = lonIndexMap.get(convertedLon);
            if (index != null) {
                originalLonToIndexMap.put(originalLon, index);
            }
        }

        // 3. 初始化网格数组（行=纬度数，列=经度数），全部 NaN
        int gridHeight = lats.length;
        int gridWidth = lons.length;
        float[][] u10 = new float[gridHeight][gridWidth];
        float[][] v10 = new float[gridHeight][gridWidth];

        for (float[] row : u10) Arrays.fill(row, Float.NaN);
        for (float[] row : v10) Arrays.fill(row, Float.NaN);

        // 4. 将点数据映射到网格（null → 保持 NaN）
        for (WeatherTypeTwoDimensionVo point : pointDataList) {
            if (point.getLatitude() == null || point.getLongitude() == null) {
                continue;
            }

            Integer yIndex = latIndexMap.get(point.getLatitude());
            Integer xIndex = originalLonToIndexMap.get(point.getLongitude());
            if (yIndex == null || xIndex == null) {
                continue; // 理论上不会发生，留作安全保护
            }

            if (point.getWeatherU() != null) {
                u10[yIndex][xIndex] = point.getWeatherU().floatValue();
            }
            if (point.getWeatherV() != null) {
                v10[yIndex][xIndex] = point.getWeatherV().floatValue();
            }
            // 若 current_u / current_v 为 null，则保持 NaN（表示无数据）
        }

        // 6. 写回结果模型，供渲染使用
        result.setLats(lats);
        result.setLons(lons);
        result.setU10(u10);
        result.setV10(v10);
    }

    /**
     * 判断是否使用0-360°经度格式
     * 风、温度、湿度、气压、能见度使用0-360°，其他使用-180到180°
     */
    private static boolean isUse360LongitudeFormat(WeatherType type) {
        return false; // 统一所有天气类型为-180~180°经度格式
    }
    
    /**
     * 检测经度数据是否跨越0°或180°经线
     */
    private static boolean isCrossingZeroMeridian(List<Double> lons, boolean is360Format) {
        List<Double> sortedLons = lons.stream()
                .sorted()
                .collect(Collectors.toList());
        
        double minLon = sortedLons.get(0);
        double maxLon = sortedLons.get(sortedLons.size() - 1);
        
        if (is360Format) {
            // 0-360格式下，如果数据同时包含接近0°和接近360°的值，则跨越0°经线
            return (maxLon - minLon) > 180.0;
        } else {
            // -180-180格式下，需要检测两种情况：
            // 1. 跨越0°经线：同时包含正数和负数
            // 2. 跨越180°经线：最大经度与最小经度之差大于180°
            boolean crossesZero = minLon < 0 && maxLon > 0;
            boolean crosses180 = (maxLon - minLon) > 180.0;
            
            return crossesZero || crosses180;
        }
    }
    
    /**
     * 处理跨越0°和180°经线的经度排序
     */
    private static List<Double> sortCrossingLongitudes(List<Double> normalizedLons, boolean is360Format) {
        List<Double> sorted = normalizedLons.stream().sorted().collect(Collectors.toList());
        
        if (is360Format) {
            // 0-360°格式：找到最大经度差值点作为分割点，将分割点右侧的点移到开头
            int breakIndex = 0;
            double maxDiff = 0;
            
            for (int i = 0; i < sorted.size() - 1; i++) {
                double diff = sorted.get(i + 1) - sorted.get(i);
                if (diff > maxDiff) {
                    maxDiff = diff;
                    breakIndex = i + 1;
                }
            }
            
            List<Double> result = new ArrayList<>();
            result.addAll(sorted.subList(breakIndex, sorted.size()));
            result.addAll(sorted.subList(0, breakIndex));
            
            return result;
        } else {
            // -180-180°格式：需要同时处理跨越0°和180°经线的情况
            
            // 检查数据是否跨越180°经线（最大经度与最小经度之差大于180°）
            double minLon = sorted.get(0);
            double maxLon = sorted.get(sorted.size() - 1);
            boolean crosses180 = (maxLon - minLon) > 180.0;
            
            if (crosses180) {
                // 跨越180°经线的情况（如白令海峡附近）
                // 找到最大的负经度索引，将正经度部分移到前面
                int lastNegativeIndex = -1;
                for (int i = 0; i < sorted.size(); i++) {
                    if (sorted.get(i) < 0) {
                        lastNegativeIndex = i;
                    } else {
                        break;
                    }
                }
                
                List<Double> result = new ArrayList<>();
                // 将正经度部分放在前面，负经度部分放在后面
                // 例如：[178, 179, -179, -178] 而不是 [-179, -178, 178, 179]
                if (lastNegativeIndex < sorted.size() - 1) {
                    result.addAll(sorted.subList(lastNegativeIndex + 1, sorted.size()));
                }
                if (lastNegativeIndex >= 0) {
                    result.addAll(sorted.subList(0, lastNegativeIndex + 1));
                }
                
                return result;
            } else {
                // 普通情况（不跨越180°经线），保持原有的排序[-180, ..., -1, 0, 1, ..., 180]
                return sorted;
            }
        }
    }

}