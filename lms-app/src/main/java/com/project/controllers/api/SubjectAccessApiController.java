package com.project.controllers.api;

import com.project.dto.api.GroupSelectionDto;
import com.project.dto.api.PublicationDto;
import com.project.dto.api.SubjectAccessDto;
import com.project.services.coursecontent.CourseDashboardService;
import com.project.services.coursecontent.SubjectAccessService;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Публикация предмета и назначение групп: преподавателю — в его предметах, администратору — в любых.
 * Каждое изменение возвращает обновлённую страницу.
 */
@Slf4j
@RestController
@RequestMapping("/api/subjects/{id}")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
public class SubjectAccessApiController {

    private final SubjectAccessService accessService;
    private final CourseDashboardService dashboardService;

    @GetMapping("/access")
    public SubjectAccessDto getAccess(@PathVariable Long id, Authentication auth) {
        checkAccess(id, auth);
        return accessService.getAccess(id);
    }

    @PutMapping("/status")
    public SubjectAccessDto setStatus(@PathVariable Long id, @RequestBody PublicationDto dto, Authentication auth) {
        checkAccess(id, auth);
        accessService.setPublished(id, dto.published());
        log.info("User [{}] set published={} for subject ID: {}", auth.getName(), dto.published(), id);
        return accessService.getAccess(id);
    }

    @PutMapping("/groups")
    public SubjectAccessDto setGroups(@PathVariable Long id, @RequestBody GroupSelectionDto dto, Authentication auth) {
        checkAccess(id, auth);
        if (dto.groupIds() == null) {
            // Иначе запрос без списка снял бы с предмета все группы.
            throw new IllegalArgumentException("Не передан список групп.");
        }
        dashboardService.updateSubjectGroups(id, dto.groupIds());
        log.info("User [{}] updated groups of subject ID: {}", auth.getName(), id);
        return accessService.getAccess(id);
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
    ProblemDetail rejectPublication(IllegalStateException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
    }
}
