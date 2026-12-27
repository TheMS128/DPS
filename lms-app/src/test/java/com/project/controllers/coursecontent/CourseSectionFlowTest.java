package com.project.controllers.coursecontent;

import com.project.dto.subjects.CourseItemDto;
import com.project.dto.subjects.CourseSectionDto;
import com.project.models.CourseItem;
import com.project.models.CourseSection;
import com.project.models.Group;
import com.project.models.LabAttachment;
import com.project.models.LabSubmission;
import com.project.models.LabWork;
import com.project.models.Lecture;
import com.project.models.LectureAttachment;
import com.project.models.Subject;
import com.project.models.User;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.CourseItemType;
import com.project.models.enums.Role;
import com.project.services.admin.AdminSubjectService;
import com.project.services.coursecontent.CourseSectionService;
import com.project.services.gradebook.GradebookService;
import com.project.storage.FileStorage;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
import java.util.NoSuchElementException;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Разделы курса целиком: редактирование преподавателем и то, что из этого видит студент.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CourseSectionFlowTest {

    private static final String STUDENT = "section-student@test.com";
    private static final String TEACHER = "section-teacher@test.com";
    private static final String STRANGER = "section-stranger@test.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private CourseSectionService sectionService;

    @Autowired
    private AdminSubjectService adminSubjectService;

    @Autowired
    private GradebookService gradebookService;

    @MockitoBean
    private FileStorage fileStorage;

    private Subject subject;
    private Lecture lecture;
    private com.project.models.Test test;
    private LabWork lab;

    @BeforeEach
    void createCourse() throws Exception {
        when(fileStorage.load(anyString())).thenReturn(new ByteArrayResource("data".getBytes()));
        when(fileStorage.store(anyString(), anyString(), any(), anyLong())).thenReturn("key");

        Group group = persist(Group.builder().groupName("SECT-1").build());
        persist(User.builder().email(STUDENT).password("-").fullName("Студент").role(Role.ROLE_STUDENT).group(group).build());
        persist(User.builder().email(STRANGER).password("-").fullName("Чужой").role(Role.ROLE_TEACHER).build());
        User teacher = persist(User.builder().email(TEACHER).password("-").fullName("Преподаватель").role(Role.ROLE_TEACHER).build());
        subject = persist(Subject.builder().title("Сети").status(ContentStatus.PUBLISHED)
                .enrolledGroups(Set.of(group)).teachers(Set.of(teacher)).build());
        sectionService.createDefaultSections(subject);

        lecture = Lecture.builder().title("Лекция о маршрутах").dateAdded(LocalDateTime.now())
                .status(ContentStatus.PUBLISHED).subject(subject).build();
        lecture.getAttachments().add(LectureAttachment.builder()
                .filePath("l").originalFileName("lecture.pdf").lecture(lecture).build());
        persist(lecture);
        test = persist(com.project.models.Test.builder().title("Тест о протоколах")
                .subject(subject).status(ContentStatus.PUBLISHED).build());
        lab = createLab("Работа с сокетами");
        sectionService.placeItem(subject, null, CourseItemType.LECTURE, lecture.getId());
        sectionService.placeItem(subject, null, CourseItemType.TEST, test.getId());
        sync();
    }

    @Test
    void newItemsGoToDefaultSections() {
        assertThat(sections()).extracting(CourseSectionDto::title).containsExactly("Материалы", "Тестирование", "Практика");
        assertThat(titles(0)).containsExactly("Лекция о маршрутах");
        assertThat(titles(1)).containsExactly("Тест о протоколах");
        assertThat(titles(2)).containsExactly("Работа с сокетами");
    }

    @Test
    void renamedDefaultSectionIsCreatedAnew() {
        sectionService.renameSection(section(2), "Лабораторные");
        createLab("Вторая");
        sync();

        assertThat(sections()).extracting(CourseSectionDto::title)
                .containsExactly("Материалы", "Тестирование", "Лабораторные", "Практика");
        assertThat(titles(3)).containsExactly("Вторая");
    }

    @Test
    void studentSeesWholeCourse() throws Exception {
        details(student()).andExpect(status().isOk())
                .andExpect(content().string(containsString("Лекция о маршрутах")))
                .andExpect(content().string(containsString("Тест о протоколах")))
                .andExpect(content().string(containsString("lecture.pdf")))
                .andExpect(jsonPath("$.sections[2].items[0].lab.id").value(lab.getId()))
                .andExpect(jsonPath("$.sections[2].items[0].lab.state").value("NOT_SUBMITTED"))
                .andExpect(jsonPath("$.grade.missingWorks.length()").value(2));
        expectAccess(true, true, true);
    }

    @Test
    void hiddenSectionClosesItsItemsEvenByDirectLink() throws Exception {
        for (int i = 0; i < 3; i++) {
            change("/section/change-status", "id", section(i), "status", "HIDDEN").andExpect(status().is3xxRedirection());
        }
        sync();

        details(student()).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Лекция о маршрутах"))))
                .andExpect(jsonPath("$.sections").isEmpty());
        details(teacher()).andExpect(jsonPath("$.sections[0].hidden").value(true))
                .andExpect(jsonPath("$.sections[0].items[0].title").value("Лекция о маршрутах"))
                .andExpect(jsonPath("$.sections[2].items[0].lab.state").isEmpty())
                .andExpect(jsonPath("$.grade").isEmpty());
        expectAccess(false, false, false);
    }

    @Test
    void hiddenLabIsClosedAndOthersStayOpen() throws Exception {
        change("/lab/change-status", "id", lab.getId(), "status", "HIDDEN")
                .andExpect(redirectedUrl("/course-content/labs?subjectId=" + subject.getId()));
        sync();

        details(student()).andExpect(content().string(not(containsString("Работа с сокетами"))));
        expectAccess(true, true, false);
        mockMvc.perform(get("/subjects/lab").param("id", lab.getId().toString()).with(teacher()))
                .andExpect(status().isOk());
    }

    @Test
    void hiddenMandatoryWorksDoNotBlockGrade() {
        assertThat(missingWorks()).containsExactly(lab.getTitle(), test.getTitle());

        sectionService.changeSectionStatus(section(2), ContentStatus.HIDDEN);
        sync();
        assertThat(missingWorks()).containsExactly(test.getTitle());

        sectionService.changeSectionStatus(section(1), ContentStatus.HIDDEN);
        sync();
        assertThat(missingWorks()).isEmpty();
    }

    @Test
    void hiddenSubjectClosesEverything() throws Exception {
        em.find(Subject.class, subject.getId()).setStatus(ContentStatus.HIDDEN);
        sync();

        details(student()).andExpect(status().isForbidden());
        expectAccess(false, false, false);
    }

    @Test
    void itemWithoutSectionIsClosed() throws Exception {
        sectionService.removeItem(CourseItemType.LAB, lab.getId());
        sync();

        expectAccess(true, true, false);
    }

    @Test
    void emptyLabCannotBePublished() throws Exception {
        LabWork empty = persist(LabWork.builder().title("Пустая").maxScore(10).subject(subject).build());
        sync();

        change("/lab/change-status", "id", empty.getId(), "status", "PUBLISHED")
                .andExpect(flash().attributeExists("errorMessage"));
        assertThat(em.find(LabWork.class, empty.getId()).getStatus()).isEqualTo(ContentStatus.HIDDEN);
    }

    @Test
    void labPageShowsTaskAndSubmission() throws Exception {
        mockMvc.perform(get("/subjects/lab").param("id", lab.getId().toString()).with(student()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Напишите сервер")))
                .andExpect(content().string(containsString("task.pdf")))
                .andExpect(content().string(containsString("Отправить решение")));

        submitLab().andExpect(redirectedUrl("/subjects/lab?id=" + lab.getId()));
        sync();
        details(student()).andExpect(jsonPath("$.sections[2].items[0].lab.state").value("ON_REVIEW"));

        mockMvc.perform(get("/subjects/lab").param("id", lab.getId().toString()).with(student()))
                .andExpect(content().string(containsString("Отправлено на проверку")))
                .andExpect(content().string(containsString("Пересдать работу")));
    }

    @Test
    void teacherCreatesRenamesAndMovesSections() throws Exception {
        change("/section/create", "subjectId", subject.getId(), "title", "  Экзамен ");
        sync();
        assertThat(sections()).extracting(CourseSectionDto::title)
                .containsExactly("Материалы", "Тестирование", "Практика", "Экзамен");

        change("/section/rename", "id", section(3), "title", "Зачёт");
        change("/section/move", "id", section(3), "up", "true");
        change("/section/move", "id", section(0), "up", "true");
        sync();

        assertThat(sections()).extracting(CourseSectionDto::title)
                .containsExactly("Материалы", "Тестирование", "Зачёт", "Практика");
    }

    @Test
    void badSectionTitlesAreRejected() throws Exception {
        change("/section/create", "subjectId", subject.getId(), "title", "  ").andExpect(flash().attributeExists("errorMessage"));
        change("/section/rename", "id", section(0), "title", "я".repeat(256)).andExpect(flash().attributeExists("errorMessage"));
        sync();

        assertThat(sections()).extracting(CourseSectionDto::title).containsExactly("Материалы", "Тестирование", "Практика");
    }

    @Test
    void onlyEmptySectionIsDeleted() throws Exception {
        change("/section/delete", "id", section(0)).andExpect(flash().attributeExists("errorMessage"));
        assertThat(sections()).hasSize(3);

        change("/section/item/change-section", "id", item(0, 0), "sectionId", section(2));
        sync();
        assertThat(titles(2)).containsExactly("Работа с сокетами", "Лекция о маршрутах");

        change("/section/delete", "id", section(0));
        sync();
        assertThat(sections()).extracting(CourseSectionDto::title).containsExactly("Тестирование", "Практика");
        assertThat(em.find(Lecture.class, lecture.getId())).isNotNull();
    }

    @Test
    void itemsAreReorderedInsideSection() throws Exception {
        createLab("Вторая");
        createLab("Третья");
        sync();

        change("/section/item/move", "id", item(2, 2), "sectionId", section(2), "up", "true");
        sync();
        assertThat(titles(2)).containsExactly("Работа с сокетами", "Третья", "Вторая");

        change("/section/item/move", "id", item(2, 2), "sectionId", section(2), "up", "false");
        sync();
        assertThat(titles(2)).containsExactly("Работа с сокетами", "Третья", "Вторая");
    }

    @Test
    void strangerCannotTouchSections() throws Exception {
        Long id = subject.getId();
        mockMvc.perform(get("/course-content/sections").param("subjectId", id.toString()).with(stranger()))
                .andExpect(status().isForbidden());
        for (var request : List.of(
                post("/course-content/section/create").param("subjectId", id.toString()).param("title", "Чужой"),
                post("/course-content/section/rename").param("id", section(0).toString()).param("title", "Чужой"),
                post("/course-content/section/change-status").param("id", section(0).toString()).param("status", "HIDDEN"),
                post("/course-content/section/move").param("id", section(0).toString()).param("up", "false"),
                post("/course-content/section/delete").param("id", section(0).toString()),
                post("/course-content/section/item/move").param("id", item(0, 0).toString())
                        .param("sectionId", section(0).toString()).param("up", "false"),
                post("/course-content/section/item/change-section").param("id", item(0, 0).toString())
                        .param("sectionId", section(1).toString()),
                post("/course-content/lab/change-status").param("id", lab.getId().toString()).param("status", "HIDDEN"))) {
            mockMvc.perform(request.with(csrf()).with(stranger())).andExpect(status().isForbidden());
        }
        sync();

        newItemsGoToDefaultSections();
        assertThat(em.find(LabWork.class, lab.getId()).getStatus()).isEqualTo(ContentStatus.PUBLISHED);
    }

    @Test
    void itemCannotLeaveItsSubject() {
        Subject other = persist(Subject.builder().title("Другой").status(ContentStatus.PUBLISHED).build());
        sectionService.createDefaultSections(other);
        Long foreign = sectionService.getSections(other, false).getFirst().id();
        sync();

        Long own = item(0, 0);
        assertThatThrownBy(() -> sectionService.moveItemToSection(own, foreign)).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> sectionService.placeItem(subject, foreign, CourseItemType.LAB, 1L))
                .isInstanceOf(NoSuchElementException.class);
        sync();

        assertThat(titles(0)).containsExactly("Лекция о маршрутах");
    }

    @Test
    void createdTestGoesToChosenSection() throws Exception {
        change("/test/create", "subjectId", subject.getId(), "sectionId", section(0), "title", "Входной")
                .andExpect(redirectedUrl("/course-content/sections?subjectId=" + subject.getId() + "#section-" + section(0)));
        sync();

        assertThat(titles(0)).containsExactly("Лекция о маршрутах", "Входной");
    }

    @Test
    void editorPageShowsItemsAndLinks() throws Exception {
        mockMvc.perform(get("/course-content/sections").param("subjectId", subject.getId().toString()).with(teacher()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/course-content/lecture/edit?id=" + lecture.getId())))
                .andExpect(content().string(containsString("/course-content/test/edit?id=" + test.getId())))
                .andExpect(content().string(containsString("/course-content/lab/edit?id=" + lab.getId())));
    }

    @Test
    void deletedItemLeavesSection() throws Exception {
        change("/lab/delete", "id", lab.getId(), "labId", lab.getId(), "subjectId", subject.getId());
        sync();

        assertThat(em.find(LabWork.class, lab.getId())).isNull();
        assertThat(titles(2)).isEmpty();
        assertThat(em.createQuery("from CourseItem where type = :type and itemId = :id", CourseItem.class)
                .setParameter("type", CourseItemType.LAB).setParameter("id", lab.getId()).getResultList()).isEmpty();
    }

    @Test
    void deletingSubjectDeletesItsSections() {
        Long section = section(0);

        adminSubjectService.deleteSubject(subject.getId());
        sync();

        assertThat(em.find(Subject.class, subject.getId())).isNull();
        assertThat(em.find(CourseSection.class, section)).isNull();
    }

    private void expectAccess(boolean lectureOpen, boolean testOpen, boolean labOpen) throws Exception {
        Long lectureFile = em.find(Lecture.class, lecture.getId()).getAttachments().getFirst().getId();
        Long labFile = em.find(LabWork.class, lab.getId()).getAttachments().getFirst().getId();
        em.clear();

        mockMvc.perform(get("/subjects/download-lecture").param("id", lecture.getId().toString())
                .param("fileId", lectureFile.toString()).with(student())).andExpect(status().is(lectureOpen ? 200 : 404));
        mockMvc.perform(get("/subjects/download-lab-attachment").param("id", lab.getId().toString())
                .param("fileId", labFile.toString()).with(student())).andExpect(status().is(labOpen ? 200 : 404));
        var labPage = mockMvc.perform(get("/subjects/lab").param("id", lab.getId().toString()).with(student()));
        if (labOpen) {
            labPage.andExpect(status().isOk());
        } else {
            labPage.andExpect(status().isForbidden());
            submitLab().andExpect(status().isForbidden());
            assertThat(em.createQuery("from LabSubmission", LabSubmission.class).getResultList()).isEmpty();
        }
        var testPage = mockMvc.perform(get("/subjects/start-test").param("testId", test.getId().toString()).with(student()));
        if (testOpen) {
            testPage.andExpect(status().isOk());
        } else {
            testPage.andExpect(status().isForbidden());
        }
    }

    private List<String> missingWorks() {
        return gradebookService.getStudentGrade(subject.getId(), STUDENT).missingWorks();
    }

    private ResultActions submitLab() throws Exception {
        return mockMvc.perform(multipart("/labs/submit")
                .file(new MockMultipartFile("files", "report.docx", "application/octet-stream", new byte[]{1}))
                .param("labId", lab.getId().toString()).with(csrf()).with(student()));
    }

    private ResultActions details(RequestPostProcessor user) throws Exception {
        return mockMvc.perform(get("/api/subjects/{id}", subject.getId()).with(user));
    }

    private ResultActions change(String path, Object... params) throws Exception {
        var request = post("/course-content" + path).with(csrf()).with(teacher());
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i].toString(), params[i + 1].toString());
        }
        ResultActions result = mockMvc.perform(request);
        em.flush();
        return result;
    }

    private LabWork createLab(String title) {
        LabWork created = LabWork.builder().title(title).description("Напишите сервер").maxScore(10)
                .status(ContentStatus.PUBLISHED).subject(subject).build();
        created.getAttachments().add(LabAttachment.builder()
                .filePath("a").originalFileName("task.pdf").labWork(created).build());
        persist(created);
        sectionService.placeItem(subject, null, CourseItemType.LAB, created.getId());
        return created;
    }

    private List<CourseSectionDto> sections() {
        return sectionService.getSections(em.find(Subject.class, subject.getId()), false);
    }

    private Long section(int index) {
        return sections().get(index).id();
    }

    private Long item(int section, int index) {
        return sections().get(section).items().get(index).id();
    }

    private List<String> titles(int section) {
        return sections().get(section).items().stream().map(CourseItemDto::title).toList();
    }

    private <T> T persist(T entity) {
        em.persist(entity);
        return entity;
    }

    private void sync() {
        em.flush();
        em.clear();
    }

    private static RequestPostProcessor student() {
        return user(STUDENT).authorities(new SimpleGrantedAuthority(Role.ROLE_STUDENT.name()));
    }

    private static RequestPostProcessor teacher() {
        return user(TEACHER).authorities(new SimpleGrantedAuthority(Role.ROLE_TEACHER.name()));
    }

    private static RequestPostProcessor stranger() {
        return user(STRANGER).authorities(new SimpleGrantedAuthority(Role.ROLE_TEACHER.name()));
    }
}
