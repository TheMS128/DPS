package com.project.controllers.labs;

import com.project.services.lab.LabService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static com.project.models.enums.Role.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class LabControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LabService labService;

    @BeforeEach
    void allowAccess() {
        when(labService.hasAccessByLab(anyLong(), anyString(), anyBoolean())).thenReturn(true);
        when(labService.getLabIdByAttachment(anyLong())).thenReturn(1L);
    }

    @Test
    void deleteLabAttachmentRedirectsOnSuccess() throws Exception {
        Long labId = 1L;
        Long attachmentId = 5L;
        String email = "admin@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(post("/labs/lab/attachment/delete")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("attachmentId", attachmentId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/course-content/lab/edit?id=" + labId))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void deleteLabAttachmentForbiddenForStudent() throws Exception {
        String email = "student@test.com";
        var auth = new SimpleGrantedAuthority(ROLE_STUDENT.name());

        MvcResult result = mockMvc.perform(post("/labs/lab/attachment/delete")
                        .with(csrf())
                        .with(user(email).authorities(auth))
                        .param("attachmentId", "5"))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }
}
