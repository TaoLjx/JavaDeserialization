package org.example.crm.model;

public class Customer {
    private Long id;
    private String name;
    private String phone;
    private String email;
    private String company;
    private String level;

    public Customer() {}

    public Customer(Long id, String name, String phone, String email, String company, String level) {
        this.id = id; this.name = name; this.phone = phone;
        this.email = email; this.company = company; this.level = level;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getCompany() { return company; }
    public void setCompany(String company) { this.company = company; }
    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }
}
