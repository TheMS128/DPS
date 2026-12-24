package com.project.dto.course.tests;

import lombok.Data;

/**
 * Пара в форме вопроса на соответствие. Без левой части правая становится лишним вариантом.
 */
@Data
public class MatchingPairDto {

    private String left;

    private String right;
}
