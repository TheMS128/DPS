package com.project.controllers.api;

import com.project.dto.api.AccountDto;
import com.project.dto.api.AccountFormDto;
import com.project.dto.api.BlockingDto;
import com.project.dto.api.GroupCardDto;
import com.project.dto.api.GroupDetailsDto;
import com.project.dto.api.GroupFormDto;
import com.project.dto.api.SubjectFormDto;
import com.project.dto.api.SubjectRecordDto;
import com.project.models.enums.Role;
import com.project.services.admin.AccountEditorService;
import com.project.services.admin.AdminUserService;
import com.project.services.admin.GroupEditorService;
import com.project.services.admin.SubjectEditorService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Функции администратора: учётные записи, учебные группы и предметы.
 */
@Slf4j
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminApiController {

    private final AccountEditorService accountService;
    private final AdminUserService userService;
    private final GroupEditorService groupService;
    private final SubjectEditorService subjectService;

    @GetMapping("/users")
    public List<AccountDto> getUsers(@RequestParam Role role, @RequestParam(required = false) @Nullable String search) {
        return accountService.find(role, search);
    }

    @GetMapping("/users/{id}")
    public AccountDto getUser(@PathVariable String id) {
        return accountService.get(id);
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountDto createUser(@RequestBody AccountFormDto form, Authentication auth) {
        String id = accountService.create(form);
        log.info("Admin [{}] created user ID: {}", auth.getName(), id);
        return accountService.get(id);
    }

    @PutMapping("/users/{id}")
    public AccountDto updateUser(@PathVariable String id, @RequestBody AccountFormDto form, Authentication auth) {
        accountService.update(id, form);
        log.info("Admin [{}] updated user ID: {}", auth.getName(), id);
        return accountService.get(id);
    }

    @PutMapping("/users/{id}/blocked")
    public AccountDto setUserBlocked(@PathVariable String id, @RequestBody BlockingDto dto, Authentication auth) {
        userService.setBlocked(id, dto.blocked());
        log.info("Admin [{}] set blocked={} for user ID: {}", auth.getName(), dto.blocked(), id);
        return accountService.get(id);
    }

    @DeleteMapping("/users/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteUser(@PathVariable String id, Authentication auth) {
        accountService.delete(id);
        log.info("Admin [{}] deleted user ID: {}", auth.getName(), id);
    }

    @GetMapping("/groups")
    public List<GroupCardDto> getGroups(@RequestParam(required = false) @Nullable String search) {
        return groupService.find(search);
    }

    @GetMapping("/groups/{id}")
    public GroupDetailsDto getGroup(@PathVariable Long id) {
        return groupService.get(id);
    }

    @PostMapping("/groups")
    @ResponseStatus(HttpStatus.CREATED)
    public GroupDetailsDto createGroup(@RequestBody GroupFormDto form, Authentication auth) {
        Long id = groupService.create(form);
        log.info("Admin [{}] created group ID: {}", auth.getName(), id);
        return groupService.get(id);
    }

    @PutMapping("/groups/{id}")
    public GroupDetailsDto updateGroup(@PathVariable Long id, @RequestBody GroupFormDto form, Authentication auth) {
        groupService.update(id, form);
        log.info("Admin [{}] updated group ID: {}", auth.getName(), id);
        return groupService.get(id);
    }

    @DeleteMapping("/groups/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteGroup(@PathVariable Long id, Authentication auth) {
        groupService.delete(id);
        log.info("Admin [{}] deleted group ID: {}", auth.getName(), id);
    }

    @GetMapping("/subjects")
    public List<SubjectRecordDto> getSubjectRecords(@RequestParam(required = false) @Nullable String search) {
        return subjectService.find(search);
    }

    @GetMapping("/subjects/{id}")
    public SubjectRecordDto getSubject(@PathVariable Long id) {
        return subjectService.get(id);
    }

    @PostMapping("/subjects")
    @ResponseStatus(HttpStatus.CREATED)
    public SubjectRecordDto createSubject(@RequestBody SubjectFormDto form, Authentication auth) {
        Long id = subjectService.create(form);
        log.info("Admin [{}] created subject ID: {}", auth.getName(), id);
        return subjectService.get(id);
    }

    @PutMapping("/subjects/{id}")
    public SubjectRecordDto updateSubject(@PathVariable Long id, @RequestBody SubjectFormDto form, Authentication auth) {
        subjectService.update(id, form);
        log.info("Admin [{}] updated subject ID: {}", auth.getName(), id);
        return subjectService.get(id);
    }

    @DeleteMapping("/subjects/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSubject(@PathVariable Long id, Authentication auth) {
        subjectService.delete(id);
        log.info("Admin [{}] deleted subject ID: {}", auth.getName(), id);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail rejectInput(IllegalArgumentException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    ProblemDetail rejectAction(IllegalStateException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
    }

    /**
     * Данные изменились между проверкой и записью: например, адрес почты заняли в другом окне.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail rejectConflict(DataIntegrityViolationException exception) {
        log.warn("Administration conflict: {}", exception.getMessage());
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Данные успели измениться. Обновите экран и повторите.");
    }
}
