package com.project.controllers.subject;

import com.project.dto.subjects.LectureDownloadDto;
import com.project.dto.subjects.StudentGradeDto;
import com.project.dto.subjects.SubjectDetailsDto;
import com.project.services.lab.LabService;
import com.project.services.subject.SubjectViewService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Веб-контроллер для отображения списков и содержимого учебных предметов.
 * <p>
 * Обеспечивает навигацию пользователя по доступным курсам, просмотр
 * лекций, лабораторных работ и текущей успеваемости.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Controller
@RequiredArgsConstructor
@RequestMapping("/subjects")
public class SubjectViewController {

    private final SubjectViewService subjectViewService;
    private final LabService labService;

    /**
     * Отображает главную страницу со списком доступных пользователю предметов.
     * <p>
     * Извлекает роли текущего пользователя и запрашивает у сервиса список
     * курсов, к которым разрешен доступ (для студентов, преподавателей или администраторов).
     *
     * @param model объект для передачи данных в представление.
     * @param auth  объект аутентификации текущего пользователя.
     * @return имя представления списка предметов "subject/index".
     */
    @GetMapping
    public String index(Model model, Authentication auth) {
        log.info("User [{}] requested subjects index page", auth.getName());

        boolean isAdmin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        boolean isTeacher = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_TEACHER"));

        model.addAttribute("subjects", subjectViewService.getSubjectsForUser(auth.getName(), isAdmin, isTeacher));

        log.info("Successfully loaded subjects list for user [{}]", auth.getName());
        return "subject/index";
    }

    /**
     * Отображает детальную информацию по конкретному предмету.
     * <p>
     * Собирает и передает в модель списки лекций, тестов, статус сдачи
     * лабораторных работ и текущую успеваемость (только для студентов).
     *
     * @param id    идентификатор запрашиваемого предмета.
     * @param model объект для передачи данных в представление.
     * @param auth  объект аутентификации текущего пользователя.
     * @return имя представления деталей предмета "subject/details" или редирект при ошибке доступа.
     */
    @GetMapping("/details/{id}")
    public String details(@PathVariable Long id, Model model, Authentication auth) {
        log.info("User [{}] requested details for subject ID: {}", auth.getName(), id);

        boolean isStaff = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_TEACHER"));

        try {
            SubjectDetailsDto dto = subjectViewService.getSubjectDetails(id, auth.getName(), isStaff);
            model.addAttribute("subject", dto.getSubject());
            model.addAttribute("lectures", dto.getLectures());
            model.addAttribute("tests", dto.getTests());
            model.addAttribute("isStudent", dto.isStudent());

            model.addAttribute("mySubmissions", labService.getStudentSubmissionsMap(id, auth.getName()));

            if (dto.isStudent()) {
                StudentGradeDto gradeInfo = subjectViewService.calculateStudentGrade(id, auth.getName());
                model.addAttribute("gradeInfo", gradeInfo);
                log.info("Calculated current grade for student [{}] in subject ID: {}", auth.getName(), id);
            }

            return "subject/details";
        } catch (SecurityException ex) {
            log.warn("Access denied for user [{}] to subject ID: {}. Reason: {}", auth.getName(), id, ex.getMessage());
            return "redirect:/access-denied";
        }
    }

    /**
     * Позволяет пользователям скачивать прикрепленные файлы лекций.
     * <p>
     * Проверяет права доступа к файлу перед выдачей потока данных.
     *
     * @param id     идентификатор лекции, к которой прикреплен файл.
     * @param fileId идентификатор запрашиваемого файла.
     * @param auth   объект аутентификации текущего пользователя.
     * @return объект ResponseEntity, содержащий поток данных файла или статус 404.
     */
    @GetMapping("/download-lecture")
    public ResponseEntity<Resource> downloadLecture(@RequestParam Long id,
                                                    @RequestParam Long fileId,
                                                    Authentication auth) {
        log.info("User [{}] initiated download for file ID: {} in lecture ID: {}", auth.getName(), fileId, id);

        try {
            boolean isStaff = auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_TEACHER"));

            LectureDownloadDto dto = subjectViewService.getLectureResource(id, fileId, auth.getName(), isStaff);

            String encodedFilename = java.net.URLEncoder.encode(dto.getOriginalFileName(), java.nio.charset.StandardCharsets.UTF_8).replace("+", "%20");
            org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
            headers.setContentType(org.springframework.http.MediaType.APPLICATION_OCTET_STREAM);
            headers.set(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encodedFilename);

            log.info("Successfully provided file ID: {} for user [{}]", fileId, auth.getName());
            return new ResponseEntity<>(dto.getResource(), headers, org.springframework.http.HttpStatus.OK);
        } catch (Exception e) {
            log.error("File download failed for user [{}]. Reason: {}", auth.getName(), e.getMessage());
            return ResponseEntity.notFound().build();
        }
    }
}