package com.project.services.lab;

import com.project.dto.api.DraftDto;
import com.project.models.LabRequirement;
import com.project.models.LabSubmissionVersion;
import com.project.models.LabWork;
import com.project.models.enums.DraftDecision;
import com.project.repositories.ReviewQueueRepository;
import com.project.repositories.ReviewQueueRepository.ReviewJob;
import com.project.review.ReviewDraft;
import com.project.review.ReviewDraft.Remark;
import com.project.review.ReviewDraft.RequirementCheck;
import com.project.review.ReviewDraft.Status;
import com.project.review.ReviewTask;
import com.project.review.ReviewTask.Requirement;
import com.project.review.ReviewTask.TaskFile;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Черновики проверки, которые готовит сервис {@code ai-review}. Оценку всегда ставит преподаватель.
 */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class ReviewDraftService {

    private final ReviewQueueRepository queue;

    /**
     * Просит подготовить черновик, если у работы заданы требования. Версия должна уже быть записана в базу.
     */
    public void enqueue(LabSubmissionVersion version) {
        LabWork lab = version.getSubmission().getLabWork();
        if (lab.getRequirements().isEmpty()) {
            return;
        }
        queue.deleteUnfinishedBefore(version.getSubmission().getId(), version.getNumber());
        if (queue.enqueue(version.getId(), task(lab, version))) {
            forgetDecision(version);
        }
    }

    /**
     * Готовит черновик заново, даже если такой уже был.
     *
     * @throws IllegalStateException если версия оценена, заменена новой или черновик ещё готовится; сообщение можно показать.
     */
    public void prepareAgain(LabSubmissionVersion version) {
        if (version.getScore() != null || !version.equals(version.getSubmission().getVersions().getLast())) {
            throw new IllegalStateException("Черновик готовится только для последней версии без оценки.");
        }
        DraftDto draft = find(List.of(version)).get(version.getId());
        if (draft != null && draft.status() == DraftDto.Status.WAITING) {
            throw new IllegalStateException("Черновик уже готовится.");
        }
        queue.delete(version.getId());
        enqueue(version);
    }

    /**
     * Удаляет черновик версии, например когда требования убрали.
     */
    public void discard(LabSubmissionVersion version) {
        queue.delete(version.getId());
        forgetDecision(version);
    }

    /**
     * Отмечает, что преподаватель отклонил черновик.
     *
     * @throws IllegalStateException если черновика нет или версия уже оценена; сообщение можно показать.
     */
    public void reject(LabSubmissionVersion version) {
        DraftDto draft = find(List.of(version)).get(version.getId());
        if (draft == null || draft.status() != DraftDto.Status.READY || version.getScore() != null) {
            throw new IllegalStateException("Отклонить можно только готовый черновик работы без оценки.");
        }
        version.setDraftDecision(DraftDecision.REJECTED);
        version.setDraftScore(draft.score());
    }

    /**
     * Сравнивает поставленную оценку с черновиком, если преподаватель им воспользовался.
     */
    public void recordUse(LabSubmissionVersion version, boolean fromDraft) {
        boolean usedBefore = version.getDraftDecision() != null && version.getDraftDecision() != DraftDecision.REJECTED;
        if (!fromDraft && !usedBefore) {
            return;
        }
        DraftDto draft = find(List.of(version)).get(version.getId());
        if (draft == null || draft.status() != DraftDto.Status.READY) {
            return;
        }
        boolean same = Objects.equals(version.getScore(), draft.score())
                && Objects.requireNonNullElse(version.getTeacherComment(), "").strip().equals(draft.comment());
        version.setDraftDecision(same ? DraftDecision.ACCEPTED : DraftDecision.EDITED);
        version.setDraftScore(draft.score());
    }

    /**
     * Возвращает черновики по идентификаторам версий. Все версии — одной лабораторной.
     */
    public Map<Long, DraftDto> find(List<LabSubmissionVersion> versions) {
        if (versions.isEmpty() || versions.getFirst().getSubmission().getLabWork().getRequirements().isEmpty()) {
            return Map.of();
        }
        Map<Long, LabSubmissionVersion> byId = versions.stream()
                .collect(Collectors.toMap(LabSubmissionVersion::getId, version -> version));
        return queue.findByVersions(byId.keySet()).stream()
                .collect(Collectors.toMap(ReviewJob::versionId, job -> toDto(job, byId.get(job.versionId()))));
    }

    private static DraftDto toDto(ReviewJob job, LabSubmissionVersion version) {
        ReviewDraft draft = job.draft();
        if (draft == null) {
            return new DraftDto(job.status().equals("DEAD") ? DraftDto.Status.FAILED : DraftDto.Status.WAITING, job.lastError(),
                    null, null, null, null);
        }
        return new DraftDto(DraftDto.Status.READY, null, version.getDraftDecision(),
                score(draft, version.getSubmission().getLabWork().getMaxScore()), comment(draft), draft);
    }

    /**
     * Балл считается от нынешнего максимума: его могли изменить после черновика.
     */
    private static @Nullable Float score(ReviewDraft draft, int maxScore) {
        return draft.share() == null ? null : (float) Math.round(draft.share() * maxScore);
    }

    /**
     * Комментарий, который увидит студент: без вопросов для защиты и подозрений.
     */
    static String comment(ReviewDraft draft) {
        StringBuilder text = new StringBuilder(draft.summary());
        for (RequirementCheck check : draft.requirements()) {
            if (check.status() == Status.NOT_MET || check.status() == Status.PARTIAL) {
                text.append(check.status() == Status.PARTIAL ? "\n— Выполнено частично: " : "\n— Не выполнено: ")
                        .append(check.text()).append(check.comment().isBlank() ? "" : ". " + check.comment());
            }
        }
        for (Remark remark : draft.remarks()) {
            text.append("\n— ").append(remark.place().isBlank() ? "" : remark.place() + ": ").append(remark.description());
        }
        return text.toString().strip();
    }

    private static ReviewTask task(LabWork lab, LabSubmissionVersion version) {
        List<LabRequirement> requirements = lab.getRequirements();
        return new ReviewTask(lab.getTitle(), Objects.requireNonNullElse(lab.getDescription(), ""),
                IntStream.range(0, requirements.size())
                        .mapToObj(i -> new Requirement("R" + (i + 1), requirements.get(i).text(), requirements.get(i).weight()))
                        .toList(),
                version.getFiles().stream().map(file -> new TaskFile(file.getFilePath(), file.getOriginalFileName())).toList());
    }

    private static void forgetDecision(LabSubmissionVersion version) {
        version.setDraftDecision(null);
        version.setDraftScore(null);
    }
}
