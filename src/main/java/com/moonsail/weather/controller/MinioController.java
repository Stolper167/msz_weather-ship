package com.moonsail.weather.controller;

import com.moonsail.core.bean.Result;
import com.moonsail.core.exception.ResultCodeEnum;
import com.moonsail.weather.service.WeatherSyncManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/minio")
public class MinioController {

    @Autowired
    WeatherSyncManager weatherSyncManager;

    @Value("${weather.sync.remote-bucket}")
    private String remoteBucket;

    @Value("${weather.sync.local-bucket}")
    private String localBucket;

    @Value("${weather.sync.root-path}")
    private String rootPath;

    @Value("${weather.sync.enabled:true}")
    private boolean syncEnabled;

    /**
     * 启动气象数据同步任务
     * 从远端MinIO同步最新气象数据到本地，并解析存储到TDengine
     */
    @GetMapping("/sync")
    public Result<String> sync() {
        try {
            log.info("开始执行气象数据同步任务");
            // 使用配置文件中的参数
            weatherSyncManager.syncAndProcess(remoteBucket, localBucket, rootPath, syncEnabled);
            log.info("气象数据同步任务执行完成");
            return Result.ok("气象数据同步任务执行完成");
        } catch (Exception e) {
            log.error("气象数据同步任务执行失败", e);
            return Result.fail(ResultCodeEnum.UNKNOWN.getCode(), "同步任务执行失败: " + e.getMessage());
        }
    }
}