package com.project.controllers.api;

import com.project.controllers.reports.ExcelFile;
import com.project.dto.api.ReportOptionsDto;
import com.project.dto.api.ReportOptionsDto.ReportGroupDto;
import com.project.dto.api.ReportOptionsDto.ReportPersonDto;
import com.project.dto.api.StudentReportDto;
import com.project.dto.api.TeacherReportDto;
import com.project.models.User;
import com.project.models.enums.Role;
import com.project.repositories.GroupRepository;
import com.project.repositories.UserRepository;
import com.project.services.report.ReportService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * Отчёты деканата в формате XLSX. Участников передаёт тело запроса: список на весь вуз не поместился бы в адрес.
 */
@Slf4j
@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'DEANERY')")
public class ReportApiController {

    private final ReportService reportService;
    private final UserRepository userRepository;
    private final GroupRepository groupRepository;

    @GetMapping("/options")
    public ReportOptionsDto getOptions() {
        return new ReportOptionsDto(
                groupRepository.findAll(Sort.by("groupName")).stream()
                        .map(group -> new ReportGroupDto(group.getId(), group.getGroupName()))
                        .toList(),
                people(Role.ROLE_STUDENT),
                people(Role.ROLE_TEACHER));
    }

    @PostMapping(value = "/students", produces = ExcelFile.MEDIA_TYPE)
    public ResponseEntity<byte[]> exportStudents(@RequestBody StudentReportDto form, Authentication auth) {
        if (form.groupId() != null && form.studentIds() != null) {
            throw new IllegalArgumentException("Выберите группу или отдельных студентов.");
        }
        if (form.groupId() != null && !groupRepository.existsById(form.groupId())) {
            throw new NoSuchElementException("Группа не найдена");
        }
        checkSelection(form.studentIds(), "Выберите хотя бы одного студента.");

        String type = form.groupId() != null ? "GROUP" : exportType(form.studentIds());
        byte[] data = reportService.generateStudentPerformanceExcel(type, form.groupId(), form.studentIds());
        log.info("User [{}] exported student performance. Type: {}", auth.getName(), type);
        return ExcelFile.respond(data, "Успеваемость_Студентов_" + LocalDate.now() + ".xlsx");
    }

    @PostMapping(value = "/teachers", produces = ExcelFile.MEDIA_TYPE)
    public ResponseEntity<byte[]> exportTeachers(@RequestBody TeacherReportDto form, Authentication auth) {
        checkSelection(form.teacherIds(), "Выберите хотя бы одного преподавателя.");

        String type = exportType(form.teacherIds());
        byte[] data = reportService.generateTeacherActivityExcel(type, form.teacherIds());
        log.info("User [{}] exported teacher activity. Type: {}", auth.getName(), type);
        return ExcelFile.respond(data, "Активность_Преподавателей_" + LocalDate.now() + ".xlsx");
    }

    private List<ReportPersonDto> people(Role role) {
        return userRepository.findByRoleOrderByFullNameAsc(role).stream().map(ReportApiController::toPerson).toList();
    }

    private static ReportPersonDto toPerson(User user) {
        String group = user.getGroup() == null ? null : user.getGroup().getGroupName();
        return new ReportPersonDto(user.getId(), user.getFullName(), user.getEmail(), group);
    }

    /**
     * Пустой выбор — ошибка: сервис отчётов понял бы его как «все».
     */
    private static void checkSelection(@Nullable List<String> ids, String message) {
        if (ids != null && ids.isEmpty()) {
            throw new IllegalArgumentException(message);
        }
    }

    private static String exportType(@Nullable List<String> ids) {
        return ids == null ? "ALL" : "SELECTED";
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail rejectInput(IllegalArgumentException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }
}
