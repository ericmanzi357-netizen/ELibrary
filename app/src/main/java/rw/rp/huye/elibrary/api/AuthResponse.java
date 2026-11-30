package rw.rp.huye.elibrary.api;

public class AuthResponse {
    private String token;
    private Long id;
    private String fullName;
    private String studentId;
    private String email;
    private String role;
    private String department;
    private String yearOfStudy;

    public String getToken() { return token; }
    public Long getId() { return id; }
    public String getFullName() { return fullName; }
    public String getStudentId() { return studentId; }
    public String getEmail() { return email; }
    public String getRole() { return role; }
    public String getDepartment() { return department; }
    public String getYearOfStudy() { return yearOfStudy; }
}
