package com.project.controllers.subject;

import com.project.models.LabAttachment;
import com.project.models.LabSubmission;
import com.project.models.LabWork;
import com.project.models.Lecture;
import com.project.models.LectureAttachment;
import com.project.models.Subject;
import com.project.models.TestAttempt;
import com.project.models.User;
import com.project.models.enums.AssessmentType;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.CourseItemType;
import com.project.models.enums.Role;
import com.project.services.coursecontent.CourseSectionService;
import com.project.storage.FileStorage;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Просмотр курса сотрудниками: преподаватель видит только свои предметы, но в них и скрытое, администратор — все.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CourseAccessTest {

    private static final String OWNER = "course-owner@test.com";
    private static final String STRANGER = "course-stranger@test.com";
    private static final String ADMIN = "course-admin@test.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private CourseSectionService sectionService;

    @MockitoBean
    private FileStorage fileStorage;

    private User owner;
    private Course published;
    private Course hidden;

    @BeforeEach
    void createCourses() {
        when(fileStorage.load(anyString())).thenReturn(new ByteArrayResource("data".getBytes()));
        when(fileStorage.store(anyString(), anyString(), any(), anyLong())).thenReturn("key");

        owner = persist(User.builder().email(OWNER).password("-").fullName("Преподаватель").role(Role.ROLE_TEACHER).build());
        persist(User.builder().email(STRANGER).password("-").fullName("Чужой").role(Role.ROLE_TEACHER).build());
        persist(User.builder().email(ADMIN).password("-").fullName("Админ").role(Role.ROLE_ADMIN).build());
        published = createCourse("Открытый курс", ContentStatus.PUBLISHED);
        hidden = createCourse("Скрытый курс", ContentStatus.HIDDEN);
        sync();
    }

    @Test
    void strangerSeesNothing() throws Exception {
        perform("/api/subjects", STRANGER).andExpect(status().isOk())
                .andExpect(content().string(not(containsString(published.subject().getTitle()))))
                .andExpect(content().string(not(containsString(hidden.subject().getTitle()))));

        for (Course course : List.of(published, hidden)) {
            for (String page : course.pages()) {
                perform(page, STRANGER).andExpect(status().isForbidden());
            }
            for (String file : course.files()) {
                perform(file, STRANGER).andExpect(status().isNotFound());
            }
            startTest(course, STRANGER).andExpect(status().isForbidden());
            submitLab(course, STRANGER).andExpect(status().isForbidden());
        }

        assertThat(attempts()).isEmpty();
        assertThat(submissions()).isEmpty();
        verifyNoInteractions(fileStorage);
    }

    @ParameterizedTest
    @ValueSource(strings = {OWNER, ADMIN})
    void ownerAndAdminSeeEverything(String email) throws Exception {
        for (Course course : List.of(published, hidden)) {
            startTest(course, email).andExpect(redirectedUrl("/subjects/take-test?testId=" + course.test().getId()));
            perform("/api/subjects", email).andExpect(content().string(containsString(course.subject().getTitle())));
            for (String page : course.pages()) {
                perform(page, email).andExpect(status().isOk());
            }
            for (String file : course.files()) {
                perform(file, email).andExpect(status().isOk()).andExpect(content().string("data"));
            }
            submitLab(course, email).andExpect(redirectedUrl("/subjects/lab?id=" + course.lab().getId()));
        }

        assertThat(attempts()).hasSize(2);
        assertThat(submissions()).hasSize(2);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/subjects/details/0", "/subjects/lab?id=0", "/subjects/start-test?testId=0",
            "/subjects/test-result?attemptId=0"})
    void missingRecordIsNotFound(String page) throws Exception {
        perform(page, OWNER).andExpect(status().isNotFound());
    }

    private Course createCourse(String title, ContentStatus status) {
        Subject subject = persist(Subject.builder().title(title).status(status)
                .assessmentType(AssessmentType.EXAM).teachers(Set.of(owner)).build());
        sectionService.createDefaultSections(subject);

        Lecture lecture = Lecture.builder().title("Лекция").dateAdded(LocalDateTime.now()).status(status).subject(subject).build();
        lecture.getAttachments().add(LectureAttachment.builder()
                .filePath("l").originalFileName("lecture.pdf").lecture(lecture).build());
        persist(lecture);
        sectionService.placeItem(subject, null, CourseItemType.LECTURE, lecture.getId());

        com.project.models.Test test = persist(com.project.models.Test.builder()
                .title("Тест").status(status).subject(subject).build());
        sectionService.placeItem(subject, null, CourseItemType.TEST, test.getId());

        LabWork lab = LabWork.builder().title("Лабораторная").maxScore(10).status(status).subject(subject).build();
        lab.getAttachments().add(LabAttachment.builder().filePath("a").originalFileName("task.pdf").labWork(lab).build());
        persist(lab);
        sectionService.placeItem(subject, null, CourseItemType.LAB, lab.getId());
        return new Course(subject, lecture, test, lab);
    }

    private ResultActions perform(String url, String email) throws Exception {
        ResultActions result = mockMvc.perform(get(url).with(as(email)));
        sync();
        return result;
    }

    private ResultActions startTest(Course course, String email) throws Exception {
        ResultActions result = mockMvc.perform(post("/subjects/start-test")
                .param("testId", course.test().getId().toString()).with(csrf()).with(as(email)));
        sync();
        return result;
    }

    private ResultActions submitLab(Course course, String email) throws Exception {
        ResultActions result = mockMvc.perform(multipart("/labs/submit")
                .file(new MockMultipartFile("files", "report.docx", "application/octet-stream", new byte[]{1}))
                .param("labId", course.lab().getId().toString()).with(csrf()).with(as(email)));
        sync();
        return result;
    }

    private static RequestPostProcessor as(String email) {
        Role role = email.equals(ADMIN) ? Role.ROLE_ADMIN : Role.ROLE_TEACHER;
        return user(email).authorities(new SimpleGrantedAuthority(role.name()));
    }

    private List<TestAttempt> attempts() {
        return em.createQuery("from TestAttempt", TestAttempt.class).getResultList();
    }

    private List<LabSubmission> submissions() {
        return em.createQuery("from LabSubmission", LabSubmission.class).getResultList();
    }

    private <T> T persist(T entity) {
        em.persist(entity);
        return entity;
    }

    private void sync() {
        em.flush();
        em.clear();
    }

    private record Course(Subject subject, Lecture lecture, com.project.models.Test test, LabWork lab) {

        List<String> pages() {
            return List.of("/subjects/details/" + subject.getId(), "/subjects/lab?id=" + lab.getId(),
                    "/subjects/start-test?testId=" + test.getId(), "/subjects/take-test?testId=" + test.getId());
        }

        List<String> files() {
            return List.of(
                    "/subjects/download-lecture?id=" + lecture.getId() + "&fileId=" + lecture.getAttachments().getFirst().getId(),
                    "/subjects/download-lab-attachment?id=" + lab.getId() + "&fileId=" + lab.getAttachments().getFirst().getId());
        }
    }
}
