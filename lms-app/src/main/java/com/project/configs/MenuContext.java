package com.project.configs;

/**
 * Контекст главного меню: объекты, открытые на текущей странице.
 * <p>
 * От него зависит, какие команды меню доступны, а какие показываются серыми.
 *
 * @param courseId идентификатор открытого курса или {@code null}, если курс не выбран.
 * @param testId   идентификатор открытого теста (только на страницах управления курсом).
 * @param labId    идентификатор открытой лабораторной работы.
 * @param attempt  признак страницы прохождения теста: навигация по меню заблокирована.
 */
public record MenuContext(Long courseId, Long testId, Long labId, boolean attempt) {

    /**
     * Контекст страницы, на которой курс не выбран.
     */
    public static final MenuContext EMPTY = new MenuContext(null, null, null, false);
}
