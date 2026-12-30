package com.project.services.coursecontent;

import com.project.dto.subjects.CourseItemDto;
import com.project.dto.subjects.CourseSectionDto;
import com.project.models.CourseItem;
import com.project.models.CourseSection;
import com.project.models.LabWork;
import com.project.models.Lecture;
import com.project.models.Subject;
import com.project.models.Test;
import com.project.models.enums.ContentStatus;
import com.project.models.enums.CourseItemType;
import com.project.repositories.CourseItemRepository;
import com.project.repositories.CourseSectionRepository;
import com.project.repositories.SubjectRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Разделы курса и порядок элементов в них.
 * <p>
 * Права на предмет проверяет вызывающий код.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CourseSectionService {

    private static final int MAX_TITLE_LENGTH = 255;

    private final CourseSectionRepository sectionRepository;
    private final CourseItemRepository itemRepository;
    private final SubjectRepository subjectRepository;

    /**
     * Разделы предмета с содержимым.
     *
     * @param forStudent оставить только то, что видит студент; разделы без видимых элементов пропускаются
     */
    @Transactional(readOnly = true)
    public List<CourseSectionDto> getSections(Subject subject, boolean forStudent) {
        Map<Long, Lecture> lectures = byId(subject.getLectures(), Lecture::getId);
        Map<Long, Test> tests = byId(subject.getTests(), Test::getId);
        Map<Long, LabWork> labs = byId(subject.getLabWorks(), LabWork::getId);

        return sectionRepository.findBySubjectIdOrderByPositionAscIdAsc(subject.getId()).stream()
                .filter(section -> !forStudent || section.getStatus() == ContentStatus.PUBLISHED)
                .map(section -> new CourseSectionDto(
                        section.getId(),
                        section.getTitle(),
                        section.getStatus() != ContentStatus.PUBLISHED,
                        section.getItems().stream()
                                .map(item -> switch (item.getType()) {
                                    case LECTURE -> toDto(item, lectures.get(item.getItemId()));
                                    case TEST -> toDto(item, tests.get(item.getItemId()));
                                    case LAB -> toDto(item, labs.get(item.getItemId()));
                                })
                                .filter(Objects::nonNull)
                                .filter(item -> !forStudent || !item.hidden())
                                .toList()))
                .filter(section -> !forStudent || !section.items().isEmpty())
                .toList();
    }

    /**
     * Идентификатор предмета, которому принадлежит раздел. Нужен для проверки прав.
     */
    @Transactional(readOnly = true)
    public Long getSubjectIdBySection(Long sectionId) {
        return section(sectionId).getSubject().getId();
    }

    /**
     * Идентификатор предмета, которому принадлежит элемент. Нужен для проверки прав.
     */
    @Transactional(readOnly = true)
    public Long getSubjectIdByItem(Long id) {
        return item(id).getSection().getSubject().getId();
    }

    /**
     * Создаёт разделы, с которых начинается новый предмет.
     */
    @Transactional
    public void createDefaultSections(Subject subject) {
        for (CourseItemType type : CourseItemType.values()) {
            append(subject, type.getDefaultSectionTitle());
        }
    }

    /**
     * Добавляет раздел в конец предмета.
     *
     * @throws IllegalArgumentException если название не подходит; сообщение можно показать пользователю
     */
    @Transactional
    public void createSection(Long subjectId, String title) {
        append(subjectRepository.findById(subjectId).orElseThrow(), checkTitle(title));
        log.info("Section created in subject ID: {}", subjectId);
    }

    /**
     * Переименовывает раздел.
     *
     * @throws IllegalArgumentException если название не подходит; сообщение можно показать пользователю
     */
    @Transactional
    public void renameSection(Long sectionId, String title) {
        section(sectionId).setTitle(checkTitle(title));
    }

    @Transactional
    public void changeSectionStatus(Long sectionId, ContentStatus status) {
        section(sectionId).setStatus(status);
        log.info("Section ID: {} status changed to {}", sectionId, status);
    }

    /**
     * Меняет раздел местами с соседним. Крайний раздел остаётся на месте.
     */
    @Transactional
    public void moveSection(Long sectionId, boolean up) {
        CourseSection section = section(sectionId);
        List<CourseSection> sections = swap(
                sectionRepository.findBySubjectIdOrderByPositionAscIdAsc(section.getSubject().getId()), section, up);
        for (int i = 0; i < sections.size(); i++) {
            sections.get(i).setPosition(i);
        }
    }

    /**
     * Удаляет пустой раздел.
     *
     * @throws IllegalArgumentException если в разделе есть элементы; сообщение можно показать пользователю
     */
    @Transactional
    public void deleteSection(Long sectionId) {
        CourseSection section = section(sectionId);
        if (itemRepository.existsBySectionId(sectionId)) {
            throw new IllegalArgumentException("Удалить можно только пустой раздел. Перенесите его элементы в другой.");
        }
        sectionRepository.delete(section);
        log.info("Section ID: {} deleted", sectionId);
    }

    /**
     * Кладёт новую лекцию, тест или лабораторную в конец раздела.
     *
     * @param sectionId раздел этого же предмета; {@code null} — раздел по умолчанию для вида элемента
     * @throws NoSuchElementException если раздела нет или он принадлежит другому предмету
     */
    @Transactional
    public void placeItem(Subject subject, Long sectionId, CourseItemType type, Long itemId) {
        CourseSection section = sectionId == null ? defaultSection(subject, type) : section(sectionId);
        if (!section.getSubject().getId().equals(subject.getId())) {
            throw new NoSuchElementException("Section ID " + sectionId + " belongs to another subject");
        }
        itemRepository.save(CourseItem.builder()
                .section(section)
                .type(type)
                .itemId(itemId)
                .position(endOf(section))
                .build());
    }

    /**
     * Идентификатор раздела, в котором лежит лекция, тест или лабораторная.
     */
    @Transactional(readOnly = true)
    public Long getSectionId(CourseItemType type, Long itemId) {
        return itemRepository.findByTypeAndItemId(type, itemId).orElseThrow().getSection().getId();
    }

    /**
     * Переносит лекцию, тест или лабораторную в конец другого раздела того же предмета.
     *
     * @throws NoSuchElementException если раздела нет или он принадлежит другому предмету
     */
    @Transactional
    public void changeSection(CourseItemType type, Long itemId, Long sectionId) {
        moveItemToSection(itemRepository.findByTypeAndItemId(type, itemId).orElseThrow().getId(), sectionId);
    }

    /**
     * Убирает удалённую лекцию, тест или лабораторную из раздела.
     */
    @Transactional
    public void removeItem(CourseItemType type, Long itemId) {
        itemRepository.deleteByTypeAndItemId(type, itemId);
    }

    /**
     * Меняет элемент местами с соседним в том же разделе. Крайний элемент остаётся на месте.
     */
    @Transactional
    public void moveItem(Long id, boolean up) {
        CourseItem item = item(id);
        List<CourseItem> items = swap(
                itemRepository.findBySectionIdOrderByPositionAscIdAsc(item.getSection().getId()), item, up);
        for (int i = 0; i < items.size(); i++) {
            items.get(i).setPosition(i);
        }
    }

    /**
     * Переносит элемент в конец другого раздела того же предмета.
     *
     * @throws NoSuchElementException если раздела нет или он принадлежит другому предмету
     */
    @Transactional
    public void moveItemToSection(Long id, Long sectionId) {
        CourseItem item = item(id);
        CourseSection target = section(sectionId);
        if (!target.getSubject().getId().equals(item.getSection().getSubject().getId())) {
            throw new NoSuchElementException("Section ID " + sectionId + " belongs to another subject");
        }
        if (!target.getId().equals(item.getSection().getId())) {
            item.setPosition(endOf(target));
            item.setSection(target);
        }
    }

    private CourseSection section(Long id) {
        return sectionRepository.findById(id).orElseThrow();
    }

    private CourseItem item(Long id) {
        return itemRepository.findById(id).orElseThrow();
    }

    private CourseSection defaultSection(Subject subject, CourseItemType type) {
        return sectionRepository.findBySubjectIdOrderByPositionAscIdAsc(subject.getId()).stream()
                .filter(section -> section.getTitle().equals(type.getDefaultSectionTitle()))
                .findFirst()
                .orElseGet(() -> append(subject, type.getDefaultSectionTitle()));
    }

    private CourseSection append(Subject subject, String title) {
        List<CourseSection> sections = sectionRepository.findBySubjectIdOrderByPositionAscIdAsc(subject.getId());
        return sectionRepository.save(CourseSection.builder()
                .subject(subject)
                .title(title)
                .position(sections.isEmpty() ? 0 : sections.getLast().getPosition() + 1)
                .build());
    }

    private int endOf(CourseSection section) {
        List<CourseItem> items = itemRepository.findBySectionIdOrderByPositionAscIdAsc(section.getId());
        return items.isEmpty() ? 0 : items.getLast().getPosition() + 1;
    }

    private static String checkTitle(String title) {
        String result = title == null ? "" : title.strip();
        if (result.isEmpty()) {
            throw new IllegalArgumentException("Введите название раздела.");
        }
        if (result.length() > MAX_TITLE_LENGTH) {
            throw new IllegalArgumentException("Название раздела должно быть не длиннее " + MAX_TITLE_LENGTH + " символов.");
        }
        return result;
    }

    private static <T> List<T> swap(List<T> ordered, T element, boolean up) {
        List<T> result = new ArrayList<>(ordered);
        int from = result.indexOf(element);
        int to = up ? from - 1 : from + 1;
        if (to >= 0 && to < result.size()) {
            Collections.swap(result, from, to);
        }
        return result;
    }

    private static <T> Map<Long, T> byId(List<T> elements, Function<T, Long> id) {
        return elements.stream().collect(Collectors.toMap(id, Function.identity()));
    }

    private static CourseItemDto toDto(CourseItem item, Lecture lecture) {
        return lecture == null ? null : new CourseItemDto(item.getId(), item.getType(), lecture.getTitle(),
                lecture.getStatus() != ContentStatus.PUBLISHED, lecture, null, null);
    }

    private static CourseItemDto toDto(CourseItem item, Test test) {
        return test == null ? null : new CourseItemDto(item.getId(), item.getType(), test.getTitle(),
                test.getStatus() != ContentStatus.PUBLISHED, null, test, null);
    }

    private static CourseItemDto toDto(CourseItem item, LabWork lab) {
        return lab == null ? null : new CourseItemDto(item.getId(), item.getType(), lab.getTitle(),
                lab.getStatus() != ContentStatus.PUBLISHED, null, null, lab);
    }
}
