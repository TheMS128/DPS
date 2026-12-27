package com.project.configs;

/**
 * Контекст главного меню: объекты, открытые на текущей странице.
 * <p>
 * От него зависит, какие команды меню доступны, а какие показываются серыми.
 *
 * @param courseId идентификатор открытого курса или {@code null}, если курс не выбран.
 * @param testId   идентификатор открытого теста.
 * @param labId    идентификатор открытой лабораторной работы.
 */
public record MenuContext(Long courseId, Long testId, Long labId) {

    /**
     * Контекст страницы, на которой курс не выбран.
     */
    public static final MenuContext EMPTY = new MenuContext(null, null, null);
}
