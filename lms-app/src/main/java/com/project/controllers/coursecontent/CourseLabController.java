package com.project.controllers.coursecontent;

import com.project.dto.course.labs.LabWorkDto;
import com.project.models.enums.ContentStatus;
import com.project.services.UnsupportedFileTypeException;
import com.project.services.coursecontent.CourseDashboardService;
import com.project.services.lab.LabService;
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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;

/**
 * Веб-контроллер управления лабораторными и практическими работами.
 * <p>
 * Обеспечивает интерфейс создания заданий, изменения баллов и дедлайнов.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Controller
@RequiredArgsConstructor
@RequestMapping("/course-content")
@PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
public class CourseLabController {

    private final LabService labService;
    private final CourseDashboardService courseDashboardService;

    /**
     * Отображает страницу управления лабораторными работами.
     * <p>
     *
     * @param subjectId идентификатор предмета.
     * @param model     модель для представления.
     * @param auth      аутентификация.
     * @return представление управления лабами.
     */
    @GetMapping("/labs")
    public String manageLabs(@RequestParam Long subjectId, Model model, Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] requested labs management view for subject ID: {}", email, subjectId);

        if (!courseDashboardService.hasAccessBySubject(subjectId, email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to view labs for subject ID: {}", email, subjectId);
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        model.addAttribute("subject", courseDashboardService.getSubjectById(subjectId));
        return "course-content/lab/manage";
    }

    /**
     * Форма создания лабораторной работы.
     * <p>
     *
     * @param subjectId идентификатор предмета.
     * @param sectionId раздел для нового элемента или {@code null}.
     * @param model     модель для передачи DTO.
     * @param auth      аутентификация.
     * @return представление формы создания лабы.
     */
    @GetMapping("/lab/create")
    public String createLabForm(@RequestParam Long subjectId,
                                @RequestParam(required = false) Long sectionId,
                                Model model,
                                Authentication auth) {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] requested lab creation form for subject ID: {}", email, subjectId);

        if (!courseDashboardService.hasAccessBySubject(subjectId, email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to view lab creation form for subject ID: {}", email, subjectId);
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        LabWorkDto dto = new LabWorkDto();
        dto.setSubjectId(subjectId);
        dto.setSectionId(sectionId);
        model.addAttribute("labWorkDto", dto);
        return "course-content/lab/create";
    }

    /**
     * Обработка создания лабораторной работы.
     * <p>
     *
     * @param dto    передаваемый DTO с параметрами задания.
     * @param result результаты валидации.
     * @param auth   объект аутентификации.
     * @return редирект на список лаб.
     * @throws IOException при ошибке сохранения файлов задания.
     */
    @PostMapping("/lab/create")
    public String createLab(@Valid @ModelAttribute("labWorkDto") LabWorkDto dto,
                            BindingResult result,
                            Authentication auth) throws IOException {
        String email = auth.getName();
        boolean isAdmin = auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));

        log.info("User [{}] initiated lab creation for subject ID: {}", email, dto.getSubjectId());

        if (!courseDashboardService.hasAccessBySubject(dto.getSubjectId(), email, isAdmin)) {
            log.warn("Access denied for user [{}] attempting to create lab for subject ID: {}", email, dto.getSubjectId());
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        if (result.hasErrors()) {
            log.warn("Validation errors occurred during lab creation by user [{}]", email);
            return "course-content/lab/create";
        }

        try {
            labService.createLabWork(dto);
        } catch (UnsupportedFileTypeException e) {
            result.rejectValue("newAttachments", "type", e.getMessage());
            return "course-content/lab/create";
        }
        log.info("User [{}] successfully created lab for subject ID: {}", email, dto.getSubjectId());

        return dto.getSectionId() == null
                ? "redirect:/course-content/labs?subjectId=" + dto.getSubjectId()
                : "redirect:/course-content/sections?subjectId=" + dto.getSubjectId() + "#section-" + dto.getSectionId();
    }

    /**
     * Форма редактирования лабораторной работы.
     * <p>
     *
     * @param id    идентификатор лабораторной работы.
     * @param model модель для передачи предзаполненного DTO.
     * @param auth  аутентификация.
     * @return представление формы редактирования.
     */
    @GetMapping("/lab/edit")
    public String editLabForm(@RequestParam Long id, Model model, Authentication auth) {
        log.info("User [{}] requested lab edit form for lab ID: {}", auth.getName(), id);
        if (!hasAccess(id, auth)) {
            throw new AccessDeniedException("Нет прав на этот раздел");
        }
        model.addAttribute("labWorkDto", labService.getLabWorkEditDto(id));
        return "course-content/lab/edit";
    }

    /**
     * Обработка редактирования лабораторной работы.
     * <p>
     *
     * @param dto    DTO с обновленными параметрами работы.
     * @param result результаты валидации.
     * @param auth   объект аутентификации.
     * @return редирект на список лаб предмета.
     * @throws IOException при ошибке сохранения новых файлов.
     */
    @PostMapping("/lab/edit")
    public String editLab(@Valid @ModelAttribute("labWorkDto") LabWorkDto dto,
                          BindingResult result,
                          Authentication auth) throws IOException {
        String email = auth.getName();
        log.info("User [{}] initiated lab update for lab ID: {}", email, dto.getId());

        if (!hasAccess(dto.getId(), auth)) {
            throw new AccessDeniedException("Нет прав на этот раздел");
        }

        if (result.hasErrors()) {
            log.warn("Validation errors occurred during lab update by user [{}]", email);
            return "course-content/lab/edit";
        }

        Long subjectId;
        try {
            subjectId = labService.updateLabWork(dto);
        } catch (UnsupportedFileTypeException e) {
            result.rejectValue("newAttachments", "type", e.getMessage());
            dto.setExistingAttachments(labService.getLabWorkEditDto(dto.getId()).getExistingAttachments());
            return "course-content/lab/edit";
        }
        log.info("User [{}] successfully updated lab ID: {}", email, dto.getId());

        return "redirect:/course-content/labs?subjectId=" + subjectId;
    }

    /**
     * Удаление лабораторной работы.
     * <p>
     *
     * @param id   идентификатор лабораторной работы.
     * @param auth аутентификация.
     * @return редирект на список лаб предмета.
     */
    @PostMapping("/lab/delete")
    public String deleteLab(@RequestParam Long id, Authentication auth) {
        log.info("User [{}] initiated deletion of lab ID: {}", auth.getName(), id);
        if (!hasAccess(id, auth)) {
            throw new AccessDeniedException("Нет прав на этот раздел");
        }
        Long subjectId = labService.deleteLabWork(id);
        log.info("User [{}] successfully deleted lab ID: {}", auth.getName(), id);
        return "redirect:/course-content/labs?subjectId=" + subjectId;
    }

    /**
     * Изменение типа (Обязательная/Дополнительная).
     * <p>
     *
     * @param labId       идентификатор лабораторной работы.
     * @param isMandatory новый статус обязательности.
     * @param auth        аутентификация.
     * @return редирект на список лаб.
     */
    @PostMapping("/lab/change-mandatory")
    public String changeLabMandatory(@RequestParam Long labId, @RequestParam Boolean isMandatory, Authentication auth) {
        log.info("User [{}] initiated mandatory status change to {} for lab ID: {}", auth.getName(), isMandatory, labId);
        if (!hasAccess(labId, auth)) {
            throw new AccessDeniedException("Нет прав на этот раздел");
        }
        Long subjectId = labService.changeLabMandatoryStatus(labId, isMandatory);
        log.info("User [{}] successfully changed mandatory status of lab ID: {} to {}", auth.getName(), labId, isMandatory);
        return "redirect:/course-content/labs?subjectId=" + subjectId;
    }

    /**
     * Инлайн-изменение максимального балла за работу.
     * <p>
     *
     * @param labId    идентификатор работы.
     * @param maxScore новое значение максимального балла.
     * @param auth     аутентификация.
     * @return редирект на список лаб предмета.
     */
    @PostMapping("/lab/change-max-score")
    public String changeLabMaxScore(@RequestParam Long labId, @RequestParam Integer maxScore, Authentication auth) {
        log.info("User [{}] initiated max score change to {} for lab ID: {}", auth.getName(), maxScore, labId);
        if (!hasAccess(labId, auth)) {
            throw new AccessDeniedException("Нет прав на этот раздел");
        }
        Long subjectId = labService.changeLabMaxScore(labId, maxScore);
        log.info("User [{}] successfully changed max score of lab ID: {} to {}", auth.getName(), labId, maxScore);
        return "redirect:/course-content/labs?subjectId=" + subjectId;
    }

    /**
     * Публикует или скрывает лабораторную работу.
     *
     * @param id     идентификатор лабораторной работы.
     * @param status новый статус.
     * @param ra     атрибуты для сообщения об ошибке.
     * @param auth   объект аутентификации текущего пользователя.
     * @return редирект на список лабораторных работ предмета.
     */
    @PostMapping("/lab/change-status")
    public String changeLabStatus(@RequestParam Long id,
                                  @RequestParam ContentStatus status,
                                  RedirectAttributes ra,
                                  Authentication auth) {
        if (!hasAccess(id, auth)) {
            throw new AccessDeniedException("Нет прав на этот раздел");
        }
        Long subjectId = labService.getLabWorkEditDto(id).getSubjectId();
        try {
            labService.changeLabStatus(id, status);
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/course-content/labs?subjectId=" + subjectId;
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
