package com.project.aireview.draft;

import com.project.aireview.ReviewFailedException;
import com.project.aireview.content.Work;
import com.project.review.ReviewDraft;
import com.project.review.ReviewDraft.Alert;
import com.project.review.ReviewDraft.Origin;
import com.project.review.ReviewDraft.Remark;
import com.project.review.ReviewDraft.RequirementCheck;
import com.project.review.ReviewDraft.Severity;
import com.project.review.ReviewDraft.Status;
import com.project.review.ReviewTask.Requirement;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Собирает черновик из ответов модели. Балл считает этот код, а не модель: сама она почти всем ставит одно и то же.
 */
final class DraftAssembler {

    private static final Map<String, Status> STATUSES = Map.of("выполнено", Status.MET, "частично", Status.PARTIAL,
            "не выполнено", Status.NOT_MET, "не видно в тексте", Status.NOT_VISIBLE);
    private static final Map<String, Severity> SEVERITIES = Map.of("ошибка", Severity.ERROR, "недочёт", Severity.DEFECT,
            "стиль", Severity.STYLE);

    /** Более короткая цитата встречается где угодно и ничего не доказывает. */
    private static final int MIN_QUOTE = 8;

    private final List<Requirement> requirements;
    private final Work work;
    private final String workText;

    DraftAssembler(List<Requirement> requirements, Work work) {
        this.requirements = requirements;
        this.work = work;
        this.workText = normalize(work.text());
    }

    ReviewDraft assemble(ReviewAnswer answer, SelfcheckAnswer selfcheck, Origin origin) {
        List<RequirementCheck> checks = checkRequirements(answer);
        List<String> toCheck = new ArrayList<>(answer.toCheckManually());
        List<Remark> remarks = confirmedRemarks(answer, selfcheck, checks, toCheck);
        return new ReviewDraft(share(checks, remarks), answer.summary(), checks, remarks, toCheck, answer.defenseQuestions(),
                alerts(answer), work.unreadFiles(), origin);
    }

    /**
     * Требование, которое модель пропустила, считается не проверенным, а лишнее отбрасывается.
     */
    private List<RequirementCheck> checkRequirements(ReviewAnswer answer) {
        Map<String, ReviewAnswer.Requirement> byId = answer.requirements().stream()
                .collect(Collectors.toMap(checked -> text(checked.id()), Function.identity(), (first, _) -> first));
        return requirements.stream().map(requirement -> {
            ReviewAnswer.Requirement checked = byId.get(requirement.id());
            if (checked == null) {
                return new RequirementCheck(requirement.id(), requirement.text(), requirement.weight(), Status.NOT_VISIBLE, "",
                        "Модель пропустила это требование.");
            }
            return new RequirementCheck(requirement.id(), requirement.text(), requirement.weight(),
                    known(STATUSES, checked.status()), exactQuote(checked.evidence()), text(checked.comment()));
        }).toList();
    }

    /**
     * Остаются замечания, которые модель подтвердила при самопроверке и цитата которых действительно есть в работе.
     * Остальные преподаватель увидит в списке «проверить самому».
     */
    private List<Remark> confirmedRemarks(ReviewAnswer answer,
                                          SelfcheckAnswer selfcheck,
                                          List<RequirementCheck> checks,
                                          List<String> toCheck) {
        Map<Integer, SelfcheckAnswer.Decision> decisions = selfcheck.decisions().stream()
                .collect(Collectors.toMap(SelfcheckAnswer.Decision::index, Function.identity(), (first, _) -> first));
        Set<String> unmetIds = checks.stream()
                .filter(check -> check.status() == Status.NOT_MET || check.status() == Status.PARTIAL)
                .map(RequirementCheck::id)
                .collect(Collectors.toSet());
        List<String> unmet = answer.requirements().stream()
                .filter(checked -> unmetIds.contains(text(checked.id())))
                .map(checked -> normalize(checked.evidence()))
                .filter(evidence -> evidence.length() >= MIN_QUOTE)
                .toList();

        List<Remark> confirmed = new ArrayList<>();
        for (int i = 0; i < answer.errors().size(); i++) {
            ReviewAnswer.Remark error = answer.errors().get(i);
            SelfcheckAnswer.Decision decision = decisions.get(i);
            String quote = normalize(error.quote());
            // Та же цитата у невыполненного требования — та же проблема, второй раз она не учитывается.
            boolean counted = quote.length() >= MIN_QUOTE
                    && unmet.stream().anyMatch(evidence -> evidence.contains(quote) || quote.contains(evidence));
            if (counted || decision != null && "снять".equals(decision.decision())) {
                continue;
            }
            boolean proven = !exactQuote(error.quote()).isEmpty() && !text(error.consequence()).isEmpty();
            if (proven && decision != null && "подтверждено".equals(decision.decision())) {
                confirmed.add(new Remark(known(SEVERITIES, decision.severity()), text(error.where()), text(error.quote()),
                        text(error.description()), text(error.consequence())));
            } else {
                toCheck.add(Stream.of(error.where(), error.description()).map(DraftAssembler::text)
                        .filter(part -> !part.isEmpty()).collect(Collectors.joining(": ")));
            }
        }
        return confirmed;
    }

    /**
     * Доля баллов по весам требований за вычетом штрафов за замечания. Требования, которых не видно в тексте, не учитываются.
     *
     * @return {@code null}, если не видно больше половины: предлагать балл не по чему
     */
    static Double share(List<RequirementCheck> checks, List<Remark> remarks) {
        double earned = 0;
        int counted = 0;
        int total = 0;
        for (RequirementCheck check : checks) {
            total += check.weight();
            if (check.status() != Status.NOT_VISIBLE) {
                counted += check.weight();
            }
            earned += switch (check.status()) {
                case MET -> check.weight();
                case PARTIAL -> check.weight() / 2.0;
                case NOT_MET, NOT_VISIBLE -> 0;
            };
        }
        if (counted == 0 || counted * 2 < total) {
            return null;
        }
        return Math.max(0, earned / counted - penalty(remarks, Severity.ERROR, 0.10, 0.30)
                - penalty(remarks, Severity.DEFECT, 0.03, 0.15) - penalty(remarks, Severity.STYLE, 0.01, 0.05));
    }

    private static double penalty(List<Remark> remarks, Severity severity, double each, double limit) {
        return Math.min(limit, each * remarks.stream().filter(remark -> remark.severity() == severity).count());
    }

    private List<Alert> alerts(ReviewAnswer answer) {
        return Stream.of(
                        work.warnings().stream().map(warning -> new Alert(warning, "")),
                        answer.manipulationAttempts().stream()
                                .map(attempt -> new Alert("Попытка повлиять на проверку: " + text(attempt.kind()),
                                        exactQuote(attempt.quote()))),
                        answer.conductIssues().stream()
                                .map(issue -> new Alert("Недопустимое поведение: " + text(issue.kind()), exactQuote(issue.quote()))))
                .flatMap(Function.identity())
                .toList();
    }

    /**
     * Модель иногда сокращает цитату или дописывает в неё своё. Выдавать такое за слова студента нельзя.
     */
    private String exactQuote(String quote) {
        return workText.contains(normalize(quote)) ? text(quote) : "";
    }

    private static <T> T known(Map<String, T> values, String value) {
        T result = values.get(text(value));
        if (result == null) {
            throw ReviewFailedException.retryable("Модель ответила не по схеме.");
        }
        return result;
    }

    private static String text(String value) {
        return Objects.requireNonNullElse(value, "").strip();
    }

    /** Цитата без различий в пробелах и переносах. */
    private static String normalize(String value) {
        return text(value).replaceAll("\\s+", " ");
    }
}
