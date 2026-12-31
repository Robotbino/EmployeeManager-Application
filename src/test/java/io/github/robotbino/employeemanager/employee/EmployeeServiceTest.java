package io.github.robotbino.employeemanager.employee;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmployeeServiceTest {

    private final EmployeeRepository repository = mock(EmployeeRepository.class);
    private final EmployeeService service = new EmployeeService(repository);

    @Test
    void updatingAnUnknownEmployeeDoesNotCreateOne() {
        Employee unknown = new Employee();
        unknown.setId(7L);

        assertThrows(EmployeeNotFoundException.class, () -> service.updateEmployee(unknown));
        assertThrows(EmployeeNotFoundException.class, () -> service.updateEmployee(new Employee()));
        verify(repository, never()).save(any());
    }

    @Test
    void deletingAnUnknownEmployeeFails() {
        assertThrows(EmployeeNotFoundException.class, () -> service.deleteEmployee(7L));
        verify(repository, never()).deleteEmployeeById(any());
    }

    @Test
    void updatesAndDeletesAKnownEmployee() {
        when(repository.existsById(7L)).thenReturn(true);
        Employee known = new Employee();
        known.setId(7L);

        service.updateEmployee(known);
        service.deleteEmployee(7L);
        verify(repository).save(known);
        verify(repository).deleteEmployeeById(7L);
    }
}
