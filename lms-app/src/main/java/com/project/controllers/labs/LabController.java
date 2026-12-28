package com.project.controllers.labs;

import com.project.controllers.FileDownloads;
import com.project.services.lab.LabService;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Веб-контроллер для управления модулем лабораторных работ.
 * <p>
 * Отдаёт файлы решений и удаляет методические материалы. Проверка решений — в LabReviewApiController.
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
     * Скачивание файла из решения: своего или студента своего предмета.
     *
     * @param fileId идентификатор файла в решении.
     * @param auth   объект текущей сессии.
     * @return файл, 403 для чужого решения или 404, если файла нет.
     */
    @GetMapping("/submission-file")
    @PreAuthorize("hasAnyRole('STUDENT', 'TEACHER', 'ADMIN')")
    public ResponseEntity<Resource> downloadSubmissionFile(@RequestParam Long fileId, Authentication auth) {
        try {
            return FileDownloads.attachment(labService.getSubmissionFile(fileId, auth.getName(), isAdmin(auth)));
        } catch (SecurityException e) {
            log.warn("Access denied for user [{}] to submission file ID: {}", auth.getName(), fileId);
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (Exception e) {
            log.warn("Submission file download failed for user [{}]: {}", auth.getName(), e.getMessage());
            return ResponseEntity.notFound().build();
        }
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

    private static boolean isAdmin(Authentication auth) {
        return auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    private boolean hasAccess(Long labId, Authentication auth) {
        boolean allowed = labService.hasAccessByLab(labId, auth.getName(), isAdmin(auth));
        if (!allowed) {
            log.warn("Access denied for user [{}] to lab ID: {}", auth.getName(), labId);
        }
        return allowed;
    }
}
