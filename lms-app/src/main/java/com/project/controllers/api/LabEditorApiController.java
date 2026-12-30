package com.project.controllers.api;

import com.project.dto.api.LabFormDto;
import com.project.dto.api.LabSettingsDto;
import com.project.services.UnsupportedFileTypeException;
import com.project.services.coursecontent.CourseDashboardService;
import com.project.services.lab.LabEditorService;
import com.project.services.lab.LabService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

/**
 * Управление лабораторными: преподаватель меняет работы своих предметов, администратор — любых.
 */
@Slf4j
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
public class LabEditorApiController {

    private final LabEditorService editorService;
    private final LabService labService;
    private final CourseDashboardService dashboardService;

    @PostMapping(path = "/subjects/{id}/labs", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public LabSettingsDto createLab(@PathVariable Long id, @ModelAttribute LabFormDto form, Authentication auth)
            throws IOException {
        if (!dashboardService.hasAccessBySubject(id, auth.getName(), isAdmin(auth))) {
            throw new AccessDeniedException("Нет прав на этот курс");
        }
        Long labId = editorService.create(id, form);
        log.info("User [{}] created lab ID: {}", auth.getName(), labId);
        return editorService.getSettings(labId);
    }

    @GetMapping("/labs/{id}/settings")
    public LabSettingsDto getSettings(@PathVariable Long id, Authentication auth) {
        checkAccess(id, auth);
        return editorService.getSettings(id);
    }

    @PutMapping(path = "/labs/{id}/settings", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public LabSettingsDto updateSettings(@PathVariable Long id, @ModelAttribute LabFormDto form, Authentication auth)
            throws IOException {
        checkAccess(id, auth);
        editorService.update(id, form);
        log.info("User [{}] updated lab ID: {}", auth.getName(), id);
        return editorService.getSettings(id);
    }

    @DeleteMapping("/labs/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLab(@PathVariable Long id, Authentication auth) {
        checkAccess(id, auth);
        editorService.delete(id);
        log.info("User [{}] deleted lab ID: {}", auth.getName(), id);
    }

    private void checkAccess(Long labId, Authentication auth) {
        if (!labService.hasAccessByLab(labId, auth.getName(), isAdmin(auth))) {
            throw new AccessDeniedException("Нет прав на эту работу");
        }
    }

    private static boolean isAdmin(Authentication auth) {
        return auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    @ExceptionHandler({UnsupportedFileTypeException.class, IllegalArgumentException.class})
    ProblemDetail rejectInput(RuntimeException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    ProblemDetail rejectDeletion(IllegalStateException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
    }
}
