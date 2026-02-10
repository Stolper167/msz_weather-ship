package com.moonsail.weather.service;

import com.moonsail.weather.vo.MinioFileVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.List;

@Slf4j
@Service
public class WeatherSyncManager {

    private final RemoteSyncService remoteSyncService;
    private final LocalStorageService localStorageService;
    private final WeatherDataProcessor weatherDataProcessor;

    public WeatherSyncManager(RemoteSyncService remoteSyncService,
                              LocalStorageService localStorageService,
                              WeatherDataProcessor weatherDataProcessor) {
        this.remoteSyncService = remoteSyncService;
        this.localStorageService = localStorageService;
        this.weatherDataProcessor = weatherDataProcessor;
    }

    /**
     * 执行同步与处理任务
     * @param syncEnabled true=从远端同步并处理; false=仅处理本地已有文件
     */
    public void syncAndProcess(String remoteBucket, String localBucket, String rootPath, boolean syncEnabled) {
        if (syncEnabled) {
            log.info("=== 启动 [全量同步模式]: 扫描远端 -> 下载 -> 解析 -> 入库 ===");
            processWithRemoteSync(remoteBucket, localBucket, rootPath);
        } else {
            log.info("=== 启动 [本地处理模式]: 扫描本地 -> 解析 -> 入库 (跳过下载) ===");
            processLocalOnly(localBucket, rootPath);
        }
        log.info("=== 任务执行完成 ===");
    }

    /**
     * 模式A: 远端同步模式
     */
    private void processWithRemoteSync(String remoteBucket, String localBucket, String rootPath) {
        // 1. 扫描远端
        List<MinioFileVO> targetFiles = remoteSyncService.findLatestFilesForEachCategory(remoteBucket, rootPath);
        log.info("远端发现文件数: {}", targetFiles.size());

        // 2. 遍历处理 (下载 + 解析)
        for (MinioFileVO file : targetFiles) {
            try {
                downloadAndParse(remoteBucket, localBucket, file);
            } catch (Exception e) {
                log.error("文件处理中断 [{}]: {}", file.fileName(), e.getMessage());
            }
        }
    }

    /**
     * 模式B: 纯本地模式
     */
    private void processLocalOnly(String localBucket, String rootPath) {
        // 1. 扫描本地 (使用新加的方法)
        List<MinioFileVO> localFiles = localStorageService.findLatestFilesLocal(localBucket, rootPath);
        log.info("本地发现文件数: {}", localFiles.size());

        for (MinioFileVO file : localFiles) {
            try {
                weatherDataProcessor.processLocalWeatherFile(localBucket, file);
            } catch (Exception e) {
                log.error("本地文件解析中断 [{}]: {}", file.fileName(), e.getMessage());
            }
        }
    }

    /**
     * 下载并解析的原子操作
     */
    private void downloadAndParse(String remoteBucket, String localBucket, MinioFileVO file) {
        String fileName = file.fileName();
        long size = file.size();

        // 1. 检查本地是否存在
        boolean exists = localStorageService.exists(localBucket, fileName, size);

        if (exists) {
            log.info("跳过下载 (本地已存在): {}", fileName);
        } else {
            log.info("开始下载: {}", fileName);
            try (InputStream remoteStream = remoteSyncService.getFileStream(remoteBucket, fileName)) {
                localStorageService.uploadStream(localBucket, fileName, remoteStream, size, "application/octet-stream");
                log.info("下载完成: {}", fileName);
            } catch (Exception e) {
                log.error("下载失败: {}", fileName, e);
                return;
            }
        }

        // 3. 解析并入库
        weatherDataProcessor.processLocalWeatherFile(localBucket, file);
    }
}