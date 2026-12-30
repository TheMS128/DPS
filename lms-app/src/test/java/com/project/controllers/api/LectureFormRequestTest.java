package com.project.controllers.api;

import com.project.dto.api.LectureEditDto;
import com.project.dto.api.LectureFormDto;
import com.project.services.AccessTokenService;
import com.project.services.coursecontent.CourseLectureService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.core.userdetails.User;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Форма с файлами приходит методом PUT. Разбирает её Tomcat, а MockMvc обходится без него,
 * поэтому здесь запрос идёт по сети.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class LectureFormRequestTest {

    @LocalServerPort
    private int port;

    @MockitoBean
    private AccessTokenService tokenService;

    @MockitoBean
    private CourseLectureService lectureService;

    @Test
    void putFormReachesServiceWithFieldsAndFiles() throws Exception {
        when(tokenService.authenticate("token")).thenReturn(Optional.of(
                User.withUsername("teacher@test.com").password("-").roles("TEACHER").build()));
        when(lectureService.hasAccessByLecture(anyLong(), anyString(), anyBoolean())).thenReturn(true);
        when(lectureService.getLecture(7L)).thenReturn(new LectureEditDto(7L, 1L, 2L, "Лекция", true, List.of()));

        assertThat(put(field("title", "Лекция") + field("published", "true") + field("sectionId", "2")
                + field("removedFileIds", "3") + field("removedFileIds", "4") + file("a.pdf"))).isEqualTo(200);

        ArgumentCaptor<LectureFormDto> form = ArgumentCaptor.captor();
        verify(lectureService).updateLecture(eq(7L), form.capture());
        assertThat(form.getValue().title()).isEqualTo("Лекция");
        assertThat(form.getValue().published()).isTrue();
        assertThat(form.getValue().sectionId()).isEqualTo(2L);
        assertThat(form.getValue().removedFileIds()).containsExactly(3L, 4L);
        assertThat(form.getValue().files()).singleElement()
                .satisfies(file -> assertThat(file.getOriginalFilename()).isEqualTo("a.pdf"));
    }

    private static String field(String name, String value) {
        return "--b\r\nContent-Disposition: form-data; name=\"" + name + "\"\r\n\r\n" + value + "\r\n";
    }

    private static String file(String name) {
        return "--b\r\nContent-Disposition: form-data; name=\"files\"; filename=\"" + name + "\"\r\n\r\n1\r\n";
    }

    private int put(String parts) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/lectures/7"))
                .header("Authorization", "Bearer token")
                .header("Content-Type", "multipart/form-data; boundary=b")
                .PUT(HttpRequest.BodyPublishers.ofString(parts + "--b--\r\n"))
                .build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
        }
    }
}
