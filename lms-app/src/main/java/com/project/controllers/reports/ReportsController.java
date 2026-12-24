package com.project.controllers.reports;

import com.project.models.User;
import com.project.models.enums.Role;
import com.project.repositories.GroupRepository;
import com.project.repositories.UserRepository;
import com.project.services.report.ReportService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

/**
 * Веб-контроллер для управления модулем отчетности деканата.
 * <p>
 * Предоставляет интерфейс для генерации и скачивания агрегированных
 * отчетов в формате Excel по успеваемости студентов и активности преподавателей.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Controller
@RequiredArgsConstructor
@RequestMapping("/reports")
@PreAuthorize("hasAnyRole('ADMIN', 'DEANERY')")
public class ReportsController {

    private final ReportService reportService;
    private final GroupRepository groupRepository;
    private final UserRepository userRepository;

    /**
     * Отображает главную панель управления отчетами.
     * <p>
     * Загружает списки групп, студентов и преподавателей для использования в фильтрах экспорта.
     *
     * @param model объект для передачи данных в представление.
     * @return имя представления панели отчетов "reports/index".
     */
    @GetMapping
    public String index(Model model) {
        log.info("Requested reports dashboard view");

        List<User> allUsers = userRepository.findAll();

        model.addAttribute("groups", groupRepository.findAllByOrderByGroupNameAsc());
        model.addAttribute("students", allUsers.stream().filter(u -> u.getRole() == Role.ROLE_STUDENT).toList());
        model.addAttribute("teachers", allUsers.stream().filter(u -> u.getRole() == Role.ROLE_TEACHER).toList());

        return "reports/index";
    }

    /**
     * Обрабатывает запрос на генерацию отчета по успеваемости студентов.
     * <p>
     *
     * @param exportType тип экспорта (все студенты, конкретная группа или выбранные студенты).
     * @param groupId    идентификатор группы (опционально).
     * @param studentIds список идентификаторов студентов (опционально).
     * @return ответ с бинарными данными Excel-файла.
     */
    @PostMapping("/export/students")
    public ResponseEntity<byte[]> exportStudents(
            @RequestParam(defaultValue = "ALL") String exportType,
            @RequestParam(required = false) Long groupId,
            @RequestParam(required = false) List<String> studentIds) {

        log.info("Initiated student performance export. Type: {}, GroupID: {}", exportType, groupId);

        byte[] data = reportService.generateStudentPerformanceExcel(exportType, groupId, studentIds);
        return buildExcelResponse(data, "Успеваемость_Студентов_" + LocalDate.now() + ".xlsx");
    }

    /**
     * Обрабатывает запрос на генерацию отчета по активности преподавателей.
     * <p>
     *
     * @param exportType тип экспорта (все преподаватели или выбранные).
     * @param teacherIds список идентификаторов преподавателей (опционально).
     * @return ответ с бинарными данными Excel-файла.
     */
    @PostMapping("/export/teachers")
    public ResponseEntity<byte[]> exportTeachers(
            @RequestParam(defaultValue = "ALL") String exportType,
            @RequestParam(required = false) List<String> teacherIds) {

        log.info("Initiated teacher activity export. Type: {}", exportType);

        byte[] data = reportService.generateTeacherActivityExcel(exportType, teacherIds);
        return buildExcelResponse(data, "Активность_Преподавателей_" + LocalDate.now() + ".xlsx");
    }

    /**
     * Вспомогательный метод для формирования HTTP-ответа с файлом.
     * <p>
     *
     * @param data     бинарные данные файла.
     * @param filename имя файла для скачивания клиентом.
     * @return сконфигурированный объект ResponseEntity.
     */
    private ResponseEntity<byte[]> buildExcelResponse(byte[] data, String filename) {
        String encodedFilename = URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20");
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encodedFilename);
        return new ResponseEntity<>(data, headers, HttpStatus.OK);
    }
}
