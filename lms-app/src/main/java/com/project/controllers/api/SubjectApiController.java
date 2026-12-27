package com.project.controllers.api;

import com.project.dto.api.CourseDto;
import com.project.dto.api.SubjectCardDto;
import com.project.services.subject.CourseViewService;
import com.project.services.subject.SubjectViewService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Предметы текущего пользователя.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/subjects")
public class SubjectApiController {

    private final SubjectViewService subjectViewService;
    private final CourseViewService courseViewService;

    @GetMapping
    public List<SubjectCardDto> getSubjects(Authentication auth) {
        return subjectViewService.getSubjectCards(auth.getName());
    }

    @GetMapping("/{id}")
    public CourseDto getCourse(@PathVariable Long id, Authentication auth) {
        try {
            return courseViewService.getCourse(id, auth.getName());
        } catch (SecurityException ex) {
            throw new AccessDeniedException("Нет прав на этот курс", ex);
        }
    }
}
