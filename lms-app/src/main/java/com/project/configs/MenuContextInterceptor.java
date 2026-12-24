package com.project.configs;

import com.project.dto.course.labs.LabWorkDto;
import com.project.dto.course.lectures.LectureDto;
import com.project.dto.course.tests.QuestionDto;
import com.project.dto.course.tests.TakeTestDto;
import com.project.dto.course.tests.TestDto;
import com.project.dto.course.tests.TestStatsDto;
import com.project.dto.subjects.CourseContentDto;
import com.project.models.LabWork;
import com.project.models.Subject;
import com.project.models.Test;
import com.project.models.TestAttempt;
import com.project.repositories.LabWorkRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;

import java.util.Map;

/**
 * Определяет контекст главного меню по модели страницы и кладёт его в атрибут {@code menu}.
 * <p>
 * Контроллеры о меню не знают: открытые курс, тест и лабораторная работа
 * вычисляются по атрибутам, которые они уже передают в представление.
 */
@Component
@RequiredArgsConstructor
public class MenuContextInterceptor implements HandlerInterceptor {

    private final LabWorkRepository labWorkRepository;

    @Override
    public void postHandle(HttpServletRequest request,
                           HttpServletResponse response,
                           Object handler,
                           ModelAndView modelAndView) {
        if (modelAndView == null || modelAndView.getViewName() == null
                || modelAndView.getViewName().startsWith("redirect:")) {
            return;
        }
        boolean management = request.getRequestURI().startsWith(request.getContextPath() + "/course-content");
        modelAndView.addObject("menu", resolve(modelAndView.getModel(), management));
    }

    /**
     * @param model      модель страницы.
     * @param management признак страницы управления курсом: только на них открытым считается тест.
     */
    private MenuContext resolve(Map<String, Object> model, boolean management) {
        if (model.get("takeTestDto") instanceof TakeTestDto) {
            return new MenuContext(null, null, null, true);
        }
        if (model.get("contentModel") instanceof CourseContentDto dto) {
            return new MenuContext(dto.getId(), null, null, false);
        }
        if (model.get("statsModel") instanceof TestStatsDto dto) {
            return new MenuContext(dto.getSubjectId(), dto.getTestId(), null, false);
        }
        if (model.get("questionDto") instanceof QuestionDto dto) {
            return new MenuContext(dto.getSubjectId(), dto.getTestId(), null, false);
        }
        if (model.get("testDto") instanceof TestDto dto) {
            return new MenuContext(dto.getSubjectId(), dto.getId(), null, false);
        }
        if (model.get("labWorkDto") instanceof LabWorkDto dto) {
            return new MenuContext(dto.getSubjectId(), null, dto.getId(), false);
        }
        if (model.get("lectureDto") instanceof LectureDto dto) {
            return new MenuContext(dto.getSubjectId(), null, null, false);
        }
        if (model.get("labId") instanceof Long labId) {
            Long courseId = labWorkRepository.findById(labId).map(LabWork::getSubject).map(Subject::getId).orElse(null);
            return new MenuContext(courseId, null, labId, false);
        }
        if (model.get("test") instanceof Test test) {
            return new MenuContext(test.getSubject().getId(), management ? test.getId() : null, null, false);
        }
        if (model.get("attempt") instanceof TestAttempt attempt) {
            return new MenuContext(attempt.getTest().getSubject().getId(), null, null, false);
        }
        if (model.get("subject") instanceof Subject subject) {
            return new MenuContext(subject.getId(), null, null, false);
        }
        return MenuContext.EMPTY;
    }
}
