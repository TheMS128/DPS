package com.project.controllers.api;

import com.project.dto.api.LabPageDto;
import com.project.services.UnsupportedFileTypeException;
import com.project.services.lab.LabService;
import com.project.services.lab.LabViewService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * Лабораторные работы для интерфейса на React.
 */
@RestController
@RequestMapping("/api/labs")
@RequiredArgsConstructor
public class LabApiController {

    private final LabViewService labViewService;
    private final LabService labService;

    @GetMapping("/{id}")
    public LabPageDto getLab(@PathVariable Long id, Authentication auth) {
        return labViewService.getLab(id, auth.getName());
    }

    /**
     * Отправляет новую версию решения и возвращает обновлённую страницу.
     */
    @PostMapping(path = "/{id}/submissions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('STUDENT', 'TEACHER', 'ADMIN')")
    public LabPageDto submitLab(@PathVariable Long id,
                                @RequestPart List<MultipartFile> files,
                                Authentication auth) throws IOException {
        labService.submitLab(id, files, auth.getName());
        return labViewService.getLab(id, auth.getName());
    }

    @ExceptionHandler(SecurityException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    void denyAccess() {
        // Кода достаточно: объяснение показывает интерфейс.
    }

    @ExceptionHandler({UnsupportedFileTypeException.class, IllegalArgumentException.class})
    ProblemDetail rejectFiles(RuntimeException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    ProblemDetail rejectVersion(IllegalStateException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
    }
}
