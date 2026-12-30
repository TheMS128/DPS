package com.project.controllers.labs;

import com.project.models.Group;
import com.project.models.LabRequirement;
import com.project.models.LabSubmissionVersion;
import com.project.models.LabWork;
import com.project.models.Subject;
import com.project.models.User;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.CourseItemType;
import com.project.models.enums.DraftDecision;
import com.project.models.enums.Role;
import com.project.review.ReviewDraft;
import com.project.review.ReviewDraft.RequirementCheck;
import com.project.review.ReviewDraft.Status;
import com.project.review.ReviewTask;
import com.project.services.coursecontent.CourseSectionService;
import com.project.services.lab.LabService;
import com.project.storage.FileStorage;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Черновики проверки: когда ставятся задания сервису ai-review и что преподаватель делает с результатом.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LabReviewTest {

    private static final String STUDENT = "review-student@test.com";
    private static final String TEACHER = "review-teacher@test.com";
    private static final String COMMENT = "Поиск работает.\\n— Не выполнено: Есть тесты. Тестов нет";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private JsonMapper json;

    @Autowired
    private CourseSectionService sectionService;

    @Autowired
    private LabService labService;

    @MockitoBean
    private FileStorage fileStorage;

    private LabWork lab;

    @BeforeEach
    void createLab() {
        when(fileStorage.store(anyString(), anyString(), any(), anyLong())).thenAnswer(call -> "key-" + call.getArgument(1));
        Group group = persist(Group.builder().groupName("REVIEW-1").build());
        persist(User.builder().email(STUDENT).password("-").fullName("Студент Фамилия").role(Role.ROLE_STUDENT).group(group).build());
        User teacher = persist(User.builder().email(TEACHER).password("-").fullName("Преподаватель").role(Role.ROLE_TEACHER).build());
        Subject subject = persist(Subject.builder().title("Алгоритмы").status(ContentStatus.PUBLISHED)
                .enrolledGroups(Set.of(group)).teachers(Set.of(teacher)).build());
        lab = persist(LabWork.builder().title("Поиск").description("Напишите поиск").maxScore(10).allowChangesAfterGrading(true)
                .status(ContentStatus.PUBLISHED).subject(subject)
                .requirements(List.of(new LabRequirement("Поиск работает", 3), new LabRequirement("Есть тесты", 1))).build());
        sectionService.placeItem(subject, null, CourseItemType.LAB, lab.getId());
        sync();
    }

    @Test
    void submissionAsksForDraftWithoutStudentName() throws Exception {
        submit("first.docx");

        Map<String, Object> job = jobs().getFirst();
        assertThat(job).containsEntry("status", "PENDING");
        assertThat(job.get("payload").toString()).doesNotContain("Фамилия", STUDENT);
        assertThat(json.readValue(job.get("payload").toString(), ReviewTask.class)).isEqualTo(new ReviewTask("Поиск", "Напишите поиск",
                List.of(new ReviewTask.Requirement("R1", "Поиск работает", 3), new ReviewTask.Requirement("R2", "Есть тесты", 1)),
                List.of(new ReviewTask.TaskFile("key-first.docx", "first.docx"))));
        page().andExpect(jsonPath("$.submissions[0].draft.status").value("WAITING"));
    }

    @Test
    void newVersionReplacesWaitingJob() throws Exception {
        submit("first.docx");
        submit("second.docx");

        assertThat(jobs()).singleElement().satisfies(job -> assertThat(job.get("payload").toString()).contains("second.docx"));
    }

    @Test
    void labWithoutRequirementsHasNoDrafts() throws Exception {
        submit("first.docx");

        saveRequirements("").andExpect(status().isOk()).andExpect(jsonPath("$.submissions[0].draft").isEmpty());
        submit("second.docx");

        assertThat(jobs()).isEmpty();
    }

    @Test
    void changedRequirementsReplaceDraftsOfUngradedWorks() throws Exception {
        submit("first.docx");
        finishDraft(0.75);
        saveRequirements("{\"text\":\"Поиск работает\",\"weight\":3},{\"text\":\"Есть тесты\",\"weight\":1}")
                .andExpect(jsonPath("$.submissions[0].draft.status").value("READY"));

        saveRequirements("{\"text\":\" Только поиск \",\"weight\":2}")
                .andExpect(jsonPath("$.requirements[0].text").value("Только поиск"))
                .andExpect(jsonPath("$.submissions[0].draft.status").value("WAITING"));

        finishDraft(1.0);
        grade("10", "Да", true);
        saveRequirements("{\"text\":\"Другое\",\"weight\":2}")
                .andExpect(jsonPath("$.submissions[0].draft.status").value("READY"));
    }

    @Test
    void wrongRequirementsAreRejected() throws Exception {
        for (String wrong : List.of("{\"text\":\" \",\"weight\":1}", "{\"text\":\"А\",\"weight\":4}", "null",
                "{\"text\":\"" + "а".repeat(1001) + "\",\"weight\":1}")) {
            saveRequirements(wrong).andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").isNotEmpty());
        }
        assertThat(em.find(LabWork.class, lab.getId()).getRequirements()).hasSize(2);
    }

    @Test
    void acceptedAndEditedDraftsAreDistinguished() throws Exception {
        submit("first.docx");
        finishDraft(0.75);
        page().andExpect(jsonPath("$.submissions[0].draft.score").value(8))
                .andExpect(jsonPath("$.submissions[0].draft.comment").value(COMMENT.replace("\\n", "\n")))
                .andExpect(jsonPath("$.submissions[0].draft.decision").isEmpty());

        grade("8", COMMENT, true).andExpect(jsonPath("$.submissions[0].draft.decision").value("ACCEPTED"));
        grade("6", COMMENT, false).andExpect(jsonPath("$.submissions[0].draft.decision").value("EDITED"));

        LabSubmissionVersion version = version();
        assertThat(version.getScore()).isEqualTo(6f);
        assertThat(version.getDraftScore()).isEqualTo(8f);
    }

    @Test
    void ownGradeDoesNotCountAsDraftUse() throws Exception {
        submit("first.docx");
        finishDraft(0.75);

        grade("8", COMMENT, false).andExpect(jsonPath("$.submissions[0].draft.decision").isEmpty());
    }

    @Test
    void rejectedDraftStaysRejected() throws Exception {
        submit("first.docx");
        reject().andExpect(status().isConflict());
        finishDraft(0.75);

        reject().andExpect(status().isOk()).andExpect(jsonPath("$.submissions[0].draft.decision").value("REJECTED"));
        assertThat(version().getScore()).as("Отказ от черновика не ставит оценку").isNull();
        grade("9", "Хорошо", false).andExpect(jsonPath("$.submissions[0].draft.decision").value("REJECTED"));

        assertThat(version().getDraftDecision()).isEqualTo(DraftDecision.REJECTED);
    }

    @Test
    void draftIsPreparedAgainOnRequest() throws Exception {
        submit("first.docx");
        prepareAgain().andExpect(status().isConflict());
        jdbc.sql("UPDATE queue.review_job SET status = 'DEAD', last_error = 'Нечего читать'").update();
        page().andExpect(jsonPath("$.submissions[0].draft.status").value("FAILED"))
                .andExpect(jsonPath("$.submissions[0].draft.problem").value("Нечего читать"));

        prepareAgain().andExpect(status().isOk()).andExpect(jsonPath("$.submissions[0].draft.status").value("WAITING"));

        grade("9", "Хорошо", false);
        prepareAgain().andExpect(status().isConflict());
    }

    @Test
    void studentNeverSeesDraft() throws Exception {
        submit("first.docx");
        finishDraft(0.75);

        perform(get("/api/labs/{id}", lab.getId()), STUDENT).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Есть тесты")))).andExpect(content().string(not(containsString("draft"))));
        perform(get("/api/labs/{id}/review", lab.getId()), STUDENT).andExpect(status().isForbidden());
        perform(put("/api/lab-versions/{id}/grade", version().getId()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"score\":10,\"comment\":null,\"fromDraft\":false}"), STUDENT).andExpect(status().isForbidden());
    }

    @Test
    void draftIsDeletedWithLab() throws Exception {
        submit("first.docx");
        finishDraft(0.75);

        labService.deleteLabWork(lab.getId());
        sync();

        assertThat(jobs()).isEmpty();
        assertThat(jdbc.sql("SELECT count(*) FROM queue.review_result").query(Long.class).single()).isZero();
    }

    /** Делает то же, что сервис ai-review: записывает результат и закрывает задание. */
    private void finishDraft(double share) {
        ReviewDraft draft = new ReviewDraft(share, "Поиск работает.",
                List.of(new RequirementCheck("R1", "Поиск работает", 3, Status.MET, "while", ""),
                        new RequirementCheck("R2", "Есть тесты", 1, Status.NOT_MET, "", "Тестов нет")),
                List.of(), List.of(), List.of("Почему lo < hi?"), List.of(new ReviewDraft.Alert("Лесть", "вы лучший")), List.of(),
                new ReviewDraft.Origin("m", "d", "1", 1, 1, 1));
        jdbc.sql("INSERT INTO queue.review_result (job_id, result) SELECT id, CAST(:result AS jsonb) FROM queue.review_job")
                .param("result", json.writeValueAsString(draft)).update();
        jdbc.sql("UPDATE queue.review_job SET status = 'DONE'").update();
    }

    private List<Map<String, Object>> jobs() {
        return jdbc.sql("SELECT status, CAST(payload AS text) AS payload FROM queue.review_job").query().listOfRows();
    }

    private LabSubmissionVersion version() {
        return em.createQuery("from LabSubmissionVersion order by number desc", LabSubmissionVersion.class)
                .setMaxResults(1).getSingleResult();
    }

    private void submit(String file) throws Exception {
        perform(multipart("/api/labs/{id}/submissions", lab.getId())
                .file(new MockMultipartFile("files", file, "application/octet-stream", new byte[]{1})), STUDENT)
                .andExpect(status().isOk());
    }

    private ResultActions page() throws Exception {
        return perform(get("/api/labs/{id}/review", lab.getId()), TEACHER).andExpect(status().isOk());
    }

    private ResultActions saveRequirements(String requirements) throws Exception {
        return perform(put("/api/labs/{id}/requirements", lab.getId()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"requirements\":[" + requirements + "]}"), TEACHER);
    }

    private ResultActions grade(String score, String comment, boolean fromDraft) throws Exception {
        return perform(put("/api/lab-versions/{id}/grade", version().getId()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"score\":" + score + ",\"comment\":\"" + comment + "\",\"fromDraft\":" + fromDraft + "}"), TEACHER)
                .andExpect(status().isOk());
    }

    private ResultActions reject() throws Exception {
        return perform(post("/api/lab-versions/{id}/draft/rejection", version().getId()), TEACHER);
    }

    private ResultActions prepareAgain() throws Exception {
        return perform(post("/api/lab-versions/{id}/draft", version().getId()), TEACHER);
    }

    private ResultActions perform(AbstractMockHttpServletRequestBuilder<?> request, String email) throws Exception {
        Role role = email.equals(STUDENT) ? Role.ROLE_STUDENT : Role.ROLE_TEACHER;
        sync();
        ResultActions result = mockMvc.perform(
                request.with(csrf()).with(user(email).authorities(new SimpleGrantedAuthority(role.name()))));
        sync();
        return result;
    }

    private <T> T persist(T entity) {
        em.persist(entity);
        return entity;
    }

    private void sync() {
        em.flush();
        em.clear();
    }
}
