package com.moonsail.weather.task;

import com.moonsail.weather.service.WeatherSyncManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class WeatherDataSyncTask {

    @Autowired
    private WeatherSyncManager weatherSyncManager;

    @Value("${weather.sync.remote-bucket}")
    private String remoteBucket;

    @Value("${weather.sync.local-bucket}")
    private String localBucket;

    @Value("${weather.sync.root-path}")
    private String rootPath;

    @Value("${weather.sync.enabled:true}")
    private boolean syncEnabled;

    /**
     * 定时任务
     */
    @Scheduled(cron = "0 0 1,4,7,10,13,16,19,22 * * ?")
    public void syncWeatherData() {
        log.info("定时任务触发 (SyncEnabled={})", syncEnabled);
        try {
            long start = System.currentTimeMillis();

            weatherSyncManager.syncAndProcess(remoteBucket, localBucket, rootPath, syncEnabled);

            long duration = System.currentTimeMillis() - start;
            log.info("定时任务执行结束，耗时: {} ms", duration);
        } catch (Exception e) {
            log.error("定时任务执行异常", e);
        }
    }
}