package com.project.controllers.coursecontent;

import com.project.dto.course.lectures.LectureDto;
import com.project.models.enums.ContentStatus;
import com.project.services.UnsupportedFileTypeException;
import com.project.services.coursecontent.CourseDashboardService;
import com.project.services.coursecontent.CourseLectureService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.io.IOException;

/**
 * Веб-контроллер управления лекционными материалами.
 * <p>
 * Предоставляет интерфейс для загрузки, редактирования и удаления
 * методических файлов лекций.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Controller
@RequestMapping("/course-content")
@PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
@RequiredArgsConstructor
public class CourseLectureController {

    private final CourseLectureService lectureService;
    private final CourseDashboardService dashboardService;

    /**
     * Отображает страницу управления лекциями в рамках предмета.
     *
     * @param subjectId уникальный идентификатор предмета.
     * @param model     объект для передачи данных в представление.
     * @param auth      объект аутентификации текущего пользователя.
     * @return имя представления для управления лекциями.
     */
    @GetMapping("/lectures")
    public String manageLectures(@RequestParam Long subjectId, Model model, Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] requested lectures management view for subject ID: {}", email, subjectId);

        if (!dashboardService.hasAccessBySubject(subjectId, email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to view lectures of subject ID: {}", email, subjectId);
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        model.addAttribute("subject", dashboardService.getSubjectById(subjectId));
        return "course-content/lecture/manage";
    }

    /**
     * Отображает форму создания новой лекции.
     *
     * @param subjectId уникальный идентификатор предмета.
     * @param sectionId раздел для нового элемента или {@code null}.
     * @param model     объект для передачи DTO в представление.
     * @param auth      объект аутентификации текущего пользователя.
     * @return имя представления с формой создания лекции.
     */
    @GetMapping("/lecture/create")
    public String createLecture(@RequestParam Long subjectId,
                                @RequestParam(required = false) Long sectionId,
                                Model model,
                                Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] requested lecture creation form for subject ID: {}", email, subjectId);

        if (!dashboardService.hasAccessBySubject(subjectId, email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to access lecture creation form for subject ID: {}", email, subjectId);
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        LectureDto dto = new LectureDto();
        dto.setSubjectId(subjectId);
        dto.setSectionId(sectionId);
        model.addAttribute("lectureDto", dto);
        return "course-content/lecture/create";
    }

    /**
     * Обрабатывает создание новой лекции и загрузку прикрепленных файлов.
     *
     * @param dto    DTO с данными лекции из формы.
     * @param result объект, содержащий результаты валидации формы.
     * @param auth   объект аутентификации текущего пользователя.
     * @return редирект на список лекций при успешном сохранении.
     * @throws IOException в случае ошибки сохранения файла на диск.
     */
    @PostMapping("/lecture/create")
    public String createLecture(@Valid @ModelAttribute("lectureDto") LectureDto dto,
                                BindingResult result,
                                Authentication auth) throws IOException {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] initiated lecture creation for subject ID: {}", email, dto.getSubjectId());

        if (!dashboardService.hasAccessBySubject(dto.getSubjectId(), email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to create lecture for subject ID: {}", email, dto.getSubjectId());
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        if (dto.getNewFiles() == null || dto.getNewFiles().isEmpty() || dto.getNewFiles().get(0).isEmpty()) {
            result.rejectValue("newFiles", "err", "Необходимо прикрепить хотя бы один файл");
        }

        if (result.hasErrors()) {
            log.warn("Validation errors occurred during lecture creation by user [{}]", email);
            return "course-content/lecture/create";
        }

        try {
            lectureService.createLecture(dto);
        } catch (UnsupportedFileTypeException e) {
            result.rejectValue("newFiles", "type", e.getMessage());
            return "course-content/lecture/create";
        }
        log.info("User [{}] successfully created lecture for subject ID: {}", email, dto.getSubjectId());

        return dto.getSectionId() == null
                ? "redirect:/course-content/lectures?subjectId=" + dto.getSubjectId()
                : "redirect:/course-content/sections?subjectId=" + dto.getSubjectId() + "#section-" + dto.getSectionId();
    }

    /**
     * Отображает форму редактирования существующей лекции.
     *
     * @param id    уникальный идентификатор лекции.
     * @param model объект для передачи текущих данных лекции в представление.
     * @param auth  объект аутентификации текущего пользователя.
     * @return имя представления с формой редактирования.
     */
    @GetMapping("/lecture/edit")
    public String editLecture(@RequestParam Long id, Model model, Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] requested lecture edit form for lecture ID: {}", email, id);

        if (!lectureService.hasAccessByLecture(id, email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to edit lecture ID: {}", email, id);
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        model.addAttribute("lectureDto", lectureService.getLectureEditDto(id));
        return "course-content/lecture/edit";
    }

    /**
     * Обрабатывает запрос на обновление данных лекции и загрузку новых файлов.
     *
     * @param dto    DTO с обновленными данными лекции.
     * @param result объект, содержащий результаты валидации формы.
     * @param auth   объект аутентификации текущего пользователя.
     * @return редирект на список лекций при успешном обновлении.
     * @throws IOException в случае ошибки сохранения нового файла на диск.
     */
    @PostMapping("/lecture/edit")
    public String editLecture(@Valid @ModelAttribute("lectureDto") LectureDto dto,
                              BindingResult result,
                              Authentication auth) throws IOException {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] initiated lecture update for lecture ID: {}", email, dto.getId());

        if (!lectureService.hasAccessByLecture(dto.getId(), email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to update lecture ID: {}", email, dto.getId());
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        if (result.hasErrors()) {
            log.warn("Validation errors occurred during lecture update by user [{}]", email);
            return "course-content/lecture/edit";
        }

        Long subjectId;
        try {
            subjectId = lectureService.updateLecture(dto);
        } catch (UnsupportedFileTypeException e) {
            result.rejectValue("newFiles", "type", e.getMessage());
            dto.setAttachments(lectureService.getLectureEditDto(dto.getId()).getAttachments());
            return "course-content/lecture/edit";
        }
        log.info("User [{}] successfully updated lecture ID: {}", email, dto.getId());

        return "redirect:/course-content/lectures?subjectId=" + subjectId;
    }

    /**
     * Выполняет удаление лекции и связанного с ней файла с сервера.
     *
     * @param id   уникальный идентификатор лекции.
     * @param auth объект аутентификации текущего пользователя.
     * @return редирект на список лекций предмета.
     */
    @PostMapping("/lecture/delete")
    public String deleteLecture(@RequestParam Long id, Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] initiated deletion of lecture ID: {}", email, id);

        if (!lectureService.hasAccessByLecture(id, email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to delete lecture ID: {}", email, id);
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        Long subjectId = lectureService.deleteLecture(id);
        log.info("User [{}] successfully deleted lecture ID: {}", email, id);

        return "redirect:/course-content/lectures?subjectId=" + subjectId;
    }

    /**
     * Удаляет один файл лекции.
     *
     * @param fileId    идентификатор файла.
     * @param lectureId идентификатор лекции, к которой он прикреплён.
     * @param auth      объект аутентификации текущего пользователя.
     * @return редирект на форму редактирования лекции.
     */
    @PostMapping("/lecture/delete-file")
    public String deleteLectureFile(@RequestParam Long fileId, @RequestParam Long lectureId, Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] initiated deletion of file ID: {} from lecture ID: {}", email, fileId, lectureId);

        if (!lectureService.hasAccessByLecture(lectureId, email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to delete file of lecture ID: {}", email, lectureId);
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        lectureService.deleteLectureAttachment(fileId, lectureId);
        return "redirect:/course-content/lecture/edit?id=" + lectureId;
    }

    /**
     * Изменяет статус видимости отдельной лекции (Опубликована/Скрыта).
     *
     * @param id     уникальный идентификатор лекции.
     * @param status новый целевой статус контента.
     * @param auth   объект аутентификации текущего пользователя.
     * @return редирект на страницу управления лекциями предмета.
     */
    @PostMapping("/lecture/change-status")
    public String changeLectureStatus(@RequestParam Long id, @RequestParam ContentStatus status, Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] requested status change to {} for lecture ID: {}", email, status, id);

        if (!lectureService.hasAccessByLecture(id, email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to change status of lecture ID: {}", email, id);
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        Long subjectId = lectureService.changeLectureStatus(id, status);
        log.info("User [{}] successfully changed status of lecture ID: {} to {}", email, id, status);

        return "redirect:/course-content/lectures?subjectId=" + subjectId;
    }
}
