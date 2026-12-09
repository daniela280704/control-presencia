package software.ulpgc.presence.infrastructure.adapter.out.persistence.sqlite;

import software.ulpgc.presence.application.port.out.EmployeeRepository;
import software.ulpgc.presence.domain.model.Employee;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SqliteEmployeeRepository implements EmployeeRepository {

    private final SqliteConnectionProvider connectionProvider;

    public SqliteEmployeeRepository(SqliteConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    @Override
    public Employee save(Employee employee) {
        String sql = """
                INSERT INTO employees (id, code, full_name, department, work_center, role, active)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    code = excluded.code,
                    full_name = excluded.full_name,
                    department = excluded.department,
                    work_center = excluded.work_center,
                    role = excluded.role,
                    active = excluded.active
                """;
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, employee.id());
            ps.setString(2, employee.code());
            ps.setString(3, employee.fullName());
            ps.setString(4, employee.department());
            ps.setString(5, employee.workCenter());
            ps.setString(6, employee.role());
            ps.setInt(7, employee.active() ? 1 : 0);
            ps.executeUpdate();
            return employee;
        } catch (SQLException e) {
            throw new IllegalStateException("Error guardando empleado en SQLite: " + employee.id(), e);
        }
    }

    @Override
    public Optional<Employee> findById(String id) {
        String sql = "SELECT id, code, full_name, department, work_center, role, active FROM employees WHERE id = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Error consultando empleado por id: " + id, e);
        }
    }

    @Override
    public Optional<Employee> findByCode(String code) {
        String sql = "SELECT id, code, full_name, department, work_center, role, active FROM employees WHERE UPPER(code) = UPPER(?)";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Error consultando empleado por código: " + code, e);
        }
    }

    @Override
    public List<Employee> findAll() {
        String sql = "SELECT id, code, full_name, department, work_center, role, active FROM employees ORDER BY code ASC";
        List<Employee> list = new ArrayList<>();
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(map(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Error listando empleados.", e);
        }
    }

    private Employee map(ResultSet rs) throws SQLException {
        return new Employee(
                rs.getString("id"),
                rs.getString("code"),
                rs.getString("full_name"),
                rs.getString("department"),
                rs.getString("work_center"),
                rs.getString("role"),
                rs.getInt("active") == 1
        );
    }
}
