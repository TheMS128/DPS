package com.project;

import com.project.dto.api.TokenDto;
import com.project.repositories.UserRepository;
import com.project.services.CustomUserDetailsService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.PropertyAccessorFactory;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * В лог не попадают пароли, а присланный логин не может подделать запись.
 */
@ExtendWith(OutputCaptureExtension.class)
class LogSafetyTest {

    @Test
    void passwordIsNotPrintedWithForm() throws Exception {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter((reader, _) -> true);
        List<String> checked = new ArrayList<>();
        for (var candidate : scanner.findCandidateComponents("com.project.dto")) {
            Class<?> type = Class.forName(candidate.getBeanClassName());
            if (BeanUtils.getPropertyDescriptor(type, "password") == null) {
                continue;
            }
            Object form = type.isRecord() ? recordWithPassword(type) : beanWithPassword(type);
            assertThat(form.toString()).as(type.getSimpleName()).doesNotContain("secret-pw");
            checked.add(type.getSimpleName());
        }
        assertThat(checked).contains("CreateStudentDto", "EditStudentDto", "CreateTeacherDto",
                "EditTeacherDto", "CreateDeaneryDto", "EditDeaneryDto", "TokenRequestDto");
    }

    @Test
    void accessTokenIsNotPrinted() {
        assertThat(new TokenDto("secret-token", Instant.now()).toString()).doesNotContain("secret-token");
    }

    @Test
    void detailedLogsAreOffByDefault() throws Exception {
        var properties = PropertiesLoaderUtils.loadProperties(new ClassPathResource("application.properties"));

        assertThat(properties).doesNotContainKey("spring.jpa.show-sql");
        assertThat(properties.stringPropertyNames()).filteredOn(name -> name.startsWith("logging.level."))
                .allSatisfy(name -> assertThat(properties.getProperty(name)).isNotIn("TRACE", "DEBUG"));
    }

    @Test
    void loginCannotForgeLogRecord(CapturedOutput output) {
        UserRepository users = mock(UserRepository.class);
        when(users.findByEmail(anyString())).thenReturn(Optional.empty());
        String login = "x\r\nforged record" + "y".repeat(1000);

        assertThatThrownBy(() -> new CustomUserDetailsService(users).loadUserByUsername(login))
                .isInstanceOf(UsernameNotFoundException.class);

        assertThat(output.getOut()).contains("x__forged record").doesNotContain("y".repeat(200));
    }

    private static Object beanWithPassword(Class<?> type) {
        Object form = BeanUtils.instantiateClass(type);
        PropertyAccessorFactory.forBeanPropertyAccess(form).setPropertyValue("password", "secret-pw");
        return form;
    }

    private static Object recordWithPassword(Class<?> type) throws Exception {
        Object[] values = Arrays.stream(type.getRecordComponents())
                .map(component -> component.getName().equals("password") ? "secret-pw" : null).toArray();
        return type.getDeclaredConstructors()[0].newInstance(values);
    }
}
