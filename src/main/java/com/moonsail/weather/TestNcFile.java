package com.moonsail.weather;

import ucar.ma2.Array;
import ucar.ma2.Index;
import ucar.nc2.Variable;
import ucar.nc2.dataset.NetcdfDataset;
import ucar.nc2.dataset.NetcdfDatasets;

import java.io.File;

public class TestNcFile {

    public static void main(String[] args) {
        // ⚠️ 修改为你电脑上该文件的实际路径
        String filePath = "D:\\fang_\\xwechat_files\\wxid_to5o2krjlaib22_a5c4\\msg\\file\\2025-12\\global_20251218_12_f006.nc";

        try (NetcdfDataset ncfile = NetcdfDatasets.openDataset(filePath)) {
            System.out.println("=== 开始解析文件: " + filePath + " ===");

            // 1. 尝试查找常见变量 (根据你的业务逻辑)
            // 假设是 current (海流) 或 wind (风)
            Variable v = findVariable(ncfile, new String[]{"uo", "u10", "u-component", "vis", "t2"});

            if (v == null) {
                System.out.println("❌ 未找到常见的数据变量，请检查文件内容。");
                // 打印所有变量名供参考
                ncfile.getVariables().forEach(var -> System.out.println("包含变量: " + var.getFullName()));
                return;
            }

            System.out.println("✅ 找到变量: " + v.getFullName() + ", 单位: " + v.getUnitsString());

            // 2. 读取数据和网格
            Array data = v.read();
            // 这里简化处理，假设最后两个维度是 lat, lon
            // 如果有 time/depth 维度，这里简单压缩一下
            data = data.reduce();

            int height = data.getShape()[0]; // lat
            int width = data.getShape()[1];  // lon
            Index idx = data.getIndex();

            // 3. 读取经纬度变量
            Variable latVar = findVariable(ncfile, new String[]{"lat", "latitude"});
            Variable lonVar = findVariable(ncfile, new String[]{"lon", "longitude"});
            Array latArr = latVar.read();
            Array lonArr = lonVar.read();

            double startLat = latArr.getDouble(0);
            double stepLat = (latArr.getSize() > 1) ? latArr.getDouble(1) - latArr.getDouble(0) : 0.25;
            double startLon = lonArr.getDouble(0);
            double stepLon = (lonArr.getSize() > 1) ? lonArr.getDouble(1) - lonArr.getDouble(0) : 0.25;

            System.out.println("\n--- 抽样数据验证 (前 10 个有效点) ---");
            int count = 0;

            // 遍历打印
            for (int i = 0; i < height; i++) {
                for (int j = 0; j < width; j++) {
                    float val = data.getFloat(idx.set(i, j));

                    // 过滤无效值
                    if (!Float.isNaN(val) && Math.abs(val) < 1.0e10) {
                        double lat = startLat + (i * stepLat);
                        double lon = startLon + (j * stepLon);
                        if (lon > 180) {
                            lon -= 360;
                        }

                        // 模拟代码中的 grid 生成逻辑
                        String gridKey = String.format("%.4f,%.4f", lon, lat);

                        System.out.printf("Row %d: 经度=%.4f | 纬度=%.4f | GridKey=[%s] | 原始值=%s\n",
                                count, lon, lat, gridKey, val); // %s 输出原始 float，不进行格式化修饰

                        count++;
                        if (count >= 10) {
                            return; // 只看前10个
                        }
                    }
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static Variable findVariable(NetcdfDataset nc, String[] keywords) {
        for (Variable v : nc.getVariables()) {
            String name = v.getShortName().toLowerCase();
            for (String key : keywords) {
                if (name.equals(key.toLowerCase()) || name.contains(key.toLowerCase())) return v;
            }
        }
        return null;
    }
}