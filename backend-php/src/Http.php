<?php
declare(strict_types=1);

final class ApiException extends RuntimeException
{
    public function __construct(
        public readonly int $status,
        string $message
    ) {
        parent::__construct($message);
    }
}

final class Http
{
    public static function body(): array
    {
        $raw = file_get_contents('php://input');
        if ($raw === false || trim($raw) === '') {
            return [];
        }

        try {
            $body = json_decode($raw, true, 512, JSON_THROW_ON_ERROR);
        } catch (JsonException) {
            throw new ApiException(400, 'Request body must be valid JSON.');
        }

        if (!is_array($body)) {
            throw new ApiException(400, 'Request body must be a JSON object.');
        }

        return $body;
    }

    public static function multipartMetadata(): array
    {
        $metadata = $_POST['metadata'] ?? null;
        if (!is_string($metadata) || trim($metadata) === '') {
            $contentLength = (int) ($_SERVER['CONTENT_LENGTH'] ?? 0);
            $postLimit = self::iniSizeInBytes((string) ini_get('post_max_size'));
            if ($contentLength > 0 && $postLimit > 0 && $contentLength > $postLimit) {
                throw new ApiException(413, 'PDF upload request exceeds the configured request-size limit.');
            }
            throw new ApiException(400, 'Multipart request must include JSON metadata.');
        }

        try {
            $body = json_decode($metadata, true, 512, JSON_THROW_ON_ERROR);
        } catch (JsonException) {
            throw new ApiException(400, 'Metadata must be valid JSON.');
        }

        if (!is_array($body)) {
            throw new ApiException(400, 'Metadata must be a JSON object.');
        }

        return $body;
    }

    private static function iniSizeInBytes(string $value): int
    {
        $value = trim($value);
        if ($value === '') {
            return 0;
        }
        $unit = strtolower(substr($value, -1));
        $size = (int) $value;
        return match ($unit) {
            'g' => $size * 1024 * 1024 * 1024,
            'm' => $size * 1024 * 1024,
            'k' => $size * 1024,
            default => $size,
        };
    }

    public static function respond(mixed $data, int $status = 200): never
    {
        http_response_code($status);
        if ($status === 204) {
            exit;
        }

        header('Content-Type: application/json; charset=utf-8');
        echo json_encode($data, JSON_THROW_ON_ERROR | JSON_UNESCAPED_SLASHES | JSON_INVALID_UTF8_SUBSTITUTE);
        exit;
    }

    public static function error(int $status, string $message): never
    {
        http_response_code($status);
        header('Content-Type: text/plain; charset=utf-8');
        echo $message;
        exit;
    }
}
