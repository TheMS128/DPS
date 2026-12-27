package com.project.configs;

import com.project.dto.course.labs.LabWorkDto;
import com.project.dto.course.lectures.LectureDto;
import com.project.dto.course.tests.QuestionDto;
import com.project.dto.course.tests.TestDto;
import com.project.dto.course.tests.TestStatsDto;
import com.project.dto.subjects.CourseContentDto;
import com.project.models.LabWork;
import com.project.models.Subject;
import com.project.models.Test;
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
        modelAndView.addObject("menu", resolve(modelAndView.getModel()));
    }

    private MenuContext resolve(Map<String, Object> model) {
        if (model.get("contentModel") instanceof CourseContentDto dto) {
            return new MenuContext(dto.getId(), null, null);
        }
        if (model.get("statsModel") instanceof TestStatsDto dto) {
            return new MenuContext(dto.getSubjectId(), dto.getTestId(), null);
        }
        if (model.get("questionDto") instanceof QuestionDto dto) {
            return new MenuContext(dto.getSubjectId(), dto.getTestId(), null);
        }
        if (model.get("testDto") instanceof TestDto dto) {
            return new MenuContext(dto.getSubjectId(), dto.getId(), null);
        }
        if (model.get("labWorkDto") instanceof LabWorkDto dto) {
            return new MenuContext(dto.getSubjectId(), null, dto.getId());
        }
        if (model.get("lectureDto") instanceof LectureDto dto) {
            return new MenuContext(dto.getSubjectId(), null, null);
        }
        if (model.get("labId") instanceof Long labId) {
            Long courseId = labWorkRepository.findById(labId).map(LabWork::getSubject).map(Subject::getId).orElse(null);
            return new MenuContext(courseId, null, labId);
        }
        if (model.get("test") instanceof Test test) {
            return new MenuContext(test.getSubject().getId(), test.getId(), null);
        }
        if (model.get("subject") instanceof Subject subject) {
            return new MenuContext(subject.getId(), null, null);
        }
        return MenuContext.EMPTY;
    }
}
