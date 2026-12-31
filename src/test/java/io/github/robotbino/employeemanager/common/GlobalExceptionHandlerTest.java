package io.github.robotbino.employeemanager.common;

import io.github.robotbino.employeemanager.auth.AuthenticationController;
import io.github.robotbino.employeemanager.auth.AuthenticationService;
import io.github.robotbino.employeemanager.auth.EmailAlreadyRegisteredException;
import io.github.robotbino.employeemanager.employee.EmployeeController;
import io.github.robotbino.employeemanager.employee.EmployeeNotFoundException;
import io.github.robotbino.employeemanager.employee.EmployeeService;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.sql.SQLException;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    private final EmployeeService employees = mock(EmployeeService.class);
    private final AuthenticationService auth = mock(AuthenticationService.class);
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new EmployeeController(employees), new AuthenticationController(auth))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void unknownEmployeeIsA404() throws Exception {
        when(employees.findEmployeeById(7L)).thenThrow(new EmployeeNotFoundException(7L));
        expectError(get("/employee/find/7"), 404, "Employee 7 was not found.", "/employee/find/7");
    }

    @Test
    void unexpectedErrorIsA500WithoutInternalDetails() throws Exception {
        when(employees.findAllEmployees()).thenThrow(new IllegalStateException("secret detail"));
        expectError(get("/employee/all"), 500, "Something went wrong on the server. Please try again.", "/employee/all");
        mvc.perform(get("/employee/all")).andExpect(content().string(not(containsString("secret detail"))));
    }

    @Test
    void dataTheDatabaseRejectsIsA400() throws Exception {
        doThrow(new DataIntegrityViolationException("constraint")).when(employees).deleteEmployee(7L);
        expectError(delete("/employee/delete/7"), 400,
                "Some details could not be saved. Check for missing or very long values.", "/employee/delete/7");
    }

    @Test
    void emailAlreadyRegisteredIsA409() throws Exception {
        when(auth.register(any())).thenThrow(new EmailAlreadyRegisteredException());
        expectError(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("{}"),
                409, "An account with this email already exists.", "/api/v1/auth/register");
    }

    @Test
    void uniqueViolationFromTheDatabaseIsA409() throws Exception {
        var cause = new ConstraintViolationException("duplicate", new SQLException(),
                ConstraintViolationException.ConstraintKind.UNIQUE, "email");
        when(auth.register(any())).thenThrow(new DataIntegrityViolationException("duplicate", cause));
        expectError(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("{}"),
                409, "That value is already in use.", "/api/v1/auth/register");
    }

    @Test
    void wrongPasswordIsA401() throws Exception {
        when(auth.authenticate(any())).thenThrow(new BadCredentialsException("Bad credentials"));
        expectError(login(), 401, "Email or password is incorrect.", "/api/v1/auth/authenticate");
    }

    @Test
    void brokenLoginCheckIsA500() throws Exception {
        when(auth.authenticate(any())).thenThrow(new InternalAuthenticationServiceException("database down"));
        expectError(login(), 500, "Something went wrong on the server. Please try again.", "/api/v1/auth/authenticate");
    }

    @Test
    void malformedRequestsAreA400() throws Exception {
        expectError(post("/employee/add").contentType(MediaType.APPLICATION_JSON).content("{oops"),
                400, "Failed to read request", "/employee/add");
        mvc.perform(get("/employee/find/abc")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void wrongMethodIsA405ThatSaysWhy() throws Exception {
        expectError(post("/employee/all"), 405, "Method 'POST' is not supported.", "/employee/all");
    }

    private static RequestBuilder login() {
        return post("/api/v1/auth/authenticate").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"user@example.test\",\"password\":\"wrong\"}");
    }

    private void expectError(RequestBuilder request, int status, String message, String path) throws Exception {
        mvc.perform(request)
                .andExpect(status().is(status))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.message").value(message))
                .andExpect(jsonPath("$.path").value(path))
                .andExpect(jsonPath("$.timestamp").exists());
    }
}
