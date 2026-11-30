package rw.rp.huye.elibrary.api;

public class SignupRequest {
    private final String fullName;
    private final String studentId;
    private final String email;
    private final String password;
    private final String role;
    private final String yearOfStudy;

    public SignupRequest(String fullName, String studentId, String email, String password,
                         String role, String yearOfStudy) {
        this.fullName = fullName;
        this.studentId = studentId;
        this.email = email;
        this.password = password;
        this.role = role;
        this.yearOfStudy = yearOfStudy;
    }
}
