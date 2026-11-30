<?php
declare(strict_types=1);

$localConfigPath = __DIR__ . '/config.local.php';
$localConfig = is_file($localConfigPath) ? require $localConfigPath : [];

if (!is_array($localConfig)) {
    throw new RuntimeException('backend-php/config.local.php must return an array.');
}

$config = array_merge([
    'db_host' => getenv('ELIBRARY_DB_HOST') ?: '127.0.0.1',
    'db_port' => getenv('ELIBRARY_DB_PORT') ?: '3306',
    'db_name' => getenv('ELIBRARY_DB_NAME') ?: 'rp_huye_elibrary',
    'db_user' => getenv('ELIBRARY_DB_USER') ?: 'root',
    'db_password' => getenv('ELIBRARY_DB_PASSWORD') !== false
        ? getenv('ELIBRARY_DB_PASSWORD')
        : '',
    'jwt_secret' => getenv('ELIBRARY_JWT_SECRET') ?: '',
    'jwt_expiration_seconds' => 86400,
    'pdf_storage_dir' => getenv('ELIBRARY_PDF_STORAGE_DIR') ?: __DIR__ . '/storage/pdfs',
], $localConfig);

if (strlen((string) $config['jwt_secret']) < 32) {
    throw new RuntimeException('Set ELIBRARY_JWT_SECRET to at least 32 characters in the local PHP configuration.');
}

return $config;
