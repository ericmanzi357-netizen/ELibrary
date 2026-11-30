<?php
declare(strict_types=1);

require_once dirname(__DIR__) . '/src/Database.php';

$config = require dirname(__DIR__) . '/config.php';
$db = Database::connect($config);

$categories = [
    'Computer Science' => 'Computing and information technology resources.',
    'Engineering' => 'Engineering textbooks and learning resources.',
    'Mathematics' => 'Mathematics and statistics resources.',
    'Research Projects' => 'Student research and final-year projects.',
    'Lecture Notes' => 'Course notes and supplementary learning materials.',
];
$accounts = [
    [
        'name' => 'Demo Student',
        'student_id' => '24rp11536',
        'email' => 'student@demo.elibrary',
        'role' => 'ROLE_STUDENT',
        'department' => 'Computer Science',
        'year' => 'Y2',
    ],
    [
        'name' => 'Demo Staff',
        'student_id' => 'STAFF-DEMO-001',
        'email' => 'staff@demo.elibrary',
        'role' => 'ROLE_STAFF',
        'department' => 'Academic Services',
        'year' => 'N/A',
    ],
    [
        'name' => 'Demo Librarian',
        'student_id' => 'LIB-DEMO-001',
        'email' => 'librarian@demo.elibrary',
        'role' => 'ROLE_LIBRARIAN',
        'department' => 'Library',
        'year' => 'N/A',
    ],
];
$books = [
    [
        'title' => 'DEMO - Computing Fundamentals',
        'category' => 'Computer Science',
        'description' => 'A placeholder computing resource for testing the catalog.',
    ],
    [
        'title' => 'DEMO - Engineering Design',
        'category' => 'Engineering',
        'description' => 'A placeholder engineering resource for testing the catalog.',
    ],
    [
        'title' => 'DEMO - Applied Mathematics',
        'category' => 'Mathematics',
        'description' => 'A placeholder mathematics resource for testing the catalog.',
    ],
    [
        'title' => 'DEMO - Research Project Guide',
        'category' => 'Research Projects',
        'description' => 'A placeholder project resource for testing the catalog.',
    ],
    [
        'title' => 'DEMO - Lecture Notes',
        'category' => 'Lecture Notes',
        'description' => 'A placeholder lecture-notes resource for testing the catalog.',
    ],
];

$added = ['categories' => 0, 'accounts' => 0, 'books' => 0];
$db->beginTransaction();

try {
    $categoryIds = [];
    $findCategory = $db->prepare('SELECT id FROM categories WHERE name = :name LIMIT 1');
    $insertCategory = $db->prepare('INSERT INTO categories (name, description) VALUES (:name, :description)');
    foreach ($categories as $name => $description) {
        $findCategory->execute(['name' => $name]);
        $id = $findCategory->fetchColumn();
        if ($id === false) {
            $insertCategory->execute(['name' => $name, 'description' => $description]);
            $id = $db->lastInsertId();
            $added['categories']++;
        }
        $categoryIds[$name] = (int) $id;
    }

    $findAccount = $db->prepare(
        'SELECT id, email, student_id FROM users WHERE email = :email OR student_id = :student_id'
    );
    $insertAccount = $db->prepare(
        'INSERT INTO users (full_name, student_id, email, password, primary_role, department, year_of_study, account_status)
         VALUES (:full_name, :student_id, :email, :password, :primary_role, :department, :year_of_study, "ACTIVE")'
    );
    foreach ($accounts as $account) {
        $findAccount->execute([
            'email' => $account['email'],
            'student_id' => $account['student_id'],
        ]);
        $matches = $findAccount->fetchAll();
        if ($matches !== []) {
            $sameAccount = count($matches) === 1
                && strcasecmp((string) $matches[0]['email'], $account['email']) === 0
                && strcasecmp((string) $matches[0]['student_id'], $account['student_id']) === 0;
            if (!$sameAccount) {
                throw new RuntimeException(
                    'A demo account email or ID conflicts with an existing user; no existing users were changed.'
                );
            }
            continue;
        }

        $insertAccount->execute([
            'full_name' => $account['name'],
            'student_id' => $account['student_id'],
            'email' => $account['email'],
            'password' => password_hash('Demo1234', PASSWORD_DEFAULT),
            'primary_role' => $account['role'],
            'department' => $account['department'],
            'year_of_study' => $account['year'],
        ]);
        $added['accounts']++;
    }

    $findBook = $db->prepare('SELECT id FROM books WHERE title = :title LIMIT 1');
    $insertBook = $db->prepare(
        'INSERT INTO books (
            title, author, category_id, publication_year, publisher, pages, description,
            document_type, access_permission, target_year, approval_status, is_digital, is_physical
         ) VALUES (
            :title, :author, :category_id, "2026", "Demo Data", 1, :description,
            "TEXTBOOK", "READ_ONLY", "ALL", "APPROVED", 0, 0
         )'
    );
    foreach ($books as $book) {
        $findBook->execute(['title' => $book['title']]);
        if ($findBook->fetchColumn() !== false) {
            continue;
        }

        $insertBook->execute([
            'title' => $book['title'],
            'author' => 'E-Library Demo Team',
            'category_id' => $categoryIds[$book['category']],
            'description' => $book['description'] . ' No PDF or physical copy is attached.',
        ]);
        $added['books']++;
    }

    $db->commit();
    printf(
        "Demo seed complete. Added %d categories, %d accounts, and %d books; existing records were preserved.\n",
        $added['categories'],
        $added['accounts'],
        $added['books']
    );
} catch (Throwable $error) {
    if ($db->inTransaction()) {
        $db->rollBack();
    }
    fwrite(STDERR, 'Demo seed failed: ' . $error->getMessage() . PHP_EOL);
    exit(1);
}
