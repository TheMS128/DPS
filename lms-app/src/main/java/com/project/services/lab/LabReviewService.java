package com.project.services.lab;

import com.project.dto.api.DraftDto;
import com.project.dto.api.LabReviewDto;
import com.project.dto.api.LabSubmissionDto;
import com.project.dto.api.LabVersionDto;
import com.project.models.LabRequirement;
import com.project.models.LabSubmission;
import com.project.models.LabSubmissionVersion;
import com.project.models.LabWork;
import com.project.models.Subject;
import com.project.repositories.LabSubmissionRepository;
import com.project.repositories.LabSubmissionVersionRepository;
import com.project.repositories.LabWorkRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * Страница проверки лабораторной: решения студентов, требования и черновики. Права проверяет контроллер.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LabReviewService {

    private static final int MAX_REQUIREMENTS = 30;
    private static final int MAX_REQUIREMENT_LENGTH = 1000;

    private final LabWorkRepository labRepository;
    private final LabSubmissionRepository submissionRepository;
    private final LabSubmissionVersionRepository versionRepository;
    private final ReviewDraftService draftService;

    /**
     * @throws NoSuchElementException если работы нет.
     */
    @Transactional(readOnly = true)
    public LabReviewDto getReview(Long labId) {
        LabWork lab = labRepository.findById(labId).orElseThrow();
        List<LabSubmission> submissions = submissionRepository.findAllByLabWorkId(labId);
        Map<Long, DraftDto> drafts = draftService.find(submissions.stream().map(LabReviewService::latest).toList());
        Subject subject = lab.getSubject();
        return new LabReviewDto(labId, subject.getId(), subject.getTitle(), lab.getTitle(), lab.getMaxScore(), lab.getRequirements(),
                submissions.stream()
                        .sorted(Comparator.comparing(submission -> submission.getStudent().getFullName()))
                        .map(submission -> new LabSubmissionDto(submission.getId(), submission.getStudent().getFullName(),
                                submission.getStudent().getGroup() == null ? null : submission.getStudent().getGroup().getGroupName(),
                                LabVersionDto.newestFirst(submission.getVersions()), drafts.get(latest(submission).getId())))
                        .toList());
    }

    /**
     * Меняет требования и просит черновики для всех работ без оценки. Пустой список черновики выключает.
     *
     * @throws IllegalArgumentException если требования заполнены неверно; сообщение можно показать пользователю.
     * @throws NoSuchElementException   если работы нет.
     */
    @Transactional
    public void saveRequirements(Long labId, List<LabRequirement> requirements) {
        LabWork lab = labRepository.findById(labId).orElseThrow();
        lab.setRequirements(checked(requirements));
        for (LabSubmission submission : submissionRepository.findAllByLabWorkId(labId)) {
            LabSubmissionVersion version = latest(submission);
            if (version.getScore() != null) {
                continue;
            }
            if (lab.getRequirements().isEmpty()) {
                draftService.discard(version);
            } else {
                draftService.enqueue(version);
            }
        }
        log.info("Lab ID: {} now has {} review requirements", labId, requirements.size());
    }

    @Transactional
    public void rejectDraft(Long versionId) {
        draftService.reject(versionRepository.findById(versionId).orElseThrow());
    }

    @Transactional
    public void prepareDraftAgain(Long versionId) {
        draftService.prepareAgain(versionRepository.findById(versionId).orElseThrow());
    }

    private static List<LabRequirement> checked(List<LabRequirement> requirements) {
        if (requirements == null || requirements.size() > MAX_REQUIREMENTS) {
            throw new IllegalArgumentException("Требований может быть не больше " + MAX_REQUIREMENTS + ".");
        }
        return requirements.stream().map(requirement -> {
            if (requirement == null || requirement.text() == null || requirement.text().isBlank()) {
                throw new IllegalArgumentException("Заполните текст каждого требования.");
            }
            if (requirement.text().length() > MAX_REQUIREMENT_LENGTH) {
                throw new IllegalArgumentException("Требование длиннее " + MAX_REQUIREMENT_LENGTH + " символов.");
            }
            if (requirement.weight() < 1 || requirement.weight() > 3) {
                throw new IllegalArgumentException("Важность требования — от 1 до 3.");
            }
            return new LabRequirement(requirement.text().strip(), requirement.weight());
        }).toList();
    }

    private static LabSubmissionVersion latest(LabSubmission submission) {
        return submission.getVersions().getLast();
    }
}
