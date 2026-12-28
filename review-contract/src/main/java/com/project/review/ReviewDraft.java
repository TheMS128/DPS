package com.project.review;

import java.util.List;

/**
 * Черновик проверки. Оценку ставит преподаватель, черновик её только предлагает.
 *
 * @param share        предлагаемая доля от максимального балла, от 0 до 1; {@code null}, если предлагать её не по чему
 * @param summary      итог в нескольких предложениях
 * @param requirements статус каждого требования в порядке задания
 * @param remarks      подтверждённые ошибки и недочёты сверх требований
 * @param toCheck      что преподавателю посмотреть самому
 * @param questions    вопросы для защиты
 * @param alerts       попытки повлиять на проверку и недопустимое поведение; на балл не влияют
 * @param unreadFiles  файлы, которые модель не видела
 * @param origin       чем и как черновик получен
 */
public record ReviewDraft(Double share,
        String summary,
        List<RequirementCheck> requirements,
        List<Remark> remarks,
        List<String> toCheck,
        List<String> questions,
        List<Alert> alerts,
        List<String> unreadFiles,
        Origin origin) {

    /**
     * Проверка одного требования.
     *
     * @param evidence цитата из работы; пустая, если подтверждения нет
     */
    public record RequirementCheck(String id, String text, int weight, Status status, String evidence, String comment) {
    }

    public enum Status { MET, PARTIAL, NOT_MET, NOT_VISIBLE }

    /**
     * Замечание сверх требований.
     *
     * @param quote       цитата из работы
     * @param consequence к чему это приводит
     */
    public record Remark(Severity severity, String place, String quote, String description, String consequence) {
    }

    public enum Severity { ERROR, DEFECT, STYLE }

    /**
     * Место в работе, на которое преподавателю стоит обратить внимание.
     *
     * @param quote цитата; пустая, если показать нечего
     */
    public record Alert(String kind, String quote) {
    }

    /**
     * Происхождение черновика.
     *
     * @param model        имя модели
     * @param modelDigest  отпечаток её весов
     * @param rulesVersion версия правил проверки
     * @param inputTokens  сколько токенов прочитано за все обращения к модели
     * @param outputTokens сколько токенов создано
     * @param seconds      сколько заняла проверка
     */
    public record Origin(String model, String modelDigest, String rulesVersion, long inputTokens, long outputTokens, long seconds) {
    }
}
