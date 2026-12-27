package com.project.services.gradebook;

import com.project.dto.subjects.AdjustGradeDto;
import com.project.dto.subjects.GradebookRowDto;
import com.project.dto.subjects.StudentGradeDto;
import com.project.models.Group;
import com.project.models.LabSubmission;
import com.project.models.LabWork;
import com.project.models.Subject;
import com.project.models.SubjectGrade;
import com.project.models.TestAttempt;
import com.project.models.User;
import com.project.models.enums.AssessmentType;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.CourseItemType;
import com.project.models.enums.Role;
import com.project.services.coursecontent.CourseSectionService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Итоговая оценка одинакова в ведомости и на странице студента, а после утверждения не меняется.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FinalGradeTest {

    private static final String TEACHER = "final-teacher@test.com";
    private static final String STUDENT = "final-student@test.com";

    @Autowired
    private GradebookService gradebookService;

    @Autowired
    private CourseSectionService sectionService;

    @Autowired
    private EntityManager em;

    private User student;
    private User classmate;
    private Subject subject;
    private LabWork required;

    @BeforeEach
    void createCourse() {
        Group group = persist(Group.builder().groupName("FINAL-1").build());
        student = createUser(STUDENT, Role.ROLE_STUDENT, group);
        classmate = createUser("final-classmate@test.com", Role.ROLE_STUDENT, group);
        User teacher = createUser(TEACHER, Role.ROLE_TEACHER, null);
        subject = persist(Subject.builder().title("Сети").status(ContentStatus.PUBLISHED)
                .assessmentType(AssessmentType.EXAM).enrolledGroups(Set.of(group)).teachers(Set.of(teacher)).build());
        sectionService.createDefaultSections(subject);
        required = createLab("ЛР 1", true, ContentStatus.PUBLISHED);
        sync();
    }

    @Test
    void scoreIsSumOfLabsAndBestAttempts() {
        submit(required, student, 30f);
        submit(createLab("ЛР 2", false, ContentStatus.PUBLISHED), student, null);
        com.project.models.Test test = createTest();
        attempt(test, student, 20f, true);
        attempt(test, student, 35f, true);
        attempt(test, student, 50f, false);
        attempt(createTest(), student, 5.5f, true);
        attempt(test, classmate, 45f, true);
        sync();

        assertThat(studentGrade()).isEqualTo(new StudentGradeDto(70.5f, List.of(), null));
        assertThat(row(student)).returns(70.5f, GradebookRowDto::getCalculatedScore)
                .returns("3 (Удовл.)", GradebookRowDto::getFinalGradeText).returns(true, GradebookRowDto::isPassing);
        assertThat(row(classmate)).returns(45f, GradebookRowDto::getCalculatedScore)
                .returns(List.of("ЛР 1"), GradebookRowDto::getMissingWorks).returns(false, GradebookRowDto::isPassing);
    }

    @Test
    void scoreIsLimitedToMaximum() {
        submit(required, student, 90f);
        submit(createLab("Дополнительная", false, ContentStatus.PUBLISHED), student, 40f);
        sync();

        assertThat(studentGrade().score()).isEqualTo(100f);
        assertThat(row(student).getCalculatedScore()).isEqualTo(100f);
    }

    @Test
    void gradeIsNotSignedWithoutRequiredLab() {
        createLab("Скрытая", true, ContentStatus.HIDDEN);
        submit(required, student, null);
        attempt(createTest(), student, 95f, true);
        sync();

        assertThat(studentGrade()).isEqualTo(new StudentGradeDto(95f, List.of("ЛР 1"), null));
        assertThat(row(student).getMissingWorks()).containsExactly("ЛР 1");
        assertThatThrownBy(this::sign).isInstanceOf(IllegalStateException.class).hasMessageContaining("(ЛР 1)");

        em.find(LabWork.class, required.getId()).setIsMandatory(false);
        sync();
        sign();
        assertThat(studentGrade().finalGrade()).isEqualTo("5 (Отлично)");
    }

    @Test
    void gradeIsNotSignedWithoutRequiredTest() {
        submit(required, student, 95f);
        createTest("Скрытый", true, ContentStatus.HIDDEN);
        createTest("Дополнительный", false, ContentStatus.PUBLISHED);
        com.project.models.Test test = createTest("Итоговый", true, ContentStatus.PUBLISHED);
        attempt(test, student, 5f, false);
        sync();

        assertThat(studentGrade().missingWorks()).containsExactly("Итоговый");
        assertThat(row(classmate).getMissingWorks()).containsExactly("ЛР 1", "Итоговый");
        assertThatThrownBy(this::sign).isInstanceOf(IllegalStateException.class).hasMessageContaining("(Итоговый)");

        attempt(test, student, 0f, true);
        sync();
        sign();
        assertThat(studentGrade()).isEqualTo(new StudentGradeDto(95f, List.of(), "5 (Отлично)"));
    }

    @Test
    void hiddenSubjectStillRequiresLabs() {
        attempt(createTest(), student, 95f, true);
        em.find(Subject.class, subject.getId()).setStatus(ContentStatus.HIDDEN);
        sync();

        assertThatThrownBy(this::sign).hasMessageContaining("(ЛР 1)");
    }

    @Test
    void manualScoreDoesNotRequireLabs() {
        AdjustGradeDto dto = new AdjustGradeDto();
        dto.setSubjectId(subject.getId());
        dto.setStudentId(student.getId());
        dto.setManualScore(80f);
        dto.setTeacherComment("Победа в олимпиаде");
        gradebookService.adjustGrade(dto, TEACHER);
        sync();

        assertThat(row(student).getMissingWorks()).isEmpty();
        sign();
        assertThat(studentGrade()).isEqualTo(new StudentGradeDto(80f, List.of(), "4 (Хорошо)"));
    }

    @Test
    void signedGradeUsesCurrentScoreAndThenStaysTheSame() {
        persist(SubjectGrade.builder().subject(subject).student(student).calculatedScore(10f).build());
        LabSubmission submission = submit(required, student, 95f);
        sync();
        sign();

        em.find(LabSubmission.class, submission.getId()).getVersions().getLast().setScore(1f);
        sync();

        assertThat(studentGrade()).isEqualTo(new StudentGradeDto(95f, List.of(), "5 (Отлично)"));
        assertThat(row(student)).returns(95f, GradebookRowDto::getCalculatedScore)
                .returns("5 (Отлично)", GradebookRowDto::getFinalGradeText);
        assertThatThrownBy(this::sign).hasMessage("Оценка уже утверждена.");
    }

    @Test
    void lastGradedVersionCounts() {
        LabSubmission submission = submit(required, student, 90f);
        submission.addVersion(LocalDateTime.now(), false).setScore(60f);
        submission.addVersion(LocalDateTime.now(), false);
        sync();

        assertThat(studentGrade()).isEqualTo(new StudentGradeDto(60f, List.of(), null));
    }

    private void sign() {
        gradebookService.signGrade(subject.getId(), student.getId(), TEACHER);
        sync();
    }

    private StudentGradeDto studentGrade() {
        return gradebookService.getStudentGrade(subject.getId(), STUDENT);
    }

    private GradebookRowDto row(User user) {
        return gradebookService.getGradebookRows(subject.getId()).stream()
                .filter(row -> row.getStudentId().equals(user.getId())).findFirst().orElseThrow();
    }

    private LabWork createLab(String title, boolean mandatory, ContentStatus status) {
        LabWork lab = persist(LabWork.builder().title(title).maxScore(100).isMandatory(mandatory).status(status)
                .subject(subject).build());
        sectionService.placeItem(subject, null, CourseItemType.LAB, lab.getId());
        return lab;
    }

    private com.project.models.Test createTest() {
        return createTest("Тест", false, ContentStatus.PUBLISHED);
    }

    private com.project.models.Test createTest(String title, boolean mandatory, ContentStatus status) {
        com.project.models.Test test = persist(com.project.models.Test.builder().title(title).isMandatory(mandatory)
                .status(status).subject(subject).build());
        sectionService.placeItem(subject, null, CourseItemType.TEST, test.getId());
        return test;
    }

    private LabSubmission submit(LabWork lab, User author, Float score) {
        LabSubmission submission = LabSubmission.builder().labWork(lab).student(author).build();
        submission.addVersion(LocalDateTime.now(), false).setScore(score);
        return persist(submission);
    }

    private void attempt(com.project.models.Test test, User author, float score, boolean completed) {
        persist(TestAttempt.builder().test(test).student(author).score(score).isCompleted(completed)
                .startTime(LocalDateTime.now()).build());
    }

    private User createUser(String email, Role role, Group group) {
        return persist(User.builder().email(email).password("-").fullName(email).role(role).group(group).build());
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
