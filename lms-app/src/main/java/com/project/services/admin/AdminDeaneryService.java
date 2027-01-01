package com.project.services.admin;

import com.project.dto.admin.deanery.CreateDeaneryDto;
import com.project.dto.admin.deanery.EditDeaneryDto;
import com.project.models.User;
import com.project.models.enums.Role;
import com.project.repositories.UserRepository;
import com.project.services.UserSessionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Сервис административной панели для управления сотрудниками деканата.
 * <p>
 * Реализует CRUD операции для учетных записей сотрудников учебной части,
 * обеспечивая их безопасную регистрацию и актуализацию контактных данных.
 *
 * @author Anonymous
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminDeaneryService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserSessionService sessionService;

    /**
     * Создает новую учетную запись сотрудника деканата.
     * <p>
     * Хеширует пароль и присваивает пользователю системную роль ROLE_DEANERY,
     * которая дает доступ к модулям отчетов и ведомостей всех предметов.
     *
     * @param dto данные регистрационной формы сотрудника деканата.
     * @return идентификатор созданной записи.
     */
    @Transactional
    public String createDeanery(CreateDeaneryDto dto) {
        log.info("Creating new deanery staff account with email: {}", dto.getEmail());
        User deanery = User.builder()
                .fullName(dto.getFullName())
                .email(dto.getEmail())
                .password(passwordEncoder.encode(dto.getPassword()))
                .role(Role.ROLE_DEANERY)
                .description(dto.getDescription())
                .build();

        userRepository.save(deanery);
        log.info("Deanery staff account successfully created with UUID: {}", deanery.getId());
        return deanery.getId();
    }

    /**
     * Подготавливает данные профиля сотрудника деканата для формы редактирования.
     * <p>
     * Ищет пользователя в базе данных и мапит его персональную информацию в DTO.
     *
     * @param id уникальный идентификатор сотрудника (UUID).
     * @return заполненный объект EditDeaneryDto.
     * @throws java.util.NoSuchElementException если пользователь с данным ID не существует.
     */
    @Transactional(readOnly = true)
    public EditDeaneryDto getDeaneryEditDto(String id) {
        log.debug("Fetching edit DTO for deanery staff UUID: {}", id);
        User user = userRepository.findById(id).orElseThrow();

        EditDeaneryDto dto = new EditDeaneryDto();
        dto.setId(user.getId());
        dto.setFullName(user.getFullName());
        dto.setEmail(user.getEmail());
        dto.setDescription(user.getDescription());

        return dto;
    }

    /**
     * Обновляет профиль существующего сотрудника деканата.
     * <p>
     * Заменяет ФИО, контактный email и описание. Пароль перезаписывается
     * только в том случае, если он был передан в объекте DTO.
     *
     * @param dto объект с обновленными данными сотрудника.
     * @throws java.util.NoSuchElementException если обновляемый профиль не найден.
     */
    @Transactional
    public void updateDeanery(EditDeaneryDto dto) {
        log.info("Updating deanery staff profile for UUID: {}", dto.getId());
        User user = userRepository.findById(dto.getId()).orElseThrow();

        boolean passwordChanged = dto.getPassword() != null && !dto.getPassword().trim().isEmpty();
        if (passwordChanged || !user.getEmail().equals(dto.getEmail())) {
            sessionService.closeAfterCommit(user);
        }

        user.setFullName(dto.getFullName());
        user.setEmail(dto.getEmail());
        user.setDescription(dto.getDescription());

        if (passwordChanged) {
            user.setPassword(passwordEncoder.encode(dto.getPassword()));
            log.debug("Password updated for deanery staff UUID: {}", dto.getId());
        }

        userRepository.save(user);
        log.info("Deanery staff profile UUID: {} successfully updated", dto.getId());
    }
}
