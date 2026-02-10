package com.moonsail.weather.service;

import com.moonsail.core.exception.CustomException;
import com.moonsail.core.exception.ResultCodeEnum;
import com.moonsail.weather.vo.MinioFileVO;
import io.minio.*;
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
public class LocalStorageService {

    private final MinioClient localMinioClient;

    public LocalStorageService(@Qualifier("localMinioClient") MinioClient localMinioClient) {
        this.localMinioClient = localMinioClient;
    }

    public List<MinioFileVO> findLatestFilesLocal(String bucketName, String rootPath) {
        List<MinioFileVO> resultFileList = new ArrayList<>();
        String validRoot = normalizePath(rootPath);
        log.info("LocalStorageService --> 开始扫描本地最新文件...");

        try {
            List<String> categories = listDirectories(bucketName, validRoot);
            for (String categoryPath : categories) {
                if (categoryPath.startsWith("binary") || categoryPath.contains("/binary")) {
                    continue;
                }

                try {
                    String maxDateDir = findMaxDirectory(bucketName, categoryPath);
                    if (maxDateDir == null) {
                        continue;
                    }

                    String maxHourDir = findMaxDirectory(bucketName, maxDateDir);
                    if (maxHourDir == null) {
                        continue;
                    }

                    log.info("本地锁定 [{}] 最新批次: {}", categoryPath, maxHourDir);
                    resultFileList.addAll(listFilesRecursive(bucketName, maxHourDir));
                } catch (Exception e) {
                    log.warn("本地扫描分类 [{}] 失败: {}", categoryPath, e.getMessage());
                }
            }
        } catch (Exception e) {
            log.error("扫描本地文件失败", e);
        }
        return resultFileList;
    }

    private List<String> listDirectories(String bucket, String prefix) throws Exception {
        List<String> dirs = new ArrayList<>();
        Iterable<Result<Item>> results = localMinioClient.listObjects(
                ListObjectsArgs.builder().bucket(bucket).prefix(prefix).delimiter("/").build());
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
        Iterable<Result<Item>> results = localMinioClient.listObjects(
                ListObjectsArgs.builder().bucket(bucket).prefix(prefix).recursive(true).build());
        for (Result<Item> result : results) {
            Item item = result.get();
            if (!item.isDir()) {
                files.add(convertItemToVO(item));
            }
        }
        return files;
    }

    private MinioFileVO convertItemToVO(Item item) {
        ZonedDateTime lastModified = null;
        try { lastModified = item.lastModified(); } catch (Exception ignored) {}
        return new MinioFileVO(item.objectName(), item.size(), item.etag(), item.isDir(), lastModified);
    }

    private String normalizePath(String path) {
        if (path == null) {
            return "";
        }
        if (path.startsWith("/")) {
            path = path.substring(1);
        }
        if (!path.isEmpty() && !path.endsWith("/")) {
            path = path + "/";
        }
        return path;
    }

    public boolean exists(String bucket, String fileName, long expectedSize) {
        try {
            StatObjectResponse stat = localMinioClient.statObject(
                    StatObjectArgs.builder().bucket(bucket).object(fileName).build());
            if (expectedSize > 0 && stat.size() != expectedSize) {
                return false;
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public void uploadStream(String bucket, String fileName, InputStream stream, long objectSize, String contentType) {
        try {
            boolean found = localMinioClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
            if (!found) {
                localMinioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
            }

            localMinioClient.putObject(PutObjectArgs.builder()
                    .bucket(bucket).object(fileName).stream(stream, objectSize, -1)
                    .contentType(contentType).build());
            log.info("写入本地 MinIO: {}", fileName);
        } catch (Exception e) {
            throw new CustomException(ResultCodeEnum.UNKNOWN.getCode(), "写入本地失败: " + fileName, e);
        }
    }

    public InputStream getLocalFileStream(String bucket, String fileName) {
        try {
            return localMinioClient.getObject(GetObjectArgs.builder().bucket(bucket).object(fileName).build());
        } catch (Exception e) {
            throw new CustomException(ResultCodeEnum.UNKNOWN.getCode(), "读取本地文件失败: " + fileName, e);
        }
    }
}