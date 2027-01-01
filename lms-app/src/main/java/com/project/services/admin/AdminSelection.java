package com.project.services.admin;

import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.function.Function;

/**
 * Общие проверки форм администратора.
 */
final class AdminSelection {

    private AdminSelection() {
    }

    /**
     * Проверяет, что все выбранные записи существуют: сервисы веб-версии пропускают отсутствующие молча.
     *
     * @param ids    выбранные идентификаторы; список обязателен, иначе запрос без него снял бы все связи
     * @param find   поиск подходящих записей по идентификаторам
     * @param owners кого выбирают, в родительном падеже: «групп», «студентов»
     * @throws IllegalArgumentException если списка нет или в нём есть неподходящий идентификатор
     */
    static <T> void check(@Nullable List<T> ids, Function<List<T>, ? extends Collection<?>> find, String owners) {
        if (ids == null) {
            throw new IllegalArgumentException("Не передан список " + owners + ".");
        }
        if (ids.contains(null) || find.apply(ids).size() != new HashSet<>(ids).size()) {
            throw new IllegalArgumentException("Список " + owners + " изменился. Обновите экран и выберите заново.");
        }
    }

    /**
     * Удаляет запись и объясняет отказ базы. Вызывается вне транзакции: связи проверяются при её фиксации.
     *
     * @throws IllegalStateException с указанным отказом, если на запись ссылаются другие
     */
    static void delete(Runnable deletion, String refusal) {
        try {
            deletion.run();
        } catch (RuntimeException exception) {
            if (isReferenced(exception)) {
                throw new IllegalStateException(refusal, exception);
            }
            throw exception;
        }
    }

    private static boolean isReferenced(RuntimeException exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof DataIntegrityViolationException) {
                return true;
            }
        }
        return false;
    }
}
