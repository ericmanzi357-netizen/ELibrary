package rw.rp.huye.elibrary.api;

public class AuthRequest {
    private final String identifier;
    private final String password;

    public AuthRequest(String identifier, String password) {
        this.identifier = identifier;
        this.password = password;
    }
}
