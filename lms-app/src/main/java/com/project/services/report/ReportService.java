package com.project.services.report;

import com.project.models.SubjectGrade;
import com.project.models.Test;
import com.project.models.TestAttempt;
import com.project.models.User;
import com.project.models.enums.Role;
import com.project.repositories.SubjectGradeRepository;
import com.project.repositories.TestAttemptRepository;
import com.project.repositories.TestRepository;
import com.project.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;

/**
 * Сервис для генерации аналитических отчетов и выгрузки их в формате XLSX (Excel).
 * <p>
 * Использует библиотеку Apache POI для формирования документов. Инкапсулирует
 * логику сборки данных по успеваемости студентов, активности преподавателей
 * и результатам прохождения тестов.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportService {

    private final UserRepository userRepository;
    private final SubjectGradeRepository subjectGradeRepository;
    private final TestAttemptRepository testAttemptRepository;
    private final TestRepository testRepository;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    /**
     * Генерирует Excel-файл с результатами конкретного теста.
     * <p>
     * Извлекает все завершенные попытки прохождения указанного теста,
     * сортирует их по убыванию балла и формирует структурированный документ.
     *
     * @param testId идентификатор тестирования.
     * @return массив байтов, представляющий сгенерированный XLSX файл.
     * @throws NoSuchElementException если тест с указанным ID не найден.
     * @throws RuntimeException       если возникает ошибка потока ввода-вывода при сборке файла.
     */
    @Transactional(readOnly = true)
    public byte[] generateTestResultsExcel(Long testId) {
        log.debug("Initiating Excel report generation for test ID: {}", testId);

        Test test = testRepository.findById(testId).orElseThrow(() -> {
            log.warn("Test ID: {} not found during report generation", testId);
            return new NoSuchElementException("Тест не найден");
        });

        List<TestAttempt> attempts = testAttemptRepository.findByTestIdAndIsCompletedTrueOrderByScoreDesc(testId);
        log.debug("Found {} completed attempts for test ID: {}", attempts.size(), testId);

        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Результаты теста");
            createHeaderRow(sheet, "Студент", "Группа", "Начало", "Завершение", "Балл");

            int rowIdx = 1;
            for (TestAttempt attempt : attempts) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(attempt.getStudent().getFullName());
                row.createCell(1).setCellValue(attempt.getStudent().getGroup() != null
                        ? attempt.getStudent().getGroup().getGroupName() : "-");
                row.createCell(2).setCellValue(attempt.getStartTime() != null ? attempt.getStartTime().format(DATE_FORMATTER) : "-");
                row.createCell(3).setCellValue(attempt.getEndTime() != null ? attempt.getEndTime().format(DATE_FORMATTER) : "-");
                row.createCell(4).setCellValue(attempt.getScore() != null ? attempt.getScore() : 0.0);
            }

            autoSizeColumns(sheet, 5);
            workbook.write(out);

            log.info("Successfully generated Excel report for test ID: {}", testId);
            return out.toByteArray();
        } catch (IOException e) {
            log.error("Critical I/O error while generating test results Excel for test ID: {}", testId, e);
            throw new RuntimeException("Ошибка при генерации отчета", e);
        }
    }

    /**
     * Генерирует сводный Excel-файл по успеваемости студентов с учетом фильтров.
     * <p>
     * Вычисляет средний балл студентов на основе утвержденных (подписанных)
     * оценок в ведомостях. Поддерживает выгрузку по всем студентам, конкретной
     * академической группе или произвольному списку идентификаторов.
     *
     * @param exportType тип экспорта (ALL, GROUP, SELECTED).
     * @param groupId    идентификатор академической группы (если применимо).
     * @param studentIds список идентификаторов выбранных студентов (если применимо).
     * @return массив байтов, представляющий сгенерированный XLSX файл.
     * @throws RuntimeException если возникает ошибка при формировании документа.
     */
    @Transactional(readOnly = true)
    public byte[] generateStudentPerformanceExcel(String exportType, Long groupId, List<String> studentIds) {
        log.debug("Initiating student performance Excel export. Type: {}, Group ID: {}", exportType, groupId);

        List<User> students = userRepository.findByRoleOrderByFullNameAsc(Role.ROLE_STUDENT);

        if ("GROUP".equals(exportType) && groupId != null) {
            students = students.stream()
                    .filter(s -> s.getGroup() != null && s.getGroup().getId().equals(groupId))
                    .toList();
            log.debug("Filtered students by group ID: {}. Remaining: {}", groupId, students.size());
        } else if ("SELECTED".equals(exportType) && studentIds != null && !studentIds.isEmpty()) {
            students = students.stream()
                    .filter(s -> studentIds.contains(s.getId()))
                    .toList();
            log.debug("Filtered students by explicit ID list. Remaining: {}", students.size());
        }

        Map<String, List<SubjectGrade>> signedGrades = subjectGradeRepository.findAllByIsSignedTrue().stream()
                .collect(Collectors.groupingBy(grade -> grade.getStudent().getId()));

        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Успеваемость");
            createHeaderRow(sheet, "ФИО Студента", "Email", "Группа", "Утвержденных оценок", "Средний балл");

            int rowIdx = 1;
            for (User student : students) {
                List<SubjectGrade> grades = signedGrades.getOrDefault(student.getId(), List.of());

                double avgScore = grades.stream()
                        .mapToDouble(g -> g.getManualScore() != null ? g.getManualScore() : g.getCalculatedScore())
                        .average()
                        .orElse(0.0);

                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(student.getFullName());
                row.createCell(1).setCellValue(student.getEmail());
                row.createCell(2).setCellValue(student.getGroup() != null ? student.getGroup().getGroupName() : "-");
                row.createCell(3).setCellValue(grades.size());
                row.createCell(4).setCellValue(Math.round(avgScore * 100.0) / 100.0);
            }

            autoSizeColumns(sheet, 5);
            workbook.write(out);

            log.info("Successfully generated student performance Excel report for {} records", students.size());
            return out.toByteArray();
        } catch (IOException e) {
            log.error("Critical I/O error while generating student performance Excel", e);
            throw new RuntimeException("Ошибка при генерации отчета", e);
        }
    }

    /**
     * Генерирует сводный Excel-файл по активности преподавателей.
     * <p>
     * Подсчитывает количество закрепленных предметов и число утвержденных
     * (подписанных) итоговых оценок в ведомостях для каждого преподавателя в системе.
     *
     * @param exportType тип экспорта (ALL, SELECTED).
     * @param teacherIds список идентификаторов выбранных преподавателей (если применимо).
     * @return массив байтов, представляющий сгенерированный XLSX файл.
     * @throws RuntimeException если возникает ошибка при генерации документа.
     */
    @Transactional(readOnly = true)
    public byte[] generateTeacherActivityExcel(String exportType, List<String> teacherIds) {
        log.debug("Initiating teacher activity Excel export. Type: {}", exportType);

        List<User> teachers = userRepository.findByRoleOrderByFullNameAsc(Role.ROLE_TEACHER);

        if ("SELECTED".equals(exportType) && teacherIds != null && !teacherIds.isEmpty()) {
            teachers = teachers.stream()
                    .filter(t -> teacherIds.contains(t.getId()))
                    .toList();
            log.debug("Filtered teachers by explicit ID list. Remaining: {}", teachers.size());
        }

        Map<String, Long> signedGrades = subjectGradeRepository.findAllByIsSignedTrue().stream()
                .filter(grade -> grade.getSignedByTeacher() != null)
                .collect(Collectors.groupingBy(grade -> grade.getSignedByTeacher().getId(), Collectors.counting()));

        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Активность");
            createHeaderRow(sheet, "ФИО Преподавателя", "Email", "Кол-во предметов", "Утверждено ведомостей");

            int rowIdx = 1;
            for (User teacher : teachers) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(teacher.getFullName());
                row.createCell(1).setCellValue(teacher.getEmail());
                row.createCell(2).setCellValue(teacher.getAssignedSubjects().size());
                row.createCell(3).setCellValue(signedGrades.getOrDefault(teacher.getId(), 0L));
            }

            autoSizeColumns(sheet, 4);
            workbook.write(out);

            log.info("Successfully generated teacher activity Excel report for {} records", teachers.size());
            return out.toByteArray();
        } catch (IOException e) {
            log.error("Critical I/O error while generating teacher activity Excel", e);
            throw new RuntimeException("Ошибка при генерации отчета", e);
        }
    }

    /**
     * Создает и стилизует строку заголовков для листа Excel.
     * <p>
     * Применяет жирный шрифт и серую заливку фона для переданных колонок.
     *
     * @param sheet   объект текущего листа (Sheet).
     * @param headers переменное количество строк (varargs) для заголовков.
     */
    private void createHeaderRow(Sheet sheet, String... headers) {
        Row headerRow = sheet.createRow(0);
        Workbook workbook = sheet.getWorkbook();
        CellStyle headerStyle = workbook.createCellStyle();

        Font font = workbook.createFont();
        font.setBold(true);

        headerStyle.setFont(font);
        headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }
    }

    /**
     * Автоматически подстраивает ширину колонок под их содержимое.
     * <p>
     * Вызывается перед сохранением файла для обеспечения читаемости отчета.
     *
     * @param sheet        объект текущего листа (Sheet).
     * @param columnsCount количество колонок для авто-ресайза.
     */
    private void autoSizeColumns(Sheet sheet, int columnsCount) {
        for (int i = 0; i < columnsCount; i++) {
            sheet.autoSizeColumn(i);
        }
    }
}
