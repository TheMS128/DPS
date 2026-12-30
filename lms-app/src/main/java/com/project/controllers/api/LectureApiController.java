package com.project.controllers.api;

import com.project.dto.api.LectureEditDto;
import com.project.dto.api.LectureFormDto;
import com.project.services.UnsupportedFileTypeException;
import com.project.services.coursecontent.CourseDashboardService;
import com.project.services.coursecontent.CourseLectureService;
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
 * Управление лекциями: преподаватель меняет лекции своих предметов, администратор — любых.
 */
@Slf4j
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
public class LectureApiController {

    private final CourseLectureService lectureService;
    private final CourseDashboardService dashboardService;

    @GetMapping("/lectures/{id}")
    public LectureEditDto getLecture(@PathVariable Long id, Authentication auth) {
        checkAccess(id, auth);
        return lectureService.getLecture(id);
    }

    @PostMapping(path = "/subjects/{id}/lectures", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public LectureEditDto createLecture(@PathVariable Long id, @ModelAttribute LectureFormDto form, Authentication auth)
            throws IOException {
        if (!dashboardService.hasAccessBySubject(id, auth.getName(), isAdmin(auth))) {
            throw new AccessDeniedException("Нет прав на этот курс");
        }
        Long lectureId = lectureService.createLecture(id, form);
        log.info("User [{}] created lecture ID: {}", auth.getName(), lectureId);
        return lectureService.getLecture(lectureId);
    }

    @PutMapping(path = "/lectures/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public LectureEditDto updateLecture(@PathVariable Long id, @ModelAttribute LectureFormDto form, Authentication auth)
            throws IOException {
        checkAccess(id, auth);
        lectureService.updateLecture(id, form);
        log.info("User [{}] updated lecture ID: {}", auth.getName(), id);
        return lectureService.getLecture(id);
    }

    @DeleteMapping("/lectures/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLecture(@PathVariable Long id, Authentication auth) {
        checkAccess(id, auth);
        lectureService.deleteLecture(id);
        log.info("User [{}] deleted lecture ID: {}", auth.getName(), id);
    }

    private void checkAccess(Long lectureId, Authentication auth) {
        if (!lectureService.hasAccessByLecture(lectureId, auth.getName(), isAdmin(auth))) {
            throw new AccessDeniedException("Нет прав на эту лекцию");
        }
    }

    private static boolean isAdmin(Authentication auth) {
        return auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    @ExceptionHandler({UnsupportedFileTypeException.class, IllegalArgumentException.class})
    ProblemDetail rejectInput(RuntimeException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }
}
