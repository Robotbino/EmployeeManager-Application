package io.github.robotbino.employeemanager.employee;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;


@Service
public class EmployeeService {

    private final EmployeeRepository employeeRepository;

    @Autowired
    public EmployeeService(EmployeeRepository employeeRepository) {
        this.employeeRepository = employeeRepository;
    }

    public Employee addEmployee(Employee employee)
    {
        //This is where we set the Random User ID and convert it to a string
        employee.setEmployeeCode(UUID.randomUUID().toString());
        return employeeRepository.save(employee);
    };
    //Returns a list of all the employees
    public List<Employee> findAllEmployees()
    {
        return employeeRepository.findAll();
    }

    //Update Employee records
    public Employee updateEmployee(Employee employee)
    {
        requireExisting(employee.getId());
        return employeeRepository.save(employee);
    }
    //Delete employee records
    @Transactional
    public Employee findEmployeeById(Long id)
    {
        return employeeRepository.findEmployeeById(id)
                .orElseThrow(() -> new EmployeeNotFoundException(id));
    }

    //Delete employee records
    @Transactional
    public void deleteEmployee(Long id){
        requireExisting(id);
        employeeRepository.deleteEmployeeById(id);
    }

    //Gives a clear 404. Otherwise deleting an unknown id reports success and updating one fails with a misleading error
    private void requireExisting(Long id) {
        if (id == null || !employeeRepository.existsById(id)) {
            throw new EmployeeNotFoundException(id);
        }
    }
}
