package org.example.model;

public class User {
    private Long id;
    private String username;
    private String email;
    private String role;
    private String department;

    public User() {}

    public User(Long id, String username, String email, String role, String department) {
        this.id = id;
        this.username = username;
        this.email = email;
        this.role = role;
        this.department = department;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    @Override
    public String toString() {
        return "User{id=" + id + ", username='" + username + "', email='" + email +
               "', role='" + role + "', department='" + department + "'}";
    }
}