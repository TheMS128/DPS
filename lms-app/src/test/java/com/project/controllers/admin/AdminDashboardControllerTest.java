package com.project.controllers.admin;

import com.project.models.enums.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AdminDashboardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void indexReturnsDashboardViewForAdmin() throws Exception {
        var adminAuthority = new SimpleGrantedAuthority(Role.ROLE_ADMIN.name());

        MvcResult result = mockMvc.perform(get("/admin")
                        .with(user("admin").authorities(adminAuthority)))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getModelAndView()).isNotNull();
        assertThat(result.getModelAndView().getViewName()).isEqualTo("admin/index");
    }

    @Test
    void indexReturnsForbiddenForStudent() throws Exception {
        var studentAuthority = new SimpleGrantedAuthority(Role.ROLE_STUDENT.name());

        MvcResult result = mockMvc.perform(get("/admin")
                        .with(user("student").authorities(studentAuthority)))
                .andExpect(status().isForbidden())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }
}
