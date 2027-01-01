package com.project.controllers.api;

import com.project.models.Group;
import com.project.models.Subject;
import com.project.models.SubjectGrade;
import com.project.models.User;
import com.project.models.enums.AssessmentType;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.Role;
import jakarta.persistence.EntityManager;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Отчёты деканата: кто их получает, кто в них попадает и какие оценки учитываются.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ReportApiTest {

    private static final String STUDENTS = "/api/reports/students";
    private static final String TEACHERS = "/api/reports/teachers";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    private Group group;
    private User student;
    private User classmate;
    private User outsider;
    private User teacher;

    @BeforeEach
    void createGrades() {
        group = persist(Group.builder().groupName("ОТЧЁТ-1").build());
        student = createUser("reports-student@test.com", "Яковлев Ян", Role.ROLE_STUDENT, group);
        classmate = createUser("reports-classmate@test.com", "Антонов Антон", Role.ROLE_STUDENT, group);
        outsider = createUser("reports-outsider@test.com", "Борисов Борис", Role.ROLE_STUDENT, null);
        teacher = createUser("reports-teacher@test.com", "Учитель", Role.ROLE_TEACHER, null);
        createUser("reports-colleague@test.com", "Коллега", Role.ROLE_TEACHER, null);
        // Исправленный балл важнее рассчитанного, неутверждённая оценка не учитывается.
        grade("Сети", student, 70, null, true);
        grade("Базы данных", student, 40, 85.5f, true);
        grade("Алгоритмы", student, 100, null, false);
        em.flush();
        em.clear();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "DEANERY"})
    void optionsListGroupsStudentsAndTeachers(String role) throws Exception {
        perform(get("/api/reports/options"), role)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groups[?(@.id == " + group.getId() + ")].name", hasItem("ОТЧЁТ-1")))
                .andExpect(jsonPath("$.students[?(@.id == '" + student.getId() + "')].group", hasItem("ОТЧЁТ-1")))
                .andExpect(jsonPath("$.students[?(@.id == '" + outsider.getId() + "')].name", hasItem("Борисов Борис")))
                .andExpect(jsonPath("$.students[?(@.id == '" + teacher.getId() + "')]").isEmpty())
                .andExpect(jsonPath("$.teachers[?(@.id == '" + teacher.getId() + "')].email",
                        hasItem("reports-teacher@test.com")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"STUDENT", "TEACHER"})
    void othersAreDenied(String role) throws Exception {
        perform(get("/api/reports/options"), role).andExpect(status().isForbidden());
        perform(report(STUDENTS, "{}"), role).andExpect(status().isForbidden());
        perform(report(TEACHERS, "{}"), role).andExpect(status().isForbidden());
    }

    @Test
    void groupReportAveragesSignedGrades() throws Exception {
        ResultActions result = perform(report(STUDENTS, "{\"groupId\": " + group.getId() + "}"), "DEANERY")
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("spreadsheetml.sheet")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString(".xlsx")));

        assertThat(rows(result)).containsExactly(
                List.of("ФИО Студента", "Email", "Группа", "Утвержденных оценок", "Средний балл"),
                List.of("Антонов Антон", "reports-classmate@test.com", "ОТЧЁТ-1", "0", "0"),
                List.of("Яковлев Ян", "reports-student@test.com", "ОТЧЁТ-1", "2", number(77.75)));
    }

    @Test
    void selectedStudentsAndTeachersOnly() throws Exception {
        String students = "{\"studentIds\": [\"" + student.getId() + "\", \"" + outsider.getId() + "\"]}";
        assertThat(names(perform(report(STUDENTS, students), "DEANERY"))).containsExactly("Борисов Борис", "Яковлев Ян");

        ResultActions activity = perform(report(TEACHERS, "{\"teacherIds\": [\"" + teacher.getId() + "\"]}"), "DEANERY");
        assertThat(rows(activity)).containsExactly(
                List.of("ФИО Преподавателя", "Email", "Кол-во предметов", "Утверждено ведомостей"),
                List.of("Учитель", "reports-teacher@test.com", "3", "2"));
    }

    @Test
    void withoutSelectionEveryoneIsIncluded() throws Exception {
        assertThat(names(perform(report(STUDENTS, "{}"), "ADMIN")))
                .contains("Антонов Антон", "Борисов Борис", "Яковлев Ян").doesNotContain("Учитель");
        assertThat(names(perform(report(TEACHERS, "{}"), "ADMIN")))
                .contains("Коллега", "Учитель").doesNotContain("Яковлев Ян");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            STUDENTS + "|{\"studentIds\": []}",
            STUDENTS + "|{\"groupId\": 1, \"studentIds\": [\"1\"]}",
            TEACHERS + "|{\"teacherIds\": []}"})
    void unclearSelectionIsRejected(String url, String body) throws Exception {
        perform(report(url, body), "DEANERY").andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").isNotEmpty());
    }

    @Test
    void missingGroupIsNotFound() throws Exception {
        perform(report(STUDENTS, "{\"groupId\": 999999}"), "DEANERY").andExpect(status().isNotFound());
    }

    @Test
    void webPageStillDownloadsReport() throws Exception {
        ResultActions result = perform(post("/reports/export/students")
                .param("exportType", "SELECTED").param("studentIds", classmate.getId()), "DEANERY")
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("filename*=UTF-8''")));

        assertThat(names(result)).containsExactly("Антонов Антон");
    }

    private MockHttpServletRequestBuilder report(String url, String body) {
        return post(url).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private ResultActions perform(MockHttpServletRequestBuilder request, String role) throws Exception {
        return mockMvc.perform(request.with(csrf()).with(user("reports").roles(role)));
    }

    private static List<String> names(ResultActions result) throws IOException {
        return rows(result).stream().skip(1).map(List::getFirst).toList();
    }

    private static List<List<String>> rows(ResultActions result) throws IOException {
        byte[] file = result.andReturn().getResponse().getContentAsByteArray();
        DataFormatter text = new DataFormatter();
        List<List<String>> rows = new ArrayList<>();
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(file))) {
            for (Row row : workbook.getSheetAt(0)) {
                rows.add(IntStream.range(0, row.getLastCellNum())
                        .mapToObj(column -> text.formatCellValue(row.getCell(column))).toList());
            }
        }
        return rows;
    }

    /**
     * Разделитель дробной части зависит от языка системы.
     */
    private static String number(double value) {
        return String.format("%.2f", value);
    }

    private void grade(String title, User owner, float calculated, Float manual, boolean signed) {
        Subject subject = persist(Subject.builder().title(title).status(ContentStatus.PUBLISHED)
                .assessmentType(AssessmentType.EXAM).teachers(Set.of(teacher)).enrolledGroups(Set.of(group)).build());
        persist(SubjectGrade.builder().subject(subject).student(owner).calculatedScore(calculated).manualScore(manual)
                .isSigned(signed).signedByTeacher(signed ? teacher : null).build());
    }

    private User createUser(String email, String name, Role role, Group group) {
        return persist(User.builder().email(email).password("-").fullName(name).role(role).group(group).build());
    }

    private <T> T persist(T entity) {
        em.persist(entity);
        return entity;
    }
}
