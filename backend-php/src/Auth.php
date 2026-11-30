<?php
declare(strict_types=1);

final class Auth
{
    public function __construct(
        private readonly PDO $db,
        private readonly string $secret,
        private readonly int $expirationSeconds
    ) {
    }

    public function login(array $body): array
    {
        $identifier = trim((string) ($body['identifier'] ?? ''));
        $password = (string) ($body['password'] ?? '');
        if ($identifier === '' || $password === '') {
            throw new ApiException(400, 'Identifier and password are required.');
        }

        $statement = $this->db->prepare(
            'SELECT * FROM users WHERE email = :email OR student_id = :student_id LIMIT 1'
        );
        $statement->execute(['email' => $identifier, 'student_id' => $identifier]);
        $user = $statement->fetch();
        if (!$user || strcasecmp((string) $user['account_status'], 'ACTIVE') !== 0) {
            throw new ApiException(401, 'Invalid identifier or password.');
        }

        $storedPassword = (string) $user['password'];
        $valid = str_starts_with($storedPassword, '$2')
            ? password_verify($password, $storedPassword)
            : hash_equals($storedPassword, $password);
        if (!$valid) {
            throw new ApiException(401, 'Invalid identifier or password.');
        }

        if (!str_starts_with($storedPassword, '$2') || password_needs_rehash($storedPassword, PASSWORD_DEFAULT)) {
            $update = $this->db->prepare('UPDATE users SET password = :password WHERE id = :id');
            $update->execute([
                'password' => password_hash($password, PASSWORD_DEFAULT),
                'id' => $user['id'],
            ]);
        }

        return $this->session($user);
    }

    public function register(array $body): array
    {
        $fullName = trim((string) ($body['fullName'] ?? ''));
        $studentId = trim((string) ($body['studentId'] ?? ''));
        $email = strtolower(trim((string) ($body['email'] ?? '')));
        $password = (string) ($body['password'] ?? '');
        $requestedRole = strtoupper(trim((string) ($body['role'] ?? 'ROLE_STUDENT')));
        $year = strtoupper(trim((string) ($body['yearOfStudy'] ?? '')));

        if ($fullName === '' || $studentId === '' || $email === ''
            || strlen($fullName) > 100 || strlen($studentId) > 50 || strlen($email) > 100
            || strlen($password) < 8 || strlen($password) > 12) {
            throw new ApiException(400, 'Name, ID, and email are required. Passwords must be 8 to 12 characters.');
        }
        if (!in_array($requestedRole, ['ROLE_STUDENT', 'ROLE_STAFF'], true)) {
            throw new ApiException(400, 'Public registration is limited to students and staff.');
        }
        if ($requestedRole === 'ROLE_STUDENT' && !preg_match('/^[0-9]{2}rp[0-9]{5}$/i', $studentId)) {
            throw new ApiException(400, 'Student registration number must use the format 24rp11536 (2 digits, RP, then 5 digits).');
        }
        if (!filter_var($email, FILTER_VALIDATE_EMAIL)) {
            throw new ApiException(400, 'Enter a valid email address.');
        }
        if ($requestedRole === 'ROLE_STUDENT' && !in_array($year, ['Y1', 'Y2', 'Y3', 'Y4'], true)) {
            throw new ApiException(400, 'Select an academic year from Y1 to Y4.');
        }

        $exists = $this->db->prepare(
            'SELECT email, student_id FROM users WHERE email = :email OR student_id = :student_id LIMIT 1'
        );
        $exists->execute(['email' => $email, 'student_id' => $studentId]);
        $existing = $exists->fetch();
        if ($existing) {
            throw new ApiException(
                409,
                strcasecmp((string) $existing['email'], $email) === 0
                    ? 'Email is already registered.'
                    : 'Registration number or staff ID is already registered.'
            );
        }

        $statement = $this->db->prepare(
            'INSERT INTO users (full_name, student_id, email, password, primary_role, department, year_of_study, account_status)
             VALUES (:full_name, :student_id, :email, :password, :primary_role, :department, :year_of_study, "ACTIVE")'
        );
        $role = $requestedRole;
        $yearOfStudy = $role === 'ROLE_STUDENT' ? $year : 'N/A';
        $statement->execute([
            'full_name' => $fullName,
            'student_id' => $studentId,
            'email' => $email,
            'password' => password_hash($password, PASSWORD_DEFAULT),
            'primary_role' => $role,
            'department' => $body['department'] ?? null,
            'year_of_study' => $yearOfStudy,
        ]);

        $user = $this->findById((int) $this->db->lastInsertId());
        return $this->session($user);
    }

    public function requireUser(): array
    {
        $header = $_SERVER['HTTP_AUTHORIZATION'] ?? $_SERVER['REDIRECT_HTTP_AUTHORIZATION'] ?? '';
        if ($header === '' && function_exists('getallheaders')) {
            $headers = getallheaders();
            if (is_array($headers)) {
                foreach ($headers as $name => $value) {
                    if (strcasecmp((string) $name, 'Authorization') === 0) {
                        $header = (string) $value;
                        break;
                    }
                }
            }
        }
        if (!preg_match('/^Bearer\s+(\S+)$/i', $header, $matches)) {
            throw new ApiException(401, 'Authentication required.');
        }

        $claims = $this->verifyToken($matches[1]);
        $statement = $this->db->prepare('SELECT * FROM users WHERE email = :email LIMIT 1');
        $statement->execute(['email' => $claims['sub']]);
        $user = $statement->fetch();
        if (!$user || strcasecmp((string) $user['account_status'], 'ACTIVE') !== 0) {
            throw new ApiException(401, 'Authentication required.');
        }

        return $user;
    }

    public static function publicUser(array $user): array
    {
        return [
            'id' => (int) $user['id'],
            'fullName' => $user['full_name'],
            'studentId' => $user['student_id'],
            'email' => $user['email'],
            'primaryRole' => $user['primary_role'],
            'department' => $user['department'],
            'yearOfStudy' => $user['year_of_study'],
            'accountStatus' => $user['account_status'],
            'createdAt' => $user['created_at'] ?? null,
        ];
    }

    private function session(array $user): array
    {
        $now = time();
        $token = $this->signToken([
            'sub' => $user['email'],
            'role' => $user['primary_role'],
            'iat' => $now,
            'exp' => $now + $this->expirationSeconds,
        ]);

        return [
            'token' => $token,
            'type' => 'Bearer',
            'id' => (int) $user['id'],
            'fullName' => $user['full_name'],
            'studentId' => $user['student_id'],
            'email' => $user['email'],
            'role' => $user['primary_role'],
            'department' => $user['department'],
            'yearOfStudy' => $user['year_of_study'],
        ];
    }

    private function signToken(array $claims): string
    {
        $header = self::base64UrlEncode(json_encode(['alg' => 'HS256', 'typ' => 'JWT'], JSON_THROW_ON_ERROR));
        $payload = self::base64UrlEncode(json_encode($claims, JSON_THROW_ON_ERROR));
        $signature = hash_hmac('sha256', "$header.$payload", $this->secret, true);
        return "$header.$payload." . self::base64UrlEncode($signature);
    }

    private function verifyToken(string $token): array
    {
        $parts = explode('.', $token);
        if (count($parts) !== 3) {
            throw new ApiException(401, 'Authentication required.');
        }

        [$encodedHeader, $encodedPayload, $encodedSignature] = $parts;
        $header = json_decode(self::base64UrlDecode($encodedHeader), true);
        $claims = json_decode(self::base64UrlDecode($encodedPayload), true);
        if (!is_array($header) || ($header['alg'] ?? null) !== 'HS256' || !is_array($claims)) {
            throw new ApiException(401, 'Authentication required.');
        }

        $expected = hash_hmac('sha256', "$encodedHeader.$encodedPayload", $this->secret, true);
        $signature = self::base64UrlDecode($encodedSignature);
        if (!hash_equals($expected, $signature)
            || !isset($claims['sub'], $claims['exp'])
            || !is_string($claims['sub'])
            || (int) $claims['exp'] <= time()) {
            throw new ApiException(401, 'Authentication required.');
        }

        return $claims;
    }

    private function findById(int $id): array
    {
        $statement = $this->db->prepare('SELECT * FROM users WHERE id = :id');
        $statement->execute(['id' => $id]);
        $user = $statement->fetch();
        if (!$user) {
            throw new RuntimeException('The newly created user could not be loaded.');
        }
        return $user;
    }

    private static function base64UrlEncode(string $value): string
    {
        return rtrim(strtr(base64_encode($value), '+/', '-_'), '=');
    }

    private static function base64UrlDecode(string $value): string
    {
        $decoded = base64_decode(strtr($value, '-_', '+/') . str_repeat('=', (4 - strlen($value) % 4) % 4), true);
        if ($decoded === false) {
            throw new ApiException(401, 'Authentication required.');
        }
        return $decoded;
    }
}
