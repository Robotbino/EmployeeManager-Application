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
        return employeeRepository.save(employee);
    }
    //Delete employee records
    @Transactional
    public Employee findEmployeeById(Long id)
    {
        return employeeRepository.findEmployeeById(id)
                .orElseThrow(() -> new EmployeeNotFoundException("User by id" + id + "was not found"));
    }

    //Delete employee records
    @Transactional
    public void deleteEmployee(Long id){
        employeeRepository.deleteEmployeeById(id);
    }
}
