<?php
declare(strict_types=1);

require_once dirname(__DIR__) . '/src/Http.php';
require_once dirname(__DIR__) . '/src/Database.php';
require_once dirname(__DIR__) . '/src/Auth.php';
require_once dirname(__DIR__) . '/src/Api.php';

header('Access-Control-Allow-Origin: *');
header('Access-Control-Allow-Methods: GET, POST, PUT, DELETE, OPTIONS');
header('Access-Control-Allow-Headers: Authorization, Content-Type');
header('Cache-Control: no-store');

if (($_SERVER['REQUEST_METHOD'] ?? 'GET') === 'OPTIONS') {
    http_response_code(204);
    exit;
}

try {
    $config = require dirname(__DIR__) . '/config.php';
    $database = Database::connect($config);
    $auth = new Auth(
        $database,
        (string) $config['jwt_secret'],
        (int) $config['jwt_expiration_seconds']
    );
    $api = new Api($database, $auth, $config);

    $path = parse_url($_SERVER['REQUEST_URI'] ?? '/', PHP_URL_PATH) ?: '/';
    if (str_starts_with($path, '/api/')) {
        $path = substr($path, 4);
    } elseif ($path === '/api') {
        $path = '/';
    }
    $api->dispatch($_SERVER['REQUEST_METHOD'] ?? 'GET', $path);
} catch (ApiException $error) {
    Http::error($error->status, $error->getMessage());
} catch (Throwable $error) {
    error_log(sprintf(
        'E-Library API error: %s in %s:%d',
        $error->getMessage(),
        $error->getFile(),
        $error->getLine()
    ));
    Http::error(500, 'Internal server error.');
}
