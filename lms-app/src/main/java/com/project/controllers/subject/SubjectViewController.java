package com.project.controllers.subject;

import com.project.controllers.FileDownloads;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Веб-контроллер для отображения содержимого учебных предметов.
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
}
