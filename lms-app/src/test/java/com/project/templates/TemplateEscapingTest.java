package com.project.templates;

import com.project.models.LabWork;
import com.project.models.Subject;
import com.project.models.User;
import com.project.models.enums.AssessmentType;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.Role;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Введённый пользователем текст попадает на страницу как текст, а не как разметка.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class TemplateEscapingTest {

    private static final String OWNER = "escape-owner@test.com";
    private static final String ADMIN = "escape-admin@test.com";
    private static final String MARKUP = "<img src=x onerror=alert(1)>";

    /**
     * Неэкранированный вывод Thymeleaf и подстановка значений в разметку внутри скриптов.
     */
    private static final Pattern RAW_OUTPUT = Pattern.compile(
            "th:utext|\\[\\(|(innerHTML|innerHtml|outerHTML)\\s*\\+?=\\s*`[^`]*\\$\\{");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    private Subject subject;

    @BeforeEach
    void createSubjectWithEmptyLab() {
        em.persist(User.builder().email(ADMIN).password("-").fullName("Админ").role(Role.ROLE_ADMIN).build());
        User owner = User.builder().email(OWNER).password("-").fullName("Преподаватель").role(Role.ROLE_TEACHER).build();
        em.persist(owner);
        subject = Subject.builder().title("Сети").status(ContentStatus.HIDDEN)
                .assessmentType(AssessmentType.EXAM).teachers(Set.of(owner)).build();
        em.persist(subject);
        // Работа без описания и файлов: её название попадает в сообщение об отказе в публикации.
        em.persist(LabWork.builder().title(MARKUP).maxScore(10).status(ContentStatus.HIDDEN).subject(subject).build());
        em.flush();
        em.clear();
    }

    @Test
    void labTitleIsEscapedForAdmin() throws Exception {
        expectEscapedError("/admin/subject/change-status", "newStatus", "/admin/subjects",
                user(ADMIN).authorities(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    @Test
    void labTitleIsEscapedForTeacher() throws Exception {
        expectEscapedError("/course-content/change-subject-status", "status", "/course-content?subjectId=" + subject.getId(),
                user(OWNER).authorities(new SimpleGrantedAuthority("ROLE_TEACHER")));
    }

    @Test
    void templatesHaveNoRawOutput() throws Exception {
        Resource[] templates = new PathMatchingResourcePatternResolver().getResources("classpath:/templates/**/*.html");

        assertThat(templates).isNotEmpty();
        for (Resource template : templates) {
            assertThat(RAW_OUTPUT.matcher(template.getContentAsString(StandardCharsets.UTF_8)).find())
                    .as("Неэкранированный вывод в %s", template.getDescription()).isFalse();
        }
    }

    private void expectEscapedError(String path, String statusParam, String page, RequestPostProcessor user) throws Exception {
        var refusal = mockMvc.perform(post(path).param("subjectId", subject.getId().toString())
                        .param(statusParam, "PUBLISHED").with(csrf()).with(user))
                .andExpect(redirectedUrl(page)).andReturn();
        em.clear();

        String html = mockMvc.perform(get(page).flashAttrs(refusal.getFlashMap()).with(user))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(html).contains("&lt;img src=x onerror=alert(1)&gt;").doesNotContain(MARKUP);
    }
}
