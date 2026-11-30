package rw.rp.huye.elibrary.api;

public class UserResponse {
    private Long id;
    private String fullName;
    private String studentId;
    private String email;
    private String primaryRole;
    private String department;
    private String accountStatus;

    public Long getId() { return id; }
    public String getFullName() { return fullName; }
    public String getStudentId() { return studentId; }
    public String getEmail() { return email; }
    public String getPrimaryRole() { return primaryRole; }
    public String getDepartment() { return department; }
    public String getAccountStatus() { return accountStatus; }
}
