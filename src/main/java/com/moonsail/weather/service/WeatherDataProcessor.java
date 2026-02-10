package com.moonsail.weather.service;

import com.moonsail.core.exception.CustomException;
import com.moonsail.core.exception.ResultCodeEnum;
import com.moonsail.weather.model.WeatherPoint;
import com.moonsail.weather.vo.MinioFileVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import ucar.ma2.Array;
import ucar.ma2.Index;
import ucar.nc2.Variable;
import ucar.nc2.dataset.NetcdfDataset;
import ucar.nc2.dataset.NetcdfDatasets;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
public class WeatherDataProcessor {

    @Autowired
    private LocalStorageService localStorageService;
    @Autowired
    private TdEngineService tdEngineService;

    private static final Pattern TIME_PATTERN = Pattern.compile("(\\d{8})[_/](\\d{2}).*?_f(\\d+)");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMddHH");

    public void processLocalWeatherFile(String localBucket, MinioFileVO fileVO) {
        String fileName = fileVO.fileName();
        log.info("WeatherDataProcessor --> 开始处理文件: {}", fileName);

        File tempFile = null;
        try {
            try (InputStream in = localStorageService.getLocalFileStream(localBucket, fileName)) {
                String suffix = fileName.contains(".") ? fileName.substring(fileName.lastIndexOf(".")) : ".tmp";
                tempFile = File.createTempFile("weather_", suffix);
                Files.copy(in, tempFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                throw new CustomException(ResultCodeEnum.UNKNOWN.getCode(), "文件下载失败: " + fileName, e);
            }

            try (NetcdfDataset ncfile = NetcdfDatasets.openDataset(tempFile.getAbsolutePath())) {
                processNetCDF(ncfile, fileName);
            } catch (IOException e) {
                throw new CustomException(ResultCodeEnum.UNKNOWN.getCode(), "NetCDF库无法打开文件: " + fileName, e);
            }

        } catch (CustomException e) {
            throw e;
        } catch (Exception e) {
            log.error("解析异常 [{}]: {}", fileName, e.getMessage(), e);
        } finally {
            if (tempFile != null && tempFile.exists()) {
                try {
                    Files.delete(tempFile.toPath());
                } catch (IOException ignored) {
                }
            }
        }
    }

    private void processNetCDF(NetcdfDataset ncfile, String originalFileName) throws Exception {
        String dataType = extractDataType(originalFileName);

        Variable var1 = null;
        Variable var2 = null;

        if (dataType.contains("wind") || dataType.contains("current") || dataType.contains("velocity") || dataType.contains("ori_wind")) {
            var1 = findVariable(ncfile, new String[]{
                    "u-component", "U_component", "u_wind", "UGRD", "u", "10u", "u10", "siu", "uice", "vxsi", "uo"
            });
            var2 = findVariable(ncfile, new String[]{
                    "v-component", "V_component", "v_wind", "VGRD", "v", "10v", "v10", "siv", "vice", "vysi", "vo"
            });
        }
        else if (dataType.contains("wave") || dataType.contains("swell")) {
            var1 = findVariable(ncfile, new String[]{"height", "sights", "HTSGW", "SWELL", "VHM0"});
            var2 = findVariable(ncfile, new String[]{"direction", "dir", "WVDIR", "DIRPW", "VMDR"});
        }
        else if (dataType.contains("tmp") || dataType.contains("temperature")) {
            var1 = findVariable(ncfile, new String[]{"temp", "t2m", "TMP", "Temperature", "2T", "t", "t2"});
            var2 = findVariable(ncfile, new String[]{"relative_humidity", "humidity", "rh", "r", "2r", "hur"});
        }
        else if (dataType.contains("visibility")) {
            var1 = findVariable(ncfile, new String[]{"vis", "VIS", "visibility"});
            var2 = findVariable(ncfile, new String[]{"pressure", "pres", "msl", "prmsl", "PRMSL", "sp"});
        }
        else {
            var1 = findDataVariableGuess(ncfile);
        }

        if (var1 == null) {
            String varList = ncfile.getVariables().stream().map(Variable::getFullName).toList().toString();
            throw new CustomException(ResultCodeEnum.UNKNOWN.getCode(),
                    String.format("未找到匹配变量! 文件: [%s], 类型: [%s]。现有变量: %s", originalFileName, dataType, varList));
        }

        log.info("变量映射: Type={} -> Var1=[{}] {}", dataType, var1.getFullName(), (var2 != null ? ", Var2=[" + var2.getFullName() + "]" : ""));

        // 读取数据
        Array data1 = readFirstSlice(var1);
        Array data2 = (var2 != null) ? readFirstSlice(var2) : null;

        GridCoords gridCoords = extractGridCoords(ncfile);
        LocalDateTime validTime = parseTimeFromFilename(originalFileName);

        if (originalFileName.contains("ice-age") || dataType.contains("age")) {
            validTime = validTime.withHour(0).withMinute(0).withSecond(0).withNano(0);
        }

        List<WeatherPoint> points = new ArrayList<>();
        int height = (int) data1.getShape()[0];
        int width = (int) data1.getShape()[1];
        Index idx1 = data1.getIndex();
        Index idx2 = (data2 != null) ? data2.getIndex() : null;

        for (int i = 0; i < height; i++) {
            for (int j = 0; j < width; j++) {
                float v1 = data1.getFloat(idx1.set(i, j));
                float v2 = (data2 != null) ? data2.getFloat(idx2.set(i, j)) : 0.0f;

                if (isValid(v1)) {
                    double lat = gridCoords.getLat(i);
                    double lon = gridCoords.getLon(j);
                    String gridKey = String.format("%.4f,%.4f", lon, lat);

                    points.add(new WeatherPoint(validTime, gridKey, lon, lat, v1, v2));
                }
            }
        }

        log.info("[入库中] 文件: {}, 预测时间: {}, 待入库点数: {}", originalFileName, validTime, points.size());
        tdEngineService.insertBatch(dataType, points);
    }

    private LocalDateTime parseTimeFromFilename(String filename) {
        Matcher matcher = TIME_PATTERN.matcher(filename);
        if (matcher.find()) {
            try {
                String dateStr = matcher.group(1);
                String hourStr = matcher.group(2);
                String offsetStr = matcher.group(3);
                LocalDateTime baseTime = LocalDateTime.parse(dateStr + hourStr, DATE_FMT);
                int forecastHours = Integer.parseInt(offsetStr);
                return baseTime.plusHours(forecastHours);
            } catch (Exception e) {
                log.error("文件名时间格式错误: {}", filename, e);
                throw new CustomException(ResultCodeEnum.UNKNOWN.getCode(), "文件名时间解析失败: " + filename);
            }
        }
        throw new CustomException(ResultCodeEnum.UNKNOWN.getCode(), "文件名未包含标准预测时间格式(YYYYMMDD...fXXX): " + filename);
    }

    private Array readFirstSlice(Variable v) throws Exception {
        int rank = v.getRank();
        int[] shape = v.getShape();
        int[] origin = new int[rank];
        int[] size = new int[rank];
        for (int i = 0; i < rank; i++) {
            if (i >= rank - 2) {
                size[i] = shape[i];
            } else {
                size[i] = 1;
            }
        }
        return v.read(origin, size).reduce();
    }

    private static class GridCoords {
        double startLat, startLon, stepLat, stepLon;

        double getLat(int i) {
            return startLat + (i * stepLat);
        }

        double getLon(int j) {
            double l = startLon + (j * stepLon);
            return l > 180 ? l - 360 : l;
        }
    }

    private GridCoords extractGridCoords(NetcdfDataset nc) {
        GridCoords coords = new GridCoords();
        coords.startLat = -80.0;
        coords.stepLat = 0.25;
        coords.startLon = 0.0;
        coords.stepLon = 0.25;
        try {
            Variable latVar = findVariable(nc, new String[]{"lat", "latitude"});
            Variable lonVar = findVariable(nc, new String[]{"lon", "longitude"});
            if (latVar != null && lonVar != null) {
                Array latArr = latVar.read();
                Array lonArr = lonVar.read();
                coords.startLat = latArr.getDouble(0);
                coords.startLon = lonArr.getDouble(0);
                if (latArr.getSize() > 1) {
                    coords.stepLat = latArr.getDouble(1) - latArr.getDouble(0);
                }
                if (lonArr.getSize() > 1) {
                    coords.stepLon = lonArr.getDouble(1) - lonArr.getDouble(0);
                }
            }
        } catch (Exception ignored) {
        }
        return coords;
    }

    private Variable findVariable(NetcdfDataset nc, String[] keywords) {
        for (Variable v : nc.getVariables()) {
            String name = v.getShortName();
            String lowerName = name.toLowerCase();
            String desc = (v.getDescription() != null) ? v.getDescription().toLowerCase() : "";
            for (String key : keywords) {
                boolean isMatch;
                if (key.length() <= 3) {
                    isMatch = lowerName.equals(key.toLowerCase());
                } else {
                    isMatch = lowerName.contains(key.toLowerCase()) || desc.contains(key.toLowerCase());
                }
                if (isMatch) {
                    return v;
                }
            }
        }
        return null;
    }

    private Variable findDataVariableGuess(NetcdfDataset nc) {
        for (Variable v : nc.getVariables()) {
            if (v.getRank() >= 2) {
                String name = v.getShortName().toLowerCase();
                if (!name.contains("lat") && !name.contains("lon") && !name.contains("time")) {
                    return v;
                }
            }
        }
        return null;
    }

    private boolean isValid(float val) {
        if (Float.isNaN(val) || Float.isInfinite(val)) {
            return false;
        }
        if (Math.abs(val) > 1.0e10) {
            return false;
        }
        return !(val < -1000);
    }

    private String extractDataType(String fileName) {
        String cleanName = fileName.startsWith("/") ? fileName.substring(1) : fileName;
        String[] parts = cleanName.split("/");
        if (parts.length > 0) {
            if (!"binary".equals(parts[0])) {
                return parts[0];
            } else if (parts.length > 1) {
                return parts[1];
            }
        }
        return "unknown";
    }
}