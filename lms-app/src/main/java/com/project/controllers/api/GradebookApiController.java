package com.project.controllers.api;

import com.project.dto.api.GradeAdjustmentDto;
import com.project.dto.api.GradebookDto;
import com.project.dto.subjects.AdjustGradeDto;
import com.project.services.coursecontent.CourseDashboardService;
import com.project.services.gradebook.GradebookService;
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
 * Электронная ведомость: преподаватель ведёт её в своих предметах, администратор — в любых.
 * Каждое изменение возвращает обновлённую ведомость.
 */
@Slf4j
@RestController
@RequestMapping("/api/subjects/{id}/gradebook")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
public class GradebookApiController {

    private final GradebookService gradebookService;
    private final CourseDashboardService dashboardService;

    @GetMapping
    public GradebookDto getGradebook(@PathVariable Long id, Authentication auth) {
        checkAccess(id, auth);
        return gradebookService.getGradebook(id);
    }

    @PutMapping("/{studentId}/score")
    public GradebookDto adjustGrade(@PathVariable Long id,
                                    @PathVariable String studentId,
                                    @RequestBody GradeAdjustmentDto form,
                                    Authentication auth) {
        checkAccess(id, auth);
        gradebookService.adjustGrade(toWebForm(id, studentId, form), auth.getName());
        log.info("User [{}] adjusted grade of student ID: {} in subject ID: {}", auth.getName(), studentId, id);
        return gradebookService.getGradebook(id);
    }

    /**
     * Утверждает оценку. Изменить её после этого нельзя.
     */
    @PostMapping("/{studentId}/signature")
    public GradebookDto signGrade(@PathVariable Long id, @PathVariable String studentId, Authentication auth) {
        checkAccess(id, auth);
        gradebookService.signGrade(id, studentId, auth.getName());
        log.info("User [{}] signed grade of student ID: {} in subject ID: {}", auth.getName(), studentId, id);
        return gradebookService.getGradebook(id);
    }

    private static AdjustGradeDto toWebForm(Long subjectId, String studentId, GradeAdjustmentDto form) {
        if (form.score() == null) {
            throw new IllegalArgumentException("Введите итоговый балл.");
        }
        if (form.comment() == null || form.comment().isBlank()) {
            throw new IllegalArgumentException("Укажите причину изменения балла.");
        }
        AdjustGradeDto dto = new AdjustGradeDto();
        dto.setSubjectId(subjectId);
        dto.setStudentId(studentId);
        dto.setManualScore(form.score());
        dto.setTeacherComment(form.comment().strip());
        return dto;
    }

    private void checkAccess(Long subjectId, Authentication auth) {
        boolean admin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));
        if (!dashboardService.hasAccessBySubject(subjectId, auth.getName(), admin)) {
            throw new AccessDeniedException("Нет прав на этот курс");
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
