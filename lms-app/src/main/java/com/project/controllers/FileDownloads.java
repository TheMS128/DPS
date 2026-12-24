package com.project.controllers;

import com.project.dto.subjects.FileDownloadDto;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;

/**
 * HTTP-ответ на скачивание файла из хранилища.
 * <p>
 * Имя отдаётся в {@code filename*} (RFC 6266), иначе кириллические имена файлов ломаются.
 */
public final class FileDownloads {

    private FileDownloads() {
    }

    public static ResponseEntity<Resource> attachment(FileDownloadDto file) {
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.getOriginalFileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(file.getResource());
    }
}
