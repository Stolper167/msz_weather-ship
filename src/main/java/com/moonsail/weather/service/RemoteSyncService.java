package com.moonsail.weather.service;

import com.moonsail.core.exception.CustomException;
import com.moonsail.core.exception.ResultCodeEnum;
import com.moonsail.weather.vo.MinioFileVO;
import io.minio.GetObjectArgs;
import io.minio.ListObjectsArgs;
import io.minio.MinioClient;
import io.minio.Result;
import io.minio.messages.Item;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Slf4j
@Service
public class RemoteSyncService {

    private final MinioClient minioClient;

    public RemoteSyncService(@Qualifier("remoteMinioClient") MinioClient minioClient) {
        this.minioClient = minioClient;
    }

    public List<MinioFileVO> findLatestFilesForEachCategory(String bucketName, String rootPath) {
        List<MinioFileVO> resultFileList = new ArrayList<>();
        String validRoot = normalizePath(rootPath);

        log.info("RemoteSyncService --> 开始智能扫描: 寻找每个分类的最新批次文件...");

        try {
            // 1. 获取根目录下的所有子目录（即分类，如 wind/, wave/）
            List<String> categories = listDirectories(bucketName, validRoot);

            for (String categoryPath : categories) {
                if (categoryPath.startsWith("binary") || categoryPath.contains("/binary")) {
                    log.info("跳过旧数据目录: {}", categoryPath);
                    continue;
                }

                try {
                    // 2. 在分类下找最大的日期目录 (例如 20251210)
                    String maxDateDir = findMaxDirectory(bucketName, categoryPath);
                    if (maxDateDir == null) {
                        continue;
                    }

                    // 3. 在日期下找最大的小时目录 (例如 12)
                    String maxHourDir = findMaxDirectory(bucketName, maxDateDir);
                    if (maxHourDir == null) {
                        continue;
                    }

                    log.info("锁定 [{}] 最新批次: {}", categoryPath, maxHourDir);

                    // 4. 获取该最终目录下的所有文件 (全量 f000-f072)
                    List<MinioFileVO> filesInBatch = listFilesRecursive(bucketName, maxHourDir);
                    resultFileList.addAll(filesInBatch);

                } catch (Exception e) {
                    log.warn("扫描分类 [{}] 失败: {}", categoryPath, e.getMessage());
                }
            }

        } catch (Exception e) {
            throw new CustomException(ResultCodeEnum.UNKNOWN.getCode(), "扫描任务初始化失败: " + e.getMessage(), e);
        }

        log.info("扫描完成: 共发现 {} 个待同步文件", resultFileList.size());
        return resultFileList;
    }

    private List<String> listDirectories(String bucket, String prefix) throws Exception {
        List<String> dirs = new ArrayList<>();
        Iterable<Result<Item>> results = minioClient.listObjects(
                ListObjectsArgs.builder()
                        .bucket(bucket)
                        .prefix(prefix)
                        .delimiter("/")
                        .build()
        );
        for (Result<Item> result : results) {
            Item item = result.get();
            if (item.isDir()) {
                dirs.add(item.objectName());
            }
        }
        return dirs;
    }

    private String findMaxDirectory(String bucket, String prefix) throws Exception {
        List<String> subDirs = listDirectories(bucket, prefix);
        if (subDirs.isEmpty()) {
            return null;
        }
        subDirs.sort(Collections.reverseOrder());
        return subDirs.get(0);
    }

    private List<MinioFileVO> listFilesRecursive(String bucket, String prefix) throws Exception {
        List<MinioFileVO> files = new ArrayList<>();
        Iterable<Result<Item>> results = minioClient.listObjects(
                ListObjectsArgs.builder()
                        .bucket(bucket)
                        .prefix(prefix)
                        .recursive(true)
                        .build()
        );
        for (Result<Item> result : results) {
            Item item = result.get();
            if (!item.isDir()) {
                files.add(convertItemToVO(item));
            }
        }
        return files;
    }

    public InputStream getFileStream(String bucketName, String objectName) {
        try {
            return minioClient.getObject(
                    GetObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectName)
                            .build()
            );
        } catch (Exception e) {
            throw new CustomException(ResultCodeEnum.UNKNOWN.getCode(), "下载流失败: " + objectName, e);
        }
    }

    private MinioFileVO convertItemToVO(Item item) {
        ZonedDateTime lastModified = null;
        try {
            lastModified = item.lastModified();
        } catch (Exception ignored) {
        }
        return new MinioFileVO(item.objectName(), item.size(), item.etag(), item.isDir(), lastModified);
    }

    private String normalizePath(String path) {
        if (path == null) {
            return "";
        }
        String p = path;
        if (p.startsWith("/")) {
            p = p.substring(1);
        }
        if (!p.isEmpty() && !p.endsWith("/")) {
            p = p + "/";
        }
        return p;
    }
}