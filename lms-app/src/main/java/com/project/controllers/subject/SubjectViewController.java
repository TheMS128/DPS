package com.project.controllers.subject;

import com.project.controllers.FileDownloads;
import com.project.dto.subjects.StudentGradeDto;
import com.project.dto.subjects.SubjectDetailsDto;
import com.project.models.LabWork;
import com.project.services.lab.LabService;
import com.project.services.subject.SubjectViewService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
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
     * Собирает и передает в модель разделы курса, статус сдачи
     * лабораторных работ и текущую успеваемость (только для студентов).
     *
     * @param id    идентификатор запрашиваемого предмета.
     * @param model объект для передачи данных в представление.
     * @param auth  объект аутентификации текущего пользователя.
     * @return имя представления деталей предмета "subject/details".
     */
    @GetMapping("/details/{id}")
    public String details(@PathVariable Long id, Model model, Authentication auth) {
        log.info("User [{}] requested details for subject ID: {}", auth.getName(), id);

        boolean isStaff = isStaff(auth);

        try {
            SubjectDetailsDto dto = subjectViewService.getSubjectDetails(id, auth.getName(), isStaff);
            model.addAttribute("subject", dto.getSubject());
            model.addAttribute("sections", dto.getSections());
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
            throw new AccessDeniedException("Нет прав на этот раздел");
        }
    }

    /**
     * Отображает страницу лабораторной работы: задание, материалы, статус и отправку решения.
     *
     * @param id    идентификатор лабораторной работы.
     * @param model объект для передачи данных в представление.
     * @param auth  объект аутентификации текущего пользователя.
     * @return имя представления "subject/lab".
     */
    @GetMapping("/lab")
    public String lab(@RequestParam Long id, Model model, Authentication auth) {
        try {
            LabWork lab = subjectViewService.getLab(id, auth.getName());
            model.addAttribute("lab", lab);
            model.addAttribute("labId", id);
            model.addAttribute("submission", labService.getStudentSubmissionsMap(lab.getSubject().getId(), auth.getName()).get(id));
            return "subject/lab";
        } catch (SecurityException ex) {
            throw new AccessDeniedException("Нет прав на этот раздел");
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
        try {
            return FileDownloads.attachment(subjectViewService.getLectureResource(id, fileId, auth.getName()));
        } catch (Exception e) {
            log.warn("Lecture file download failed for user [{}]: {}", auth.getName(), e.getMessage());
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Скачивание методического материала лабораторной работы.
     *
     * @param id     идентификатор лабораторной работы.
     * @param fileId идентификатор вложения.
     * @param auth   объект аутентификации текущего пользователя.
     * @return файл или 404, если он недоступен пользователю или отсутствует.
     */
    @GetMapping("/download-lab-attachment")
    public ResponseEntity<Resource> downloadLabAttachment(@RequestParam Long id,
                                                          @RequestParam Long fileId,
                                                          Authentication auth) {
        try {
            return FileDownloads.attachment(subjectViewService.getLabAttachmentResource(id, fileId, auth.getName()));
        } catch (Exception e) {
            log.warn("Lab attachment download failed for user [{}]: {}", auth.getName(), e.getMessage());
            return ResponseEntity.notFound().build();
        }
    }

    private static boolean isStaff(Authentication auth) {
        return auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_TEACHER"));
    }
}
