package com.careeros.careeros_backend.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.LocalAccountPolicy;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers={SpaRoutes.class,ReadinessEndpoint.class},properties={"server.address=127.0.0.1","careeros.allowed-origins=http://localhost:5173"})
@Import({SecurityConfig.class, LocalAccountPolicy.class})
class SpaRoutesTest {
    @Autowired MockMvc mvc;
    @MockitoBean UserRepository users;

    @Test void rootAndReviewedDeepLinksForwardForUnauthenticatedBrowser() throws Exception {
        for (String path : new String[]{"/","/dashboard","/profile/edit","/resume-center","/copilot","/career-explorer","/notifications","/help-feedback","/account-security","/settings","/mentor","/career-intelligence","/ai-mentor","/project-intelligence/fictional-id"}) {
            mvc.perform(get(path)).andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
        }
        mvc.perform(get("/login")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/"));
        mvc.perform(get("/healthz")).andExpect(status().isOk()).andExpect(content().string("ok"));
    }

    @Test void readinessDisabledIsGenericAndHealthIsNotAnAuthenticationBypass() throws Exception {
        mvc.perform(get("/readyz")).andExpect(status().isServiceUnavailable()).andExpect(header().string("Cache-Control","no-store")).andExpect(content().string("unavailable"));
        mvc.perform(head("/readyz")).andExpect(status().isServiceUnavailable()).andExpect(header().string("Cache-Control","no-store"));
        mvc.perform(head("/healthz")).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"));
        mvc.perform(post("/readyz")).andExpect(status().isForbidden());
        mvc.perform(get("/readyz/private")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/health")).andExpect(status().isUnauthorized());
    }
    @Test void unknownAndPrivateApiPathsAreNotForwardedOrPublic() throws Exception {
        for(String path : new String[]{"/unknown-page","/api/auth/me","/api/career-explorer/saved","/api/notifications/me","/api/help-feedback/me","/api/student-profile/fictional@example.test","/api/admin/dashboard"}) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
        }
    }
}
