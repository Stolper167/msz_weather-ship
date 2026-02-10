package com.moonsail.weather.vo;

import java.time.ZonedDateTime;


public record MinioFileVO(
        String fileName,    // 文件全路径名
        long size,          // 大小 (字节)
        String etag,        // ETag (通常是MD5)
        boolean isDir,      // 是否是目录
        ZonedDateTime lastModified // 最后修改时间
){}