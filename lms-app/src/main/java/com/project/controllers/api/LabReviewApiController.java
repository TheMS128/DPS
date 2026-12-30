package com.project.controllers.api;

import com.project.dto.api.GradeDto;
import com.project.dto.api.LabReviewDto;
import com.project.dto.api.RequirementsDto;
import com.project.services.lab.LabReviewService;
import com.project.services.lab.LabService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Проверка лабораторных преподавателем. Каждое изменение возвращает обновлённую страницу.
 */
@Slf4j
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
public class LabReviewApiController {

    private final LabReviewService reviewService;
    private final LabService labService;

    @GetMapping("/labs/{id}/review")
    public LabReviewDto getReview(@PathVariable Long id, Authentication auth) {
        checkAccess(id, auth);
        return reviewService.getReview(id);
    }

    @PutMapping("/labs/{id}/requirements")
    public LabReviewDto saveRequirements(@PathVariable Long id, @RequestBody RequirementsDto dto, Authentication auth) {
        checkAccess(id, auth);
        reviewService.saveRequirements(id, dto.requirements());
        return reviewService.getReview(id);
    }

    @PutMapping("/lab-versions/{id}/grade")
    public LabReviewDto gradeVersion(@PathVariable Long id, @RequestBody GradeDto dto, Authentication auth) {
        Long labId = checkVersionAccess(id, auth);
        labService.gradeLab(id, dto);
        log.info("User [{}] graded version ID: {}", auth.getName(), id);
        return reviewService.getReview(labId);
    }

    /**
     * Отклоняет черновик: преподаватель оценит работу сам.
     */
    @PostMapping("/lab-versions/{id}/draft/rejection")
    public LabReviewDto rejectDraft(@PathVariable Long id, Authentication auth) {
        Long labId = checkVersionAccess(id, auth);
        reviewService.rejectDraft(id);
        return reviewService.getReview(labId);
    }

    /**
     * Просит подготовить черновик заново.
     */
    @PostMapping("/lab-versions/{id}/draft")
    public LabReviewDto prepareDraftAgain(@PathVariable Long id, Authentication auth) {
        Long labId = checkVersionAccess(id, auth);
        reviewService.prepareDraftAgain(id);
        return reviewService.getReview(labId);
    }

    private Long checkVersionAccess(Long versionId, Authentication auth) {
        Long labId = labService.getLabIdByVersion(versionId);
        checkAccess(labId, auth);
        return labId;
    }

    private void checkAccess(Long labId, Authentication auth) {
        boolean admin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));
        if (!labService.hasAccessByLab(labId, auth.getName(), admin)) {
            throw new AccessDeniedException("Нет прав на эту работу");
        }
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail rejectInput(IllegalArgumentException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    ProblemDetail rejectAction(IllegalStateException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
    }
}
