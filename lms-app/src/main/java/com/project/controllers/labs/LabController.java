package com.project.controllers.labs;

import com.project.controllers.FileDownloads;
import com.project.dto.course.labs.GradeLabDto;
import com.project.dto.course.labs.LabSubmissionDto;
import com.project.services.UnsupportedFileTypeException;
import com.project.services.lab.LabService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.util.List;

/**
 * Веб-контроллер для управления модулем лабораторных работ.
 * <p>
 * Обрабатывает запросы на загрузку решений студентами
 * и проверку работ преподавателями.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Controller
@RequestMapping("/labs")
@RequiredArgsConstructor
public class LabController {

    private final LabService labService;

    /**
     * Загружает файлы решения лабораторной работы студентом.
     * <p>
     *
     * @param labId идентификатор лабораторной работы.
     * @param files список прикрепленных файлов.
     * @param ra    атрибуты для уведомлений.
     * @param auth  объект текущей сессии.
     * @return редирект на страницу лабораторной работы.
     */
    @PostMapping("/submit")
    @PreAuthorize("hasAnyRole('STUDENT', 'TEACHER', 'ADMIN')")
    public String submitLab(@RequestParam Long labId,
                            @RequestParam("files") List<MultipartFile> files,
                            RedirectAttributes ra,
                            Authentication auth) {
        log.info("User [{}] requested to submit lab work ID: {}", auth.getName(), labId);

        if (files == null || files.isEmpty() || files.get(0).isEmpty()) {
            log.warn("Submission failed: Empty files uploaded by user [{}] for lab ID: {}", auth.getName(), labId);
            ra.addFlashAttribute("errorMessage", "Прикрепите хотя бы один файл.");
            return "redirect:/subjects/lab?id=" + labId;
        }

        try {
            labService.submitLab(labId, files, auth.getName());
            ra.addFlashAttribute("successMessage", "Работа успешно загружена!");
            log.info("User [{}] successfully submitted lab work ID: {}", auth.getName(), labId);
        } catch (SecurityException e) {
            throw new AccessDeniedException("Нет прав на этот раздел");
        } catch (IllegalStateException | UnsupportedFileTypeException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        } catch (IOException e) {
            log.error("Error saving lab files for user [{}] on lab ID: {}. Reason: {}", auth.getName(), labId, e.getMessage());
            ra.addFlashAttribute("errorMessage", "Ошибка при сохранении файлов: " + e.getMessage());
        }

        return "redirect:/subjects/lab?id=" + labId;
    }

    /**
     * Отображает страницу со списком всех сданных решений для преподавателя.
     * <p>
     *
     * @param labId идентификатор лабораторной работы.
     * @param model модель для передачи данных в шаблон.
     * @param auth  объект текущей сессии.
     * @return имя представления со списком решений.
     */
    @GetMapping("/{id}/submissions")
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    public String viewSubmissions(@PathVariable("id") Long labId, Model model, Authentication auth) {
        log.info("User [{}] requested submissions list for lab ID: {}", auth.getName(), labId);

        if (!hasAccess(labId, auth)) {
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        List<LabSubmissionDto> submissions = labService.getSubmissionsForLab(labId);
        model.addAttribute("submissions", submissions);
        model.addAttribute("labId", labId);
        model.addAttribute("gradeDto", new GradeLabDto());

        return "course-content/lab/submissions";
    }

    /**
     * Скачивание файла из решения студента преподавателем.
     *
     * @param submissionId идентификатор сданного решения.
     * @param fileId       идентификатор файла в решении.
     * @param auth         объект текущей сессии.
     * @return файл, 403 для чужого предмета или 404, если файла нет.
     */
    @GetMapping("/submission-file")
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    public ResponseEntity<Resource> downloadSubmissionFile(@RequestParam Long submissionId,
                                                           @RequestParam Long fileId,
                                                           Authentication auth) {
        try {
            if (!hasAccess(labService.getLabIdBySubmission(submissionId), auth)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            }
            return FileDownloads.attachment(labService.getSubmissionFile(submissionId, fileId));
        } catch (Exception e) {
            log.warn("Submission file download failed for user [{}]: {}", auth.getName(), e.getMessage());
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Обрабатывает выставление оценки и комментария преподавателем.
     * <p>
     *
     * @param dto  объект с оценкой.
     * @param ra   атрибуты для уведомлений.
     * @param auth объект текущей сессии.
     * @return редирект на страницу со списком решений.
     */
    @PostMapping("/grade")
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    public String gradeLab(@Valid @ModelAttribute("gradeDto") GradeLabDto dto,
                           RedirectAttributes ra,
                           Authentication auth) {
        log.info("User [{}] initiated grading for submission ID: {}", auth.getName(), dto.getSubmissionId());

        Long labId = labService.getLabIdBySubmission(dto.getSubmissionId());
        if (!hasAccess(labId, auth)) {
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        try {
            labService.gradeLab(dto);
            ra.addFlashAttribute("successMessage", "Оценка успешно выставлена.");
            log.info("User [{}] successfully graded submission ID: {}", auth.getName(), dto.getSubmissionId());
        } catch (IllegalArgumentException e) {
            log.warn("Grading failed for submission ID: {}. Reason: {}", dto.getSubmissionId(), e.getMessage());
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }

        return "redirect:/labs/" + labId + "/submissions";
    }

    /**
     * Удаляет прикрепленный методический файл из лабораторной работы.
     * <p>
     *
     * @param attachmentId идентификатор удаляемого файла.
     * @param auth         объект текущей сессии.
     * @return редирект на форму редактирования лабораторной работы.
     */
    @PostMapping("/lab/attachment/delete")
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    public String deleteLabAttachment(@RequestParam Long attachmentId, Authentication auth) {
        log.info("User [{}] initiated deletion of lab attachment ID: {}", auth.getName(), attachmentId);

        Long labId = labService.getLabIdByAttachment(attachmentId);
        if (!hasAccess(labId, auth)) {
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        labService.deleteAttachment(attachmentId);
        log.info("Successfully deleted lab attachment ID: {}", attachmentId);
        return "redirect:/course-content/lab/edit?id=" + labId;
    }

    private boolean hasAccess(Long labId, Authentication auth) {
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));
        boolean allowed = labService.hasAccessByLab(labId, auth.getName(), isAdmin);
        if (!allowed) {
            log.warn("Access denied for user [{}] to lab ID: {}", auth.getName(), labId);
        }
        return allowed;
    }
}
