package com.project.controllers.api;

import com.project.dto.api.DeadlineDto;
import com.project.services.subject.DeadlineService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Ближайшие сроки студента. У других ролей своих заданий нет.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/deadlines")
@PreAuthorize("hasRole('STUDENT')")
public class DeadlineApiController {

    private final DeadlineService deadlineService;

    @GetMapping
    public List<DeadlineDto> getDeadlines(Authentication auth) {
        return deadlineService.getDeadlines(auth.getName());
    }
}
