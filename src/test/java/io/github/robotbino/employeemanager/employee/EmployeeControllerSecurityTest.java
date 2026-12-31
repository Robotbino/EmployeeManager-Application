package io.github.robotbino.employeemanager.employee;

import io.github.robotbino.employeemanager.auth.AuthRepository;
import io.github.robotbino.employeemanager.auth.AuthUser;
import io.github.robotbino.employeemanager.auth.Role;
import io.github.robotbino.employeemanager.security.ApplicationConfig;
import io.github.robotbino.employeemanager.security.CorsConfig;
import io.github.robotbino.employeemanager.security.JwtService;
import io.github.robotbino.employeemanager.security.SecurityConfiguration;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Date;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = EmployeeController.class,
        properties = "jwt.secret=" + EmployeeControllerSecurityTest.TEST_KEY)
@Import({SecurityConfiguration.class, ApplicationConfig.class, CorsConfig.class, JwtService.class})
class EmployeeControllerSecurityTest {

    // Throwaway keys, used only by this test
    static final String TEST_KEY = "dGVzdC1vbmx5LWtleS10ZXN0LW9ubHkta2V5LXRlc3Q=";
    private static final String OTHER_KEY = "b3RoZXItdGVzdC1rZXktb3RoZXItdGVzdC1rZXktISE=";
    private static final String EMAIL = "user@example.test";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JwtService jwtService;
    @MockBean
    private EmployeeService employeeService;
    @MockBean
    private AuthRepository authRepository;

    private AuthUser user;

    @BeforeEach
    void setUp() {
        user = AuthUser.builder().email(EMAIL).password("unused").role(Role.USER).build();
        when(authRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
    }

    @Test
    void rejectsEveryEmployeeEndpointWithoutAToken() throws Exception {
        mvc.perform(get("/employee/all")).andExpect(status().isForbidden());
        mvc.perform(get("/employee/find/1")).andExpect(status().isForbidden());
        mvc.perform(post("/employee/add").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/employee/update").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/employee/delete/1")).andExpect(status().isForbidden());
        verifyNoInteractions(employeeService);
    }

    @Test
    void acceptsAValidToken() throws Exception {
        when(employeeService.findAllEmployees()).thenReturn(List.of());
        String token = jwtService.generateToken(user);

        mvc.perform(get("/employee/all").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(delete("/employee/delete/1").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        verify(employeeService).deleteEmployee(1L);
    }

    @Test
    void rejectsATokenSignedWithAnotherKey() throws Exception {
        assertRejected(token(OTHER_KEY, EMAIL, 60_000));
    }

    @Test
    void rejectsAnExpiredToken() throws Exception {
        assertRejected(token(TEST_KEY, EMAIL, -60_000));
    }

    @Test
    void rejectsATokenForAnUnknownUser() throws Exception {
        assertRejected(token(TEST_KEY, "gone@example.test", 60_000));
    }

    @Test
    void rejectsAMalformedToken() throws Exception {
        assertRejected("not-a-jwt");
    }

    // The CORS header matters: without it the browser hides the 403 and the frontend cannot redirect to login
    private void assertRejected(String token) throws Exception {
        mvc.perform(get("/employee/all")
                        .header("Origin", "http://localhost:4200")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4200"));
        verifyNoInteractions(employeeService);
    }

    private static String token(String key, String subject, long expiresInMillis) {
        return Jwts.builder()
                .setSubject(subject)
                .setExpiration(new Date(System.currentTimeMillis() + expiresInMillis))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(key)))
                .compact();
    }
}
