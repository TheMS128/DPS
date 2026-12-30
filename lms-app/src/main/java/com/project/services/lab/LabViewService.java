package com.project.services.lab;

import com.project.dto.api.ApiTime;
import com.project.dto.api.FileDto;
import com.project.dto.api.LabPageDto;
import com.project.dto.api.LabVersionDto;
import com.project.models.LabSubmission;
import com.project.models.LabWork;
import com.project.models.Subject;
import com.project.models.enums.ContentStatus;
import com.project.repositories.LabSubmissionRepository;
import com.project.services.UploadPolicy;
import com.project.services.subject.SubjectViewService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.NoSuchElementException;

/**
 * Собирает страницу лабораторной работы с решением того, кто её открыл.
 */
@Service
@RequiredArgsConstructor
public class LabViewService {

    private final SubjectViewService subjectViewService;
    private final LabSubmissionRepository submissionRepository;
    private final UploadPolicy uploadPolicy;

    /**
     * Возвращает задание и все версии решения пользователя.
     *
     * @throws SecurityException      если работа пользователю недоступна.
     * @throws NoSuchElementException если работы нет.
     */
    @Transactional(readOnly = true)
    public LabPageDto getLab(Long labId, String email) {
        LabWork lab = subjectViewService.getLab(labId, email);
        Subject subject = lab.getSubject();
        LabSubmission submission = submissionRepository.findByLabWorkIdAndStudentEmail(labId, email)
                .orElseGet(LabSubmission::new);
        return new LabPageDto(labId, subject.getId(), subject.getTitle(), lab.getTitle(), lab.getDescription(),
                lab.getStatus() != ContentStatus.PUBLISHED, lab.getIsMandatory(), lab.getMaxScore(), ApiTime.toInstant(lab.getDeadline()),
                lab.getAttachments().stream().map(file -> new FileDto(file.getId(), file.getOriginalFileName())).toList(),
                lab.acceptsNewVersion(submission), uploadPolicy.getAccept(), submission.getScore(),
                LabVersionDto.newestFirst(submission.getVersions()));
    }
}
