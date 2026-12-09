package org.example.model.dao;

import org.example.model.entity.Employee;

import java.sql.ResultSet;
import java.sql.SQLException;

public final class EmployeeDAO extends DAO<Employee> {
    EmployeeDAO(ConnectDB db) {
        super(db, "employees", "SELECT t.* FROM employees t");
    }

    @Override
    Employee lire(ResultSet rs) throws SQLException {
        return new Employee(rs.getInt("id"), rs.getString("login"),
                rs.getString("password"));
    }

    @Override
    public int create(Employee employee) throws SQLException {
        return inserer("INSERT INTO employees (login, password) VALUES (?, ?)",
                employee.login(), employee.password());
    }

    @Override
    public boolean update(Employee employee) throws SQLException {
        return modifier("UPDATE employees SET login = ?, password = ? WHERE id = ?",
                employee.login(), employee.password(), employee.id());
    }
}
