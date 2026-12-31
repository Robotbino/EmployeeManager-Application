package io.github.robotbino.employeemanager.auth;

import io.github.robotbino.employeemanager.auth.dto.RegisterRequest;
import io.github.robotbino.employeemanager.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthenticationServiceTest {

    private final AuthRepository repository = mock(AuthRepository.class);
    private final JwtService jwtService = mock(JwtService.class);
    private final AuthenticationService service = new AuthenticationService(
            repository, mock(PasswordEncoder.class), jwtService, mock(AuthenticationManager.class));
    private final RegisterRequest request = RegisterRequest.builder().email("user@example.test").password("x").build();

    @Test
    void rejectsAnEmailThatIsAlreadyRegistered() {
        when(repository.existsByEmail("user@example.test")).thenReturn(true);

        assertThrows(EmailAlreadyRegisteredException.class, () -> service.register(request));
        verify(repository, never()).save(any());
    }

    @Test
    void registersANewEmail() {
        when(jwtService.generateToken(any())).thenReturn("token");

        assertEquals("token", service.register(request).getToken());
        verify(repository).save(any());
    }
}
