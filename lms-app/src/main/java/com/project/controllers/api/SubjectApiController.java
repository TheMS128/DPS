package com.project.controllers.api;

import com.project.dto.api.CourseDto;
import com.project.dto.api.StudentStatisticsDto;
import com.project.dto.api.SubjectCardDto;
import com.project.dto.api.SubjectStatisticsDto;
import com.project.services.coursecontent.CourseDashboardService;
import com.project.services.gradebook.StudentStatisticsService;
import com.project.services.gradebook.SubjectStatisticsService;
import com.project.services.subject.CourseViewService;
import com.project.services.subject.SubjectViewService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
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
    private final StudentStatisticsService statisticsService;
    private final SubjectStatisticsService subjectStatisticsService;
    private final CourseDashboardService dashboardService;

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

    /**
     * Показатели самого студента: у других ролей своей успеваемости нет.
     */
    @GetMapping("/{id}/statistics")
    @PreAuthorize("hasRole('STUDENT')")
    public StudentStatisticsDto getStatistics(@PathVariable Long id, Authentication auth) {
        try {
            return statisticsService.getStatistics(id, auth.getName());
        } catch (SecurityException ex) {
            throw new AccessDeniedException("Нет прав на этот курс", ex);
        }
    }

    /**
     * Показатели всего предмета: преподавателю — его предметов, администратору — любого.
     */
    @GetMapping("/{id}/course-statistics")
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    public SubjectStatisticsDto getCourseStatistics(@PathVariable Long id, Authentication auth) {
        boolean admin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));
        if (!dashboardService.hasAccessBySubject(id, auth.getName(), admin)) {
            throw new AccessDeniedException("Нет прав на этот курс");
        }
        return subjectStatisticsService.getStatistics(id);
    }
}
