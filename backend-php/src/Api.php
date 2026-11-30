<?php
declare(strict_types=1);

final class Api
{
    private const MAX_PDF_BYTES = 104857600;

    private float $departmentMatchWeight = 3.5;
    private float $collaborativePeerWeight = 2.0;
    private float $freshnessWeight = 1.5;

    public function __construct(
        private readonly PDO $db,
        private readonly Auth $auth,
        private readonly array $config = []
    ) {
    }

    public function dispatch(string $method, string $path): never
    {
        $path = '/' . trim($path, '/');
        if ($path === '//') {
            $path = '/';
        }

        if ($method === 'POST' && $path === '/auth/login') {
            Http::respond($this->auth->login(Http::body()));
        }
        if ($method === 'POST' && $path === '/auth/register') {
            Http::respond($this->auth->register(Http::body()));
        }

        $user = $this->auth->requireUser();

        if ($method === 'GET' && $path === '/books') {
            Http::respond($this->listBooks($user));
        }
        if ($method === 'GET' && $path === '/books/search') {
            Http::respond($this->searchBooks($user));
        }
        if (preg_match('#^/books/(\d+)/pdf$#', $path, $match)) {
            $bookId = (int) $match[1];
            if ($method === 'GET') {
                $this->streamBookPdf($bookId, $user);
            }
            if ($method === 'POST') {
                $this->requireRole($user, ['ROLE_LIBRARIAN']);
                Http::respond($this->uploadBookPdf($bookId, $_FILES['pdf'] ?? null));
            }
        }
        if (preg_match('#^/books/(\d+)/copies$#', $path, $match) && $method === 'GET') {
            $this->requireRole($user, ['ROLE_LIBRARIAN']);
            Http::respond($this->bookCopies((int) $match[1]));
        }
        if ($path === '/books/pending-approvals' && $method === 'GET') {
            $this->requireRole($user, ['ROLE_LIBRARIAN']);
            Http::respond($this->booksByStatus('PENDING_APPROVAL'));
        }
        if ($path === '/books/my-submissions' && $method === 'GET') {
            $this->requireRole($user, ['ROLE_STUDENT', 'ROLE_STAFF']);
            Http::respond($this->booksSubmittedBy((int) $user['id']));
        }
        if ($path === '/books/submit' && $method === 'POST') {
            $this->requireRole($user, ['ROLE_STUDENT', 'ROLE_STAFF']);
            Http::respond($this->submitDocument(Http::multipartMetadata(), $user, $_FILES['pdf'] ?? null));
        }
        if (preg_match('#^/books/(\d+)/approve$#', $path, $match) && $method === 'POST') {
            $this->requireRole($user, ['ROLE_LIBRARIAN']);
            $this->setBookApproval((int) $match[1], 'APPROVED');
        }
        if (preg_match('#^/books/(\d+)/reject$#', $path, $match) && $method === 'POST') {
            $this->requireRole($user, ['ROLE_LIBRARIAN']);
            $this->setBookApproval((int) $match[1], 'REJECTED');
        }
        if (preg_match('#^/books/(\d+)$#', $path, $match)) {
            $id = (int) $match[1];
            if ($method === 'GET') {
                Http::respond($this->getBook($id, $user));
            }
            if ($method === 'PUT') {
                $this->requireRole($user, ['ROLE_LIBRARIAN']);
                Http::respond($this->updateBook($id, Http::body()));
            }
            if ($method === 'DELETE') {
                $this->requireRole($user, ['ROLE_LIBRARIAN']);
                $this->deleteBook($id);
            }
        }
        if ($method === 'POST' && $path === '/books') {
            $this->requireRole($user, ['ROLE_LIBRARIAN']);
            Http::respond($this->createBook(Http::body()));
        }

        if ($method === 'GET' && $path === '/categories') {
            Http::respond($this->categories());
        }
        if ($method === 'POST' && $path === '/categories') {
            $this->requireRole($user, ['ROLE_LIBRARIAN']);
            Http::respond($this->createCategory(Http::body()));
        }
        if ($method === 'GET' && $path === '/users') {
            $this->requireRole($user, ['ROLE_LIBRARIAN']);
            Http::respond($this->users());
        }
        if (preg_match('#^/users/(\d+)/status$#', $path, $match) && $method === 'PUT') {
            $this->requireRole($user, ['ROLE_LIBRARIAN']);
            Http::respond($this->updateUserStatus((int) $match[1]));
        }
        if ($method === 'GET' && $path === '/dashboard/stats') {
            $this->requireRole($user, ['ROLE_LIBRARIAN']);
            Http::respond($this->dashboardStats());
        }

        if ($method === 'GET' && $path === '/borrowings') {
            $this->requireRole($user, ['ROLE_LIBRARIAN']);
            Http::respond($this->borrowings('SELECT id FROM borrowings ORDER BY id DESC'));
        }
        if (preg_match('#^/borrowings/user/(\d+)$#', $path, $match) && $method === 'GET') {
            $userId = (int) $match[1];
            if ($user['primary_role'] !== 'ROLE_LIBRARIAN' && (int) $user['id'] !== $userId) {
                throw new ApiException(403, 'You may only view your own borrowing history.');
            }
            Http::respond($this->borrowings(
                'SELECT id FROM borrowings WHERE user_id = :user_id ORDER BY id DESC',
                ['user_id' => $userId]
            ));
        }
        if ($method === 'POST' && $path === '/borrowings/request') {
            $this->requireRole($user, ['ROLE_STUDENT', 'ROLE_STAFF']);
            Http::respond($this->requestBorrowing($user));
        }
        if (preg_match('#^/borrowings/(\d+)/approve$#', $path, $match) && $method === 'POST') {
            $this->requireRole($user, ['ROLE_LIBRARIAN']);
            Http::respond($this->approveBorrowing((int) $match[1], $user));
        }
        if ($method === 'POST' && $path === '/borrowings/collect-qr') {
            $this->requireRole($user, ['ROLE_LIBRARIAN']);
            Http::respond($this->collectBook());
        }
        if ($method === 'POST' && $path === '/borrowings/check-overdue') {
            $this->requireRole($user, ['ROLE_LIBRARIAN']);
            Http::respond($this->checkOverdue());
        }
        if (preg_match('#^/borrowings/(\d+)/return$#', $path, $match) && $method === 'POST') {
            Http::respond($this->returnBook((int) $match[1], $user));
        }

        if (preg_match('#^/recommendations/user/(\d+)$#', $path, $match) && $method === 'GET') {
            $userId = (int) $match[1];
            if ($user['primary_role'] !== 'ROLE_LIBRARIAN' && (int) $user['id'] !== $userId) {
                throw new ApiException(403, 'You may only request recommendations for your own account.');
            }
            Http::respond($this->recommendations($userId));
        }
        if ($method === 'GET' && $path === '/recommendations/admin/demand-predictions') {
            $this->requireRole($user, ['ROLE_LIBRARIAN']);
            Http::respond($this->demandPredictions());
        }
        if ($method === 'POST' && $path === '/recommendations/admin/train') {
            $this->requireRole($user, ['ROLE_LIBRARIAN']);
            Http::respond($this->trainModel());
        }

        if (preg_match('#^/bookmarks/(\d+)/(\d+)$#', $path, $match) && $method === 'POST') {
            $userId = (int) $match[1];
            if ($user['primary_role'] !== 'ROLE_LIBRARIAN' && (int) $user['id'] !== $userId) {
                throw new ApiException(403, 'You may only bookmark resources for your own account.');
            }
            $this->addBookmark($userId, (int) $match[2]);
            Http::respond(null, 204);
        }

        throw new ApiException(404, 'Not found.');
    }

    private function listBooks(array $user): array
    {
        $sql = $this->bookSelect()
            . " WHERE b.approval_status = 'APPROVED'"
            . ' AND (:is_librarian = 1 OR (COALESCE(b.access_permission, \'\') <> \'RESTRICTED\''
            . ' AND (b.target_year IS NULL OR b.target_year = \'ALL\' OR :is_student = 0'
            . ' OR b.target_year = :year_of_study))) ORDER BY b.id DESC';
        $statement = $this->db->prepare($sql);
        $statement->execute([
            'is_librarian' => $user['primary_role'] === 'ROLE_LIBRARIAN' ? 1 : 0,
            'is_student' => $user['primary_role'] === 'ROLE_STUDENT' ? 1 : 0,
            'year_of_study' => $user['year_of_study'] ?? '',
        ]);
        return array_map(self::serializeBook(...), $statement->fetchAll());
    }

    private function searchBooks(array $user): array
    {
        $query = trim((string) ($_GET['query'] ?? ''));
        $category = trim((string) ($_GET['category'] ?? ''));
        $sql = $this->bookSelect()
            . " WHERE b.approval_status = 'APPROVED'"
            . ' AND (:is_librarian = 1 OR (COALESCE(b.access_permission, \'\') <> \'RESTRICTED\''
            . ' AND (b.target_year IS NULL OR b.target_year = \'ALL\' OR :is_student = 0'
            . ' OR b.target_year = :year_of_study)))'
            . ' AND (:query = \'\' OR b.title LIKE :title_query OR b.author LIKE :author_query)'
            . ' AND (:category = \'\' OR c.name = :category_name) ORDER BY b.id DESC';
        $statement = $this->db->prepare($sql);
        $statement->execute([
            'is_librarian' => $user['primary_role'] === 'ROLE_LIBRARIAN' ? 1 : 0,
            'is_student' => $user['primary_role'] === 'ROLE_STUDENT' ? 1 : 0,
            'year_of_study' => $user['year_of_study'] ?? '',
            'query' => $query,
            'title_query' => "%$query%",
            'author_query' => "%$query%",
            'category' => $category,
            'category_name' => $category,
        ]);
        return array_map(self::serializeBook(...), $statement->fetchAll());
    }

    private function booksByStatus(string $status): array
    {
        $statement = $this->db->prepare($this->bookSelect() . ' WHERE b.approval_status = :status ORDER BY b.id DESC');
        $statement->execute(['status' => $status]);
        return array_map(self::serializeBook(...), $statement->fetchAll());
    }

    private function booksSubmittedBy(int $userId): array
    {
        $statement = $this->db->prepare(
            $this->bookSelect() . ' WHERE b.submitted_by_user_id = :user_id ORDER BY b.id DESC'
        );
        $statement->execute(['user_id' => $userId]);
        return array_map(self::serializeBook(...), $statement->fetchAll());
    }

    private function getBook(int $id, array $user): array
    {
        $statement = $this->db->prepare($this->bookSelect() . ' WHERE b.id = :id LIMIT 1');
        $statement->execute(['id' => $id]);
        $book = $statement->fetch();
        if (!$book) {
            throw new ApiException(404, 'Not found.');
        }

        $isSubmitter = $book['submitted_by_user_id'] !== null
            && (int) $book['submitted_by_user_id'] === (int) $user['id'];
        if ($user['primary_role'] !== 'ROLE_LIBRARIAN'
            && !($isSubmitter && $book['approval_status'] !== 'APPROVED')
            && ($book['approval_status'] !== 'APPROVED' || !$this->bookIsAccessible($book, $user))) {
            throw new ApiException(403, 'You do not have access to this resource.');
        }

        return self::serializeBook($book);
    }

    private function createBook(array $body, ?array $pdfFile = null): array
    {
        $title = trim((string) ($body['title'] ?? ''));
        $author = trim((string) ($body['author'] ?? ''));
        $categoryName = trim((string) ($body['category'] ?? ''));
        $year = trim((string) ($body['publicationYear'] ?? ''));
        $pages = trim((string) ($body['pages'] ?? '100'));
        if ($title === '' || $author === '' || $categoryName === '' || $year === '' || $pages === '') {
            throw new ApiException(400, 'Title, author, category, publication year, and page count are required.');
        }
        if (!ctype_digit($pages)) {
            throw new ApiException(400, 'Page count must be a whole number.');
        }
        if ((int) $pages < 1) {
            throw new ApiException(400, 'Page count must be positive.');
        }
        $category = $this->categoryByName($categoryName);
        if (!$category) {
            throw new ApiException(400, 'Select an existing category.');
        }

        $statement = $this->db->prepare(
            'INSERT INTO books (isbn, title, author, category_id, publication_year, publisher, pages, description,
                cover_image_url, document_type, access_permission, target_year, approval_status,
                submitted_by_user_id, is_digital, is_physical)
             VALUES (:isbn, :title, :author, :category_id, :publication_year, :publisher, :pages, :description,
                :cover_image_url, :document_type, :access_permission, :target_year, :approval_status,
                :submitted_by_user_id, :is_digital, :is_physical)'
        );
        $statement->execute([
            'isbn' => $body['isbn'] ?? null,
            'title' => $title,
            'author' => $author,
            'category_id' => $category['id'],
            'publication_year' => $year,
            'publisher' => $body['publisher'] ?? 'RP Huye Press',
            'pages' => (int) $pages,
            'description' => $body['description'] ?? null,
            'cover_image_url' => $body['coverImageUrl'] ?? null,
            'document_type' => $body['documentType'] ?? 'TEXTBOOK',
            'access_permission' => $body['accessPermission'] ?? 'READ_ONLY',
            'target_year' => $body['targetYear'] ?? 'ALL',
            'approval_status' => $body['approvalStatus'] ?? 'APPROVED',
            'submitted_by_user_id' => $body['submittedByUserId'] ?? null,
            'is_digital' => $pdfFile !== null || !empty($body['isDigital']) ? 1 : 0,
            'is_physical' => array_key_exists('isPhysical', $body) ? (int) (bool) $body['isPhysical'] : 1,
        ]);
        $id = (int) $this->db->lastInsertId();
        if ($pdfFile !== null) {
            try {
                $this->storeBookPdf($id, $pdfFile, (string) ($body['accessPermission'] ?? 'READ_ONLY'));
            } catch (Throwable $error) {
                $delete = $this->db->prepare('DELETE FROM books WHERE id = :id');
                $delete->execute(['id' => $id]);
                throw $error;
            }
        }
        return $this->bookById($id);
    }

    private function submitDocument(array $body, array $submitter, ?array $pdfFile): array
    {
        if ($pdfFile === null) {
            throw new ApiException(400, 'Select a PDF file before submitting the document.');
        }
        $documentType = strtoupper(trim((string) ($body['documentType'] ?? '')));
        $year = strtoupper((string) ($submitter['year_of_study'] ?? ''));
        if ($submitter['primary_role'] === 'ROLE_STUDENT'
            && in_array($documentType, ['FINAL_YEAR_PROJECT', 'CAPSTONE_PROJECT'], true)) {
            if (in_array($year, ['Y1', 'Y2'], true)) {
                throw new ApiException(400, 'Y1 and Y2 students cannot submit final-year projects.');
            }
            if (($year === 'Y3' && $documentType !== 'FINAL_YEAR_PROJECT')
                || ($year === 'Y4' && $documentType !== 'CAPSTONE_PROJECT')) {
                throw new ApiException(400, 'Y3 students may submit one final-year project; Y4 students may submit one capstone PDF.');
            }

            $statement = $this->db->prepare(
                'SELECT COUNT(*) FROM books WHERE submitted_by_user_id = :user_id AND document_type = :document_type'
            );
            $statement->execute(['user_id' => $submitter['id'], 'document_type' => $documentType]);
            if ((int) $statement->fetchColumn() >= 1) {
                throw new ApiException(400, 'Only one project submission of this type is allowed.');
            }
        }

        $body['documentType'] = $documentType !== '' ? $documentType : 'TEXTBOOK';
        $body['approvalStatus'] = 'PENDING_APPROVAL';
        $body['submittedByUserId'] = (int) $submitter['id'];
        $body['isDigital'] = true;
        $body['isPhysical'] = false;
        return $this->createBook($body, $pdfFile);
    }

    private function uploadBookPdf(int $bookId, ?array $pdfFile): array
    {
        $book = $this->bookById($bookId);
        $this->storeBookPdf($bookId, $pdfFile, (string) $book['accessPermission']);
        return $this->bookById($bookId);
    }

    private function storeBookPdf(int $bookId, ?array $pdfFile, string $accessType): void
    {
        if ($pdfFile === null || !isset($pdfFile['error'], $pdfFile['tmp_name'], $pdfFile['size'])) {
            throw new ApiException(400, 'Select a PDF file to upload.');
        }
        if ((int) $pdfFile['error'] !== UPLOAD_ERR_OK) {
            $message = match ((int) $pdfFile['error']) {
                UPLOAD_ERR_INI_SIZE, UPLOAD_ERR_FORM_SIZE => 'PDF exceeds the 100 MB upload limit.',
                UPLOAD_ERR_NO_FILE => 'Select a PDF file to upload.',
                default => 'The PDF upload did not complete. Please try again.',
            };
            throw new ApiException(400, $message);
        }

        $temporaryPath = (string) $pdfFile['tmp_name'];
        $size = (int) $pdfFile['size'];
        if ($size < 1 || $size > self::MAX_PDF_BYTES) {
            throw new ApiException(400, 'PDF must be between 1 byte and 100 MB.');
        }
        if (!is_uploaded_file($temporaryPath)) {
            throw new ApiException(400, 'The uploaded file could not be verified.');
        }

        $handle = fopen($temporaryPath, 'rb');
        if ($handle === false) {
            throw new ApiException(400, 'The uploaded PDF could not be read.');
        }
        $signature = fread($handle, 5);
        fclose($handle);
        $mimeType = (new finfo(FILEINFO_MIME_TYPE))->file($temporaryPath);
        if ($signature !== '%PDF-' || $mimeType !== 'application/pdf') {
            throw new ApiException(400, 'Only valid PDF files are accepted.');
        }

        $storageDirectory = rtrim((string) $this->config['pdf_storage_dir'], '\\/');
        if (!is_dir($storageDirectory) && !mkdir($storageDirectory, 0700, true) && !is_dir($storageDirectory)) {
            throw new RuntimeException('The private PDF storage directory could not be created.');
        }
        if (!is_writable($storageDirectory)) {
            throw new RuntimeException('The private PDF storage directory is not writable.');
        }

        $storedName = bin2hex(random_bytes(24)) . '.pdf';
        $destination = $storageDirectory . DIRECTORY_SEPARATOR . $storedName;
        if (!move_uploaded_file($temporaryPath, $destination)) {
            throw new RuntimeException('The uploaded PDF could not be moved into private storage.');
        }

        $previous = $this->db->prepare('SELECT file_path FROM digital_resources WHERE book_id = :book_id');
        $previous->execute(['book_id' => $bookId]);
        $previousPath = $previous->fetchColumn();

        try {
            $statement = $this->db->prepare(
                'INSERT INTO digital_resources (book_id, access_type, file_path, file_format, file_size)
                 VALUES (:book_id, :access_type, :file_path, "PDF", :file_size)
                 ON DUPLICATE KEY UPDATE access_type = VALUES(access_type), file_path = VALUES(file_path),
                    file_format = "PDF", file_size = VALUES(file_size)'
            );
            $statement->execute([
                'book_id' => $bookId,
                'access_type' => $accessType,
                'file_path' => $storedName,
                'file_size' => (string) $size,
            ]);
            $update = $this->db->prepare('UPDATE books SET is_digital = 1 WHERE id = :id');
            $update->execute(['id' => $bookId]);
        } catch (Throwable $error) {
            if (is_file($destination)) {
                unlink($destination);
            }
            throw $error;
        }

        if (is_string($previousPath) && $previousPath !== '' && $previousPath !== $storedName) {
            $this->removeStoredPdf($previousPath);
        }
    }

    private function streamBookPdf(int $bookId, array $user): never
    {
        $statement = $this->db->prepare(
            $this->bookSelect() . ' WHERE b.id = :id LIMIT 1'
        );
        $statement->execute(['id' => $bookId]);
        $book = $statement->fetch();
        if (!$book) {
            throw new ApiException(404, 'Not found.');
        }

        $isSubmitter = $book['submitted_by_user_id'] !== null
            && (int) $book['submitted_by_user_id'] === (int) $user['id'];
        if ($book['approval_status'] !== 'APPROVED'
            && !($user['primary_role'] === 'ROLE_LIBRARIAN'
                || ($isSubmitter && $book['approval_status'] === 'PENDING_APPROVAL'))) {
            throw new ApiException(403, 'You do not have access to this document.');
        }
        if (!$this->bookIsAccessible($book, $user)) {
            throw new ApiException(403, 'You do not have access to this document.');
        }

        $mode = strtolower((string) ($_GET['mode'] ?? 'inline'));
        if (!in_array($mode, ['inline', 'download'], true)) {
            throw new ApiException(400, 'PDF mode must be inline or download.');
        }
        $accessType = strtoupper((string) $book['access_permission']);
        if (($mode === 'inline' && $accessType === 'DOWNLOAD_ONLY')
            || ($mode === 'download' && $accessType === 'READ_ONLY')) {
            throw new ApiException(403, 'This document is not available in the requested access mode.');
        }

        $resource = $this->db->prepare(
            'SELECT file_path, file_size FROM digital_resources WHERE book_id = :book_id AND file_format = "PDF"'
        );
        $resource->execute(['book_id' => $bookId]);
        $pdf = $resource->fetch();
        if (!$pdf) {
            throw new ApiException(404, 'No PDF is attached to this resource.');
        }

        $path = $this->storedPdfPath((string) $pdf['file_path']);
        if (!is_file($path) || !is_readable($path)) {
            throw new ApiException(404, 'The stored PDF is unavailable.');
        }

        $filename = preg_replace('/[^A-Za-z0-9._-]+/', '_', (string) $book['title']) ?: 'document';
        if (!str_ends_with(strtolower($filename), '.pdf')) {
            $filename .= '.pdf';
        }
        header('Content-Type: application/pdf');
        header('Content-Length: ' . filesize($path));
        header('Content-Disposition: ' . ($mode === 'inline' ? 'inline' : 'attachment')
            . '; filename="' . $filename . '"');
        header('X-Content-Type-Options: nosniff');
        header('Cache-Control: private, no-store');
        readfile($path);
        exit;
    }

    private function storedPdfPath(string $storedName): string
    {
        if (!preg_match('/^[a-f0-9]{48}\.pdf$/', $storedName)) {
            throw new RuntimeException('A stored PDF path has an invalid format.');
        }
        $storageDirectory = rtrim((string) $this->config['pdf_storage_dir'], '\\/');
        return $storageDirectory . DIRECTORY_SEPARATOR . $storedName;
    }

    private function removeStoredPdf(string $storedName): void
    {
        try {
            $path = $this->storedPdfPath($storedName);
            if (is_file($path) && !unlink($path)) {
                error_log('E-Library could not remove private PDF file: ' . basename($path));
            }
        } catch (Throwable $error) {
            error_log('E-Library could not remove a stored PDF: ' . $error->getMessage());
        }
    }

    private function setBookApproval(int $id, string $status): never
    {
        $statement = $this->db->prepare('SELECT approval_status FROM books WHERE id = :id');
        $statement->execute(['id' => $id]);
        $bookStatus = $statement->fetchColumn();
        if ($bookStatus === false) {
            throw new ApiException(404, 'Not found.');
        }
        if ($bookStatus !== 'PENDING_APPROVAL') {
            throw new ApiException(400, 'Only pending submissions can be ' . strtolower($status) . '.');
        }

        $update = $this->db->prepare('UPDATE books SET approval_status = :status WHERE id = :id');
        $update->execute(['status' => $status, 'id' => $id]);
        Http::respond(
            $status === 'APPROVED'
                ? 'Document submission approved and published to catalog.'
                : 'Document submission rejected.'
        );
    }

    private function updateBook(int $id, array $body): array
    {
        $book = $this->bookById($id);
        $fields = [
            'title' => 'title',
            'author' => 'author',
            'publicationYear' => 'publication_year',
            'description' => 'description',
            'accessPermission' => 'access_permission',
            'targetYear' => 'target_year',
        ];
        $sets = [];
        $params = ['id' => $id];
        foreach ($fields as $key => $column) {
            if (array_key_exists($key, $body) && $body[$key] !== null) {
                $sets[] = "$column = :$key";
                $params[$key] = $body[$key];
            }
        }
        if (isset($body['category'])) {
            $category = $this->categoryByName((string) $body['category']);
            if ($category) {
                $sets[] = 'category_id = :category_id';
                $params['category_id'] = $category['id'];
            }
        }
        if ($sets !== []) {
            $statement = $this->db->prepare('UPDATE books SET ' . implode(', ', $sets) . ' WHERE id = :id');
            $statement->execute($params);
        }
        if (array_key_exists('accessPermission', $body)) {
            $resource = $this->db->prepare(
                'UPDATE digital_resources SET access_type = :access_type WHERE book_id = :book_id'
            );
            $resource->execute([
                'access_type' => $body['accessPermission'],
                'book_id' => $id,
            ]);
        }
        return $this->bookById((int) $book['id']);
    }

    private function deleteBook(int $id): never
    {
        $resource = $this->db->prepare('SELECT file_path FROM digital_resources WHERE book_id = :book_id');
        $resource->execute(['book_id' => $id]);
        $storedName = $resource->fetchColumn();
        $statement = $this->db->prepare('DELETE FROM books WHERE id = :id');
        $statement->execute(['id' => $id]);
        if ($statement->rowCount() === 0) {
            throw new ApiException(404, 'Not found.');
        }
        if (is_string($storedName) && $storedName !== '') {
            $this->removeStoredPdf($storedName);
        }
        Http::respond('Book deleted successfully from MySQL database');
    }

    private function bookCopies(int $bookId): array
    {
        $statement = $this->db->prepare(
            'SELECT id, book_id, copy_code, qr_code_data, status, shelf_location, created_at
             FROM book_copies WHERE book_id = :book_id ORDER BY id'
        );
        $statement->execute(['book_id' => $bookId]);
        return array_map(static fn(array $copy): array => [
            'id' => (int) $copy['id'],
            'book' => ['id' => (int) $copy['book_id']],
            'copyCode' => $copy['copy_code'],
            'qrCodeData' => $copy['qr_code_data'],
            'status' => $copy['status'],
            'shelfLocation' => $copy['shelf_location'],
            'createdAt' => $copy['created_at'],
        ], $statement->fetchAll());
    }

    private function categories(): array
    {
        $statement = $this->db->query('SELECT id, name, description, created_at FROM categories ORDER BY name');
        return array_map(static fn(array $category): array => [
            'id' => (int) $category['id'],
            'name' => $category['name'],
            'description' => $category['description'],
            'createdAt' => $category['created_at'],
        ], $statement->fetchAll());
    }

    private function createCategory(array $body): array
    {
        $name = trim((string) ($body['name'] ?? ''));
        if ($name === '' || strlen($name) > 50) {
            throw new ApiException(400, 'Category name is required and must be 50 characters or fewer.');
        }
        try {
            $statement = $this->db->prepare('INSERT INTO categories (name, description) VALUES (:name, :description)');
            $statement->execute(['name' => $name, 'description' => $body['description'] ?? null]);
        } catch (PDOException $error) {
            if ($error->getCode() === '23000') {
                throw new ApiException(409, 'A category with this name already exists.');
            }
            throw $error;
        }
        $statement = $this->db->prepare('SELECT id, name, description, created_at FROM categories WHERE id = :id');
        $statement->execute(['id' => $this->db->lastInsertId()]);
        $category = $statement->fetch();
        $category['id'] = (int) $category['id'];
        return $category;
    }

    private function users(): array
    {
        $statement = $this->db->query('SELECT * FROM users ORDER BY id DESC');
        return array_map(Auth::publicUser(...), $statement->fetchAll());
    }

    private function updateUserStatus(int $id): array
    {
        $status = strtoupper(trim((string) ($_GET['status'] ?? '')));
        if (!in_array($status, ['ACTIVE', 'DEACTIVATED'], true)) {
            throw new ApiException(400, 'Account status must be ACTIVE or DEACTIVATED.');
        }
        $statement = $this->db->prepare('SELECT * FROM users WHERE id = :id');
        $statement->execute(['id' => $id]);
        $user = $statement->fetch();
        if (!$user) {
            throw new ApiException(404, 'Not found.');
        }
        if ($user['primary_role'] === 'ROLE_LIBRARIAN') {
            throw new ApiException(400, 'The librarian account cannot be deactivated here.');
        }
        $update = $this->db->prepare('UPDATE users SET account_status = :status WHERE id = :id');
        $update->execute(['status' => $status, 'id' => $id]);
        $user['account_status'] = $status;
        return Auth::publicUser($user);
    }

    private function dashboardStats(): array
    {
        $catalog = $this->db->query(
            "SELECT
                COUNT(*) AS approved_books,
                COALESCE(SUM(is_digital = 1), 0) AS digital_books,
                COALESCE(SUM(is_physical = 1), 0) AS physical_titles
             FROM books
             WHERE approval_status = 'APPROVED'"
        )->fetch();
        $copies = $this->db->query(
            "SELECT
                COUNT(*) AS total,
                COALESCE(SUM(bc.status = 'AVAILABLE'), 0) AS available
             FROM book_copies bc
             INNER JOIN books b ON b.id = bc.book_id
             WHERE b.approval_status = 'APPROVED'"
        )->fetch();
        $activeLoans = (int) $this->db->query(
            "SELECT COUNT(*) FROM borrowings WHERE status IN ('COLLECTED', 'BORROWED', 'OVERDUE')"
        )->fetchColumn();
        $pendingSubmissions = (int) $this->db->query(
            "SELECT COUNT(*) FROM books WHERE approval_status = 'PENDING_APPROVAL'"
        )->fetchColumn();
        $digitalResources = (int) $this->db->query(
            "SELECT COUNT(*)
             FROM digital_resources dr
             INNER JOIN books b ON b.id = dr.book_id
             WHERE b.approval_status = 'APPROVED'"
        )->fetchColumn();
        $unpaidFines = (float) $this->db->query(
            "SELECT COALESCE(SUM(GREATEST(f.fine_amount - COALESCE(paid.total_paid, 0), 0)), 0)
             FROM fines f
             LEFT JOIN (
                 SELECT fine_id, SUM(amount_paid) AS total_paid
                 FROM fine_payments
                 GROUP BY fine_id
             ) paid ON paid.fine_id = f.id
             WHERE f.status = 'UNPAID'"
        )->fetchColumn();

        return [
            'totalUsers' => $this->count('users'),
            'totalBooks' => (int) $catalog['approved_books'],
            'digitalBooks' => (int) $catalog['digital_books'],
            'physicalTitles' => (int) $catalog['physical_titles'],
            'digitalResources' => $digitalResources,
            'totalPhysicalCopies' => (int) $copies['total'],
            'availableCopies' => (int) $copies['available'],
            'pendingRequests' => $this->countWhere('borrowings', 'PENDING'),
            'activeReads' => $activeLoans,
            'activeLoans' => $activeLoans,
            'totalCategories' => $this->count('categories'),
            'overdueBooks' => (int) $this->db->query(
                "SELECT COUNT(*) FROM borrowings
                 WHERE status IN ('COLLECTED', 'BORROWED', 'OVERDUE')
                   AND due_date IS NOT NULL AND due_date < NOW()
                   AND return_date IS NULL"
            )->fetchColumn(),
            'pendingSubmissions' => $pendingSubmissions,
            'waitingReservations' => (int) $this->db->query(
                "SELECT COUNT(*) FROM reservations WHERE status = 'WAITING'"
            )->fetchColumn(),
            'unpaidFines' => round($unpaidFines, 2),
            'weeklyCollections' => $this->weeklyCollections(),
            'topBorrowedBooks' => $this->topBorrowedBooks(),
        ];
    }

    private function weeklyCollections(): array
    {
        $statement = $this->db->query(
            'SELECT DATE(collection_date) AS collection_day, COUNT(*) AS total
             FROM borrowings
             WHERE collection_date >= CURRENT_DATE - INTERVAL 6 DAY
               AND collection_date < CURRENT_DATE + INTERVAL 1 DAY
             GROUP BY DATE(collection_date)'
        );
        $counts = [];
        foreach ($statement->fetchAll() as $row) {
            $counts[(string) $row['collection_day']] = (int) $row['total'];
        }

        $days = [];
        $today = new DateTimeImmutable('today');
        for ($offset = 6; $offset >= 0; $offset--) {
            $date = $today->modify("-$offset days");
            $key = $date->format('Y-m-d');
            $days[] = [
                'date' => $key,
                'day' => $date->format('D'),
                'collections' => $counts[$key] ?? 0,
            ];
        }
        return $days;
    }

    private function topBorrowedBooks(): array
    {
        $statement = $this->db->query(
            "SELECT b.id, b.title, COUNT(*) AS borrow_count
             FROM borrowings br
             INNER JOIN books b ON b.id = br.book_id
             WHERE br.collection_date >= CURRENT_DATE - INTERVAL 29 DAY
               AND br.collection_date < CURRENT_DATE + INTERVAL 1 DAY
             GROUP BY b.id, b.title
             ORDER BY borrow_count DESC, b.title ASC
             LIMIT 5"
        );
        return array_map(static fn(array $row): array => [
            'bookId' => (int) $row['id'],
            'title' => $row['title'],
            'collections' => (int) $row['borrow_count'],
        ], $statement->fetchAll());
    }

    private function requestBorrowing(array $user): array
    {
        $body = Http::body();
        $userId = isset($_GET['userId']) ? (int) $_GET['userId'] : (isset($body['userId']) ? (int) $body['userId'] : null);
        $bookId = isset($_GET['bookId']) ? (int) $_GET['bookId'] : (int) ($body['bookId'] ?? 0);
        $borrowType = strtoupper((string) ($_GET['borrowType'] ?? $body['borrowType'] ?? 'PHYSICAL'));
        if ($userId !== null && $userId !== (int) $user['id']) {
            throw new ApiException(403, 'You may only borrow using your own account.');
        }
        if ($borrowType !== 'PHYSICAL') {
            throw new ApiException(400, 'Only physical book borrowing is supported by this request.');
        }

        $book = $this->bookById($bookId);
        if ($book['approvalStatus'] !== 'APPROVED' || !$book['isPhysical']) {
            throw new ApiException(400, 'This physical book is unavailable for borrowing.');
        }

        $statement = $this->db->prepare(
            'INSERT INTO borrowings (user_id, book_id, borrow_type, request_date, status)
             VALUES (:user_id, :book_id, "PHYSICAL", NOW(), "PENDING")'
        );
        $statement->execute(['user_id' => $user['id'], 'book_id' => $bookId]);
        return $this->borrowingById((int) $this->db->lastInsertId());
    }

    private function approveBorrowing(int $id, array $librarian): array
    {
        $this->db->beginTransaction();
        try {
            $statement = $this->db->prepare('SELECT status FROM borrowings WHERE id = :id FOR UPDATE');
            $statement->execute(['id' => $id]);
            $status = $statement->fetchColumn();
            if ($status === false) {
                throw new ApiException(404, 'Not found.');
            }
            if ($status !== 'PENDING') {
                throw new ApiException(400, 'Only pending requests can be approved.');
            }
            $update = $this->db->prepare(
                'UPDATE borrowings SET status = "APPROVED", approval_date = NOW(), approved_by_librarian_id = :librarian_id
                 WHERE id = :id'
            );
            $update->execute(['librarian_id' => $librarian['id'], 'id' => $id]);
            $this->db->commit();
        } catch (Throwable $error) {
            if ($this->db->inTransaction()) {
                $this->db->rollBack();
            }
            throw $error;
        }
        return $this->borrowingById($id);
    }

    private function collectBook(): array
    {
        $qrCodeData = trim((string) ($_GET['qrCodeData'] ?? ''));
        $borrowingId = (int) ($_GET['borrowingId'] ?? 0);
        if ($qrCodeData === '' || $borrowingId < 1) {
            throw new ApiException(400, 'QR code data and borrowing ID are required.');
        }

        $this->db->beginTransaction();
        try {
            $copyStatement = $this->db->prepare(
                'SELECT id, book_id, status FROM book_copies WHERE qr_code_data = :qr_code_data FOR UPDATE'
            );
            $copyStatement->execute(['qr_code_data' => $qrCodeData]);
            $copy = $copyStatement->fetch();
            $borrowStatement = $this->db->prepare(
                'SELECT id, book_id, status FROM borrowings WHERE id = :id FOR UPDATE'
            );
            $borrowStatement->execute(['id' => $borrowingId]);
            $borrowing = $borrowStatement->fetch();
            if (!$copy || !$borrowing) {
                throw new ApiException(400, 'Invalid QR Code or Borrowing ID');
            }
            if ($borrowing['status'] !== 'APPROVED'
                || (int) $borrowing['book_id'] !== (int) $copy['book_id']
                || $copy['status'] !== 'AVAILABLE') {
                throw new ApiException(400, 'The approved request and available copy do not match.');
            }
            $updateCopy = $this->db->prepare('UPDATE book_copies SET status = "BORROWED" WHERE id = :id');
            $updateCopy->execute(['id' => $copy['id']]);
            $updateBorrowing = $this->db->prepare(
                'UPDATE borrowings SET book_copy_id = :copy_id, status = "COLLECTED",
                    collection_date = NOW(), due_date = DATE_ADD(NOW(), INTERVAL 14 DAY)
                 WHERE id = :id'
            );
            $updateBorrowing->execute(['copy_id' => $copy['id'], 'id' => $borrowingId]);
            $this->db->commit();
        } catch (Throwable $error) {
            if ($this->db->inTransaction()) {
                $this->db->rollBack();
            }
            throw $error;
        }
        return $this->borrowingById($borrowingId);
    }

    private function returnBook(int $id, array $requester): array
    {
        $body = Http::body();
        $qrCodeData = trim((string) ($_GET['qrCodeData'] ?? $body['qrCodeData'] ?? ''));
        if ($qrCodeData === '') {
            throw new ApiException(400, 'QR code data is required.');
        }
        $this->db->beginTransaction();
        try {
            $statement = $this->db->prepare(
                'SELECT br.id, br.user_id, br.book_copy_id, br.status, bc.qr_code_data
                 FROM borrowings br LEFT JOIN book_copies bc ON bc.id = br.book_copy_id
                 WHERE br.id = :id FOR UPDATE'
            );
            $statement->execute(['id' => $id]);
            $borrowing = $statement->fetch();
            if (!$borrowing) {
                throw new ApiException(404, 'Not found.');
            }
            if ($requester['primary_role'] !== 'ROLE_LIBRARIAN'
                && (int) $requester['id'] !== (int) $borrowing['user_id']) {
                throw new ApiException(403, 'You may only return your own borrowed books.');
            }
            if (!in_array($borrowing['status'], ['COLLECTED', 'OVERDUE'], true)) {
                throw new ApiException(400, 'Only collected or overdue books can be returned.');
            }
            if ($borrowing['book_copy_id'] === null
                || !hash_equals((string) $borrowing['qr_code_data'], $qrCodeData)) {
                throw new ApiException(400, 'The scanned copy does not match this borrowing.');
            }
            $updateBorrowing = $this->db->prepare(
                'UPDATE borrowings SET status = "RETURNED", return_date = NOW() WHERE id = :id'
            );
            $updateBorrowing->execute(['id' => $id]);
            $updateCopy = $this->db->prepare(
                'UPDATE book_copies SET status = "AVAILABLE" WHERE id = :id'
            );
            $updateCopy->execute(['id' => $borrowing['book_copy_id']]);
            $this->db->commit();
        } catch (Throwable $error) {
            if ($this->db->inTransaction()) {
                $this->db->rollBack();
            }
            throw $error;
        }
        return $this->borrowingById($id);
    }

    private function checkOverdue(): array
    {
        $statement = $this->db->prepare(
            'UPDATE borrowings SET status = "OVERDUE"
             WHERE status = "COLLECTED" AND due_date IS NOT NULL AND due_date < NOW()'
        );
        $statement->execute();
        return [
            'overdueDetected' => $statement->rowCount(),
            'fineCalculation' => 'No fine policy is configured; overdue status only was updated.',
        ];
    }

    private function borrowings(string $sql, array $params = []): array
    {
        $statement = $this->db->prepare($sql);
        $statement->execute($params);
        $rows = $statement->fetchAll();
        return array_map(fn(array $row): array => $this->borrowingById((int) $row['id']), $rows);
    }

    private function borrowingById(int $id): array
    {
        $statement = $this->db->prepare(
            'SELECT br.*, 
                    u.id AS borrower_id, u.full_name AS borrower_name, u.student_id AS borrower_student_id,
                    u.email AS borrower_email, u.primary_role AS borrower_role,
                    u.department AS borrower_department, u.year_of_study AS borrower_year,
                    u.account_status AS borrower_status, u.created_at AS borrower_created,
                    b.isbn AS book_isbn, b.title AS book_title, b.author AS book_author,
                    b.publication_year AS book_year, b.publisher AS book_publisher, b.pages AS book_pages,
                    b.description AS book_description, b.cover_image_url AS book_cover,
                    b.document_type AS book_type, b.access_permission AS book_access,
                    b.target_year AS book_target_year, b.approval_status AS book_approval,
                    b.submitted_by_user_id AS book_submitter, b.is_digital AS book_digital,
                    b.is_physical AS book_physical, c.id AS category_id, c.name AS category_name,
                    c.description AS category_description, bc.copy_code, bc.qr_code_data,
                    bc.status AS copy_status, bc.shelf_location, bc.created_at AS copy_created,
                    librarian.id AS librarian_id, librarian.full_name AS librarian_name,
                    librarian.student_id AS librarian_student_id, librarian.email AS librarian_email,
                    librarian.primary_role AS librarian_role, librarian.department AS librarian_department,
                    librarian.year_of_study AS librarian_year, librarian.account_status AS librarian_status,
                    librarian.created_at AS librarian_created
             FROM borrowings br
             JOIN users u ON u.id = br.user_id
             JOIN books b ON b.id = br.book_id
             LEFT JOIN categories c ON c.id = b.category_id
             LEFT JOIN book_copies bc ON bc.id = br.book_copy_id
             LEFT JOIN users librarian ON librarian.id = br.approved_by_librarian_id
             WHERE br.id = :id'
        );
        $statement->execute(['id' => $id]);
        $row = $statement->fetch();
        if (!$row) {
            throw new ApiException(404, 'Not found.');
        }

        $book = $this->bookFromBorrowingRow($row);
        $user = $this->userFromBorrowingRow($row, 'borrower');
        $copy = $row['book_copy_id'] === null ? null : [
            'id' => (int) $row['book_copy_id'],
            'book' => ['id' => (int) $row['book_id']],
            'copyCode' => $row['copy_code'],
            'qrCodeData' => $row['qr_code_data'],
            'status' => $row['copy_status'],
            'shelfLocation' => $row['shelf_location'],
            'createdAt' => $row['copy_created'],
        ];
        $librarian = $row['approved_by_librarian_id'] === null
            ? null
            : $this->userFromBorrowingRow($row, 'librarian');

        return [
            'id' => (int) $row['id'],
            'user' => $user,
            'book' => $book,
            'bookCopy' => $copy,
            'borrowType' => $row['borrow_type'],
            'requestDate' => $row['request_date'],
            'approvalDate' => $row['approval_date'],
            'collectionDate' => $row['collection_date'],
            'dueDate' => $row['due_date'],
            'returnDate' => $row['return_date'],
            'status' => $row['status'],
            'approvedByLibrarian' => $librarian,
            'notes' => $row['notes'],
        ];
    }

    private function recommendations(int $userId): array
    {
        $userStatement = $this->db->prepare('SELECT * FROM users WHERE id = :id');
        $userStatement->execute(['id' => $userId]);
        $user = $userStatement->fetch();
        if (!$user) {
            return [];
        }
        $books = $this->booksByStatus('APPROVED');
        if ($books === []) {
            return [];
        }
        $interactionStatement = $this->db->prepare(
            'SELECT book_id, COUNT(*) AS borrow_count FROM borrowings GROUP BY book_id'
        );
        $interactionStatement->execute();
        $borrowCounts = [];
        $totalInteractions = 0;
        foreach ($interactionStatement->fetchAll() as $interaction) {
            $borrowCounts[(int) $interaction['book_id']] = (int) $interaction['borrow_count'];
            $totalInteractions += (int) $interaction['borrow_count'];
        }
        if (trim((string) ($user['department'] ?? '')) === '' && $totalInteractions === 0) {
            return [];
        }

        $department = strtolower((string) ($user['department'] ?? ''));
        $scored = [];
        foreach ($books as $book) {
            if (!$this->bookIsAccessible($book, $user)) {
                continue;
            }
            $score = 0.0;
            if ($department !== '' && str_contains(strtolower((string) $book['category']['name']), $department)) {
                $score += $this->departmentMatchWeight;
            }
            $score += (($borrowCounts[$book['id']] ?? 0) * 0.5) * $this->collaborativePeerWeight;
            if ((int) $book['publicationYear'] >= 2023) {
                $score += $this->freshnessWeight;
            }
            $scored[] = ['score' => $score, 'book' => $book];
        }
        usort($scored, static fn(array $a, array $b): int => $b['score'] <=> $a['score']);
        return array_column(array_slice($scored, 0, 4), 'book');
    }

    private function demandPredictions(): array
    {
        $books = $this->booksByStatus('APPROVED');
        $borrowings = $this->db->query('SELECT book_id FROM borrowings')->fetchAll();
        if ($books === [] || $borrowings === []) {
            return [];
        }
        $borrowedCounts = [];
        foreach ($borrowings as $borrowing) {
            $id = (int) $borrowing['book_id'];
            $borrowedCounts[$id] = ($borrowedCounts[$id] ?? 0) + 1;
        }
        $copies = $this->db->query(
            'SELECT book_id, COUNT(*) AS total,
                    SUM(CASE WHEN status = "AVAILABLE" THEN 1 ELSE 0 END) AS available
             FROM book_copies GROUP BY book_id'
        )->fetchAll();
        $copyCounts = [];
        foreach ($copies as $copy) {
            $copyCounts[(int) $copy['book_id']] = [
                'total' => (int) $copy['total'],
                'available' => (int) $copy['available'],
            ];
        }

        $predictions = [];
        foreach ($books as $book) {
            $id = $book['id'];
            $borrowedCount = $borrowedCounts[$id] ?? 0;
            if ($borrowedCount === 0) {
                continue;
            }
            $totalCopies = $copyCounts[$id]['total'] ?? 0;
            $availableCopies = $copyCounts[$id]['available'] ?? 0;
            $score = ($borrowedCount * 1.5) + (($totalCopies - $availableCopies) * 2.0);
            if ($score >= 5.0 || $availableCopies === 0) {
                $status = 'HIGH DEMAND';
                $recommendation = 'Procure +2 additional physical copies for RP Huye Library';
            } elseif ($score >= 2.5) {
                $status = 'MODERATE DEMAND';
                $recommendation = 'Stock levels optimal for current semester enrollment';
            } else {
                $status = 'STABLE DEMAND';
                $recommendation = 'Sufficient physical copies on shelf';
            }
            $predictions[] = [
                'bookId' => $id,
                'title' => $book['title'],
                'author' => $book['author'],
                'totalCopies' => $totalCopies,
                'availableCopies' => $availableCopies,
                'predictedDemandScore' => round($score, 2),
                'demandStatus' => $status,
                'recommendation' => $recommendation,
            ];
        }
        return $predictions;
    }

    private function trainModel(): array
    {
        $totalInteractions = $this->count('borrowings');
        if ($totalInteractions > 50) {
            $this->departmentMatchWeight = 4.0;
            $this->collaborativePeerWeight = 3.0;
        } elseif ($totalInteractions > 10) {
            $this->departmentMatchWeight = 3.8;
            $this->collaborativePeerWeight = 2.5;
        }
        return [
            'status' => 'TRAINING_SUCCESS',
            'trainingSamplesProcessed' => $totalInteractions,
            'learnedDepartmentWeight' => $this->departmentMatchWeight,
            'learnedCollaborativeWeight' => $this->collaborativePeerWeight,
            'timestamp' => (int) (microtime(true) * 1000),
        ];
    }

    private function addBookmark(int $userId, int $bookId): void
    {
        if (!$this->exists('users', $userId) || !$this->exists('books', $bookId)) {
            throw new ApiException(404, 'Not found.');
        }
        $statement = $this->db->prepare(
            'INSERT IGNORE INTO bookmarks (user_id, book_id) VALUES (:user_id, :book_id)'
        );
        $statement->execute(['user_id' => $userId, 'book_id' => $bookId]);
    }

    private function bookById(int $id): array
    {
        $statement = $this->db->prepare($this->bookSelect() . ' WHERE b.id = :id LIMIT 1');
        $statement->execute(['id' => $id]);
        $book = $statement->fetch();
        if (!$book) {
            throw new ApiException(404, 'Not found.');
        }
        return self::serializeBook($book);
    }

    private function bookSelect(): string
    {
        return 'SELECT b.*, c.id AS category_id, c.name AS category_name,
                       c.description AS category_description, dr.file_size AS digital_resource_file_size
                FROM books b LEFT JOIN categories c ON c.id = b.category_id
                LEFT JOIN digital_resources dr ON dr.book_id = b.id AND dr.file_format = "PDF"';
    }

    private function categoryByName(string $name): array|false
    {
        $statement = $this->db->prepare(
            'SELECT id, name, description FROM categories WHERE name = :name LIMIT 1'
        );
        $statement->execute(['name' => $name]);
        return $statement->fetch();
    }

    private function bookIsAccessible(array $book, array $user): bool
    {
        if ($user['primary_role'] === 'ROLE_LIBRARIAN') {
            return true;
        }
        $accessPermission = $book['accessPermission'] ?? $book['access_permission'] ?? null;
        $targetYear = $book['targetYear'] ?? $book['target_year'] ?? null;
        if (strcasecmp((string) $accessPermission, 'RESTRICTED') === 0) {
            return false;
        }
        return $targetYear === null
            || strcasecmp((string) $targetYear, 'ALL') === 0
            || $user['primary_role'] !== 'ROLE_STUDENT'
            || strcasecmp((string) $targetYear, (string) ($user['year_of_study'] ?? '')) === 0;
    }

    private function count(string $table): int
    {
        $allowed = ['users', 'books', 'book_copies', 'categories', 'borrowings'];
        if (!in_array($table, $allowed, true)) {
            throw new LogicException('Unsupported count table.');
        }
        return (int) $this->db->query("SELECT COUNT(*) FROM $table")->fetchColumn();
    }

    private function countWhere(string $table, string $status): int
    {
        if ($table !== 'borrowings') {
            throw new LogicException('Unsupported status count table.');
        }
        $statement = $this->db->prepare('SELECT COUNT(*) FROM borrowings WHERE status = :status');
        $statement->execute(['status' => $status]);
        return (int) $statement->fetchColumn();
    }

    private function exists(string $table, int $id): bool
    {
        if (!in_array($table, ['users', 'books'], true)) {
            throw new LogicException('Unsupported existence check table.');
        }
        $statement = $this->db->prepare("SELECT 1 FROM $table WHERE id = :id");
        $statement->execute(['id' => $id]);
        return $statement->fetchColumn() !== false;
    }

    private function requireRole(array $user, array $roles): void
    {
        if (!in_array($user['primary_role'], $roles, true)) {
            throw new ApiException(403, 'Access denied.');
        }
    }

    private static function serializeBook(array $row): array
    {
        $category = $row['category_id'] === null ? null : [
            'id' => (int) $row['category_id'],
            'name' => $row['category_name'],
            'description' => $row['category_description'],
        ];
        return [
            'id' => (int) $row['id'],
            'isbn' => $row['isbn'],
            'title' => $row['title'],
            'author' => $row['author'],
            'category' => $category,
            'publicationYear' => $row['publication_year'],
            'publisher' => $row['publisher'],
            'pages' => $row['pages'] === null ? null : (int) $row['pages'],
            'description' => $row['description'],
            'coverImageUrl' => $row['cover_image_url'],
            'documentType' => $row['document_type'],
            'accessPermission' => $row['access_permission'],
            'targetYear' => $row['target_year'],
            'approvalStatus' => $row['approval_status'],
            'submittedByUserId' => $row['submitted_by_user_id'] === null ? null : (int) $row['submitted_by_user_id'],
            'isDigital' => (bool) $row['is_digital'],
            'isPhysical' => (bool) $row['is_physical'],
            'hasPdf' => isset($row['digital_resource_file_size']),
            'pdfFileSize' => $row['digital_resource_file_size'] ?? null,
            'pdfUrl' => isset($row['digital_resource_file_size']) ? '/books/' . (int) $row['id'] . '/pdf' : null,
        ];
    }

    private function userFromBorrowingRow(array $row, string $prefix): array
    {
        $id = $prefix === 'borrower' ? $row['borrower_id'] : $row['librarian_id'];
        return [
            'id' => (int) $id,
            'fullName' => $prefix === 'borrower' ? $row['borrower_name'] : $row['librarian_name'],
            'studentId' => $prefix === 'borrower' ? $row['borrower_student_id'] : $row['librarian_student_id'],
            'email' => $prefix === 'borrower' ? $row['borrower_email'] : $row['librarian_email'],
            'primaryRole' => $prefix === 'borrower' ? $row['borrower_role'] : $row['librarian_role'],
            'department' => $prefix === 'borrower' ? $row['borrower_department'] : $row['librarian_department'],
            'yearOfStudy' => $prefix === 'borrower' ? $row['borrower_year'] : $row['librarian_year'],
            'accountStatus' => $prefix === 'borrower' ? $row['borrower_status'] : $row['librarian_status'],
            'createdAt' => $prefix === 'borrower' ? $row['borrower_created'] : $row['librarian_created'],
        ];
    }

    private function bookFromBorrowingRow(array $row): array
    {
        return [
            'id' => (int) $row['book_id'],
            'isbn' => $row['book_isbn'],
            'title' => $row['book_title'],
            'author' => $row['book_author'],
            'category' => $row['category_id'] === null ? null : [
                'id' => (int) $row['category_id'],
                'name' => $row['category_name'],
                'description' => $row['category_description'],
            ],
            'publicationYear' => $row['book_year'],
            'publisher' => $row['book_publisher'],
            'pages' => $row['book_pages'] === null ? null : (int) $row['book_pages'],
            'description' => $row['book_description'],
            'coverImageUrl' => $row['book_cover'],
            'documentType' => $row['book_type'],
            'accessPermission' => $row['book_access'],
            'targetYear' => $row['book_target_year'],
            'approvalStatus' => $row['book_approval'],
            'submittedByUserId' => $row['book_submitter'] === null ? null : (int) $row['book_submitter'],
            'isDigital' => (bool) $row['book_digital'],
            'isPhysical' => (bool) $row['book_physical'],
        ];
    }
}
