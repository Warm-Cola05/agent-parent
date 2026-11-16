package com.szb.agent.admin.controller.admin;

import cn.hutool.core.io.file.FileNameUtil;
import cn.hutool.core.util.IdUtil;
import com.szb.agent.admin.common.minio.MinioTemplate;
import com.szb.agent.admin.common.pojo.CommonResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.MediaType;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

@Slf4j
@RestController
@RequestMapping("/admin/file")
@RequiredArgsConstructor
public class CommonFileController {

    private final MinioTemplate minioTemplate;

    /**
     * 上传文件接口
     * @param filePart 上传的文件 multipart 部分
     * @return 上传成功后的文件可访问 URL
     */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Mono<CommonResult<String>> uploadFile(@RequestPart("file") FilePart filePart) {
        String originalFilename = filePart.filename();
        String extension = FileNameUtil.extName(originalFilename);
        String contentType = filePart.headers().getContentType() != null 
                ? filePart.headers().getContentType().toString() 
                : MediaType.APPLICATION_OCTET_STREAM_VALUE;

        // Generate dynamic unique name: e.g. /knowledge/snowflakeId.ext
        String objectName = "knowledge/" + IdUtil.getSnowflakeNextIdStr() + "." + extension;

        // Reactive stream read buffer
        return DataBufferUtils.join(filePart.content())
                .flatMap(dataBuffer -> {
                    byte[] bytes = new byte[dataBuffer.readableByteCount()];
                    dataBuffer.read(bytes);
                    DataBufferUtils.release(dataBuffer); // Release buffer to prevent memory leak
                    
                    try (InputStream is = new ByteArrayInputStream(bytes)) {
                        String url = minioTemplate.uploadFile(objectName, is, bytes.length, contentType);
                        log.info("Successfully uploaded knowledge document file '{}' -> '{}'", originalFilename, url);
                        return Mono.just(CommonResult.success(url));
                    } catch (Exception e) {
                        log.error("Failed to upload file '{}' to MinIO", originalFilename, e);
                        return Mono.just(CommonResult.error(500, "文件上传失败：" + e.getMessage()));
                    }
                });
    }
}
