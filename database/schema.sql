-- ====================================================================
-- RP HUYE COLLEGE E-LIBRARY MANAGEMENT SYSTEM
-- MySQL schema; safe to apply without deleting or seeding records
-- Compatible with MySQL 8.0+ / MariaDB / XAMPP
-- ====================================================================

CREATE DATABASE IF NOT EXISTS `rp_huye_elibrary`
CHARACTER SET utf8mb4
COLLATE utf8mb4_unicode_ci;

USE `rp_huye_elibrary`;




-- 1. Table structure for `roles`
CREATE TABLE IF NOT EXISTS `roles` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `name` VARCHAR(50) NOT NULL UNIQUE,
    `description` VARCHAR(255)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 2. Table structure for `users`
CREATE TABLE IF NOT EXISTS `users` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `full_name` VARCHAR(100) NOT NULL,
    `student_id` VARCHAR(50) NOT NULL UNIQUE, -- Serves as Student Reg Number or Staff ID
    `email` VARCHAR(100) NOT NULL UNIQUE,
    `password` VARCHAR(255) NOT NULL, -- BCrypt password hash
    `primary_role` VARCHAR(30) NOT NULL DEFAULT 'ROLE_STUDENT', -- ROLE_STUDENT, ROLE_STAFF, ROLE_LIBRARIAN
    `department` VARCHAR(100) DEFAULT 'Electrical & Electronics Engineering',
    `year_of_study` VARCHAR(20) DEFAULT 'Y2', -- Y1, Y2, Y3, Y4, or N/A
    `account_status` VARCHAR(20) DEFAULT 'ACTIVE', -- ACTIVE, DEACTIVATED, SUSPENDED
    `created_at` TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 3. Table structure for `user_roles`
CREATE TABLE IF NOT EXISTS `user_roles` (
    `user_id` BIGINT NOT NULL,
    `role_id` BIGINT NOT NULL,
    PRIMARY KEY (`user_id`, `role_id`),
    CONSTRAINT `fk_user_roles_user` FOREIGN KEY (`user_id`) REFERENCES `users`(`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_user_roles_role` FOREIGN KEY (`role_id`) REFERENCES `roles`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 4. Table structure for `categories`
CREATE TABLE IF NOT EXISTS `categories` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `name` VARCHAR(50) NOT NULL UNIQUE,
    `description` VARCHAR(255),
    `created_at` TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 5. Table structure for `books` (Books & Document Submissions)
CREATE TABLE IF NOT EXISTS `books` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `isbn` VARCHAR(30) UNIQUE,
    `title` VARCHAR(200) NOT NULL,
    `author` VARCHAR(100) NOT NULL,
    `category_id` BIGINT NOT NULL,
    `publication_year` VARCHAR(10) NOT NULL,
    `publisher` VARCHAR(100) DEFAULT 'RP Huye Press',
    `pages` INT NOT NULL DEFAULT 100,
    `description` TEXT,
    `cover_image_url` VARCHAR(255),
    `document_type` VARCHAR(30) DEFAULT 'TEXTBOOK', -- TEXTBOOK, FINAL_YEAR_PROJECT, CAPSTONE_PROJECT, LECTURE_NOTE
    `access_permission` VARCHAR(30) DEFAULT 'DOWNLOADABLE', -- READ_ONLY, DOWNLOADABLE, DOWNLOAD_ONLY, RESTRICTED
    `target_year` VARCHAR(20) DEFAULT 'ALL', -- ALL, Y1, Y2, Y3, Y4
    `approval_status` VARCHAR(30) DEFAULT 'APPROVED', -- APPROVED, PENDING_APPROVAL, REJECTED
    `submitted_by_user_id` BIGINT NULL,
    `is_digital` BOOLEAN DEFAULT TRUE,
    `is_physical` BOOLEAN DEFAULT TRUE,
    `created_at` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT `fk_books_categories` FOREIGN KEY (`category_id`) REFERENCES `categories`(`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_books_submitter` FOREIGN KEY (`submitted_by_user_id`) REFERENCES `users`(`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 6. Table structure for `book_copies` (Physical Copy Barcode/QR Tracking)
CREATE TABLE IF NOT EXISTS `book_copies` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `book_id` BIGINT NOT NULL,
    `copy_code` VARCHAR(50) NOT NULL UNIQUE,
    `qr_code_data` VARCHAR(255) NOT NULL,
    `status` VARCHAR(20) DEFAULT 'AVAILABLE', -- AVAILABLE, BORROWED, RESERVED, DAMAGED, LOST
    `shelf_location` VARCHAR(50) DEFAULT 'RP Huye Central Library - Shelf A1',
    `created_at` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT `fk_copies_books` FOREIGN KEY (`book_id`) REFERENCES `books`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 7. Table structure for `digital_resources`
CREATE TABLE IF NOT EXISTS `digital_resources` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `book_id` BIGINT NOT NULL UNIQUE,
    `access_type` VARCHAR(30) DEFAULT 'DOWNLOADABLE', -- READ_ONLY, DOWNLOADABLE, DOWNLOAD_ONLY, RESTRICTED
    `file_path` VARCHAR(255) NOT NULL,
    `file_format` VARCHAR(10) DEFAULT 'PDF',
    `file_size` VARCHAR(20) NOT NULL,
    `license_expiry` DATE NULL,
    `created_at` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT `fk_digital_books` FOREIGN KEY (`book_id`) REFERENCES `books`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 8. Table structure for `borrowings`
CREATE TABLE IF NOT EXISTS `borrowings` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `user_id` BIGINT NOT NULL,
    `book_id` BIGINT NOT NULL,
    `book_copy_id` BIGINT NULL,
    `borrow_type` VARCHAR(20) DEFAULT 'PHYSICAL',
    `request_date` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    `approval_date` TIMESTAMP NULL,
    `collection_date` TIMESTAMP NULL,
    `due_date` TIMESTAMP NULL,
    `return_date` TIMESTAMP NULL,
    `status` VARCHAR(20) DEFAULT 'PENDING', -- PENDING, APPROVED, REJECTED, COLLECTED, BORROWED, RETURNED, OVERDUE, CANCELLED
    `approved_by_librarian_id` BIGINT NULL,
    `notes` TEXT,
    CONSTRAINT `fk_borrowings_users` FOREIGN KEY (`user_id`) REFERENCES `users`(`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_borrowings_books` FOREIGN KEY (`book_id`) REFERENCES `books`(`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_borrowings_copies` FOREIGN KEY (`book_copy_id`) REFERENCES `book_copies`(`id`) ON DELETE SET NULL,
    CONSTRAINT `fk_borrowings_librarian` FOREIGN KEY (`approved_by_librarian_id`) REFERENCES `users`(`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 9. Table structure for `reservations`
CREATE TABLE IF NOT EXISTS `reservations` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `user_id` BIGINT NOT NULL,
    `book_id` BIGINT NOT NULL,
    `reservation_date` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    `queue_position` INT DEFAULT 1,
    `status` VARCHAR(20) DEFAULT 'WAITING',
    `collection_deadline` TIMESTAMP NULL,
    CONSTRAINT `fk_reservations_users` FOREIGN KEY (`user_id`) REFERENCES `users`(`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_reservations_books` FOREIGN KEY (`book_id`) REFERENCES `books`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 10. Table structure for `fines`
CREATE TABLE IF NOT EXISTS `fines` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `borrowing_id` BIGINT NOT NULL,
    `user_id` BIGINT NOT NULL,
    `fine_amount` DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    `days_overdue` INT NOT NULL DEFAULT 0,
    `status` VARCHAR(20) DEFAULT 'UNPAID', -- UNPAID, PAID, WAIVED
    `created_at` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT `fk_fines_borrowing` FOREIGN KEY (`borrowing_id`) REFERENCES `borrowings`(`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_fines_user` FOREIGN KEY (`user_id`) REFERENCES `users`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 11. Table structure for `fine_payments`
CREATE TABLE IF NOT EXISTS `fine_payments` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `fine_id` BIGINT NOT NULL,
    `amount_paid` DECIMAL(10,2) NOT NULL,
    `payment_method` VARCHAR(30) DEFAULT 'CASH',
    `payment_date` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    `receipt_number` VARCHAR(50) UNIQUE NOT NULL,
    CONSTRAINT `fk_payments_fines` FOREIGN KEY (`fine_id`) REFERENCES `fines`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 12. Table structure for `bookmarks`
CREATE TABLE IF NOT EXISTS `bookmarks` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `user_id` BIGINT NOT NULL,
    `book_id` BIGINT NOT NULL,
    `created_at` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY `unique_user_book_bookmark` (`user_id`, `book_id`),
    CONSTRAINT `fk_bookmarks_users` FOREIGN KEY (`user_id`) REFERENCES `users`(`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_bookmarks_books` FOREIGN KEY (`book_id`) REFERENCES `books`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 13. Table structure for `reading_history`
CREATE TABLE IF NOT EXISTS `reading_history` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `user_id` BIGINT NOT NULL,
    `book_id` BIGINT NOT NULL,
    `last_page_read` INT DEFAULT 1,
    `completed` BOOLEAN DEFAULT FALSE,
    `last_accessed` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT `fk_history_users` FOREIGN KEY (`user_id`) REFERENCES `users`(`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_history_books` FOREIGN KEY (`book_id`) REFERENCES `books`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 14. Table structure for `notifications`
CREATE TABLE IF NOT EXISTS `notifications` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `user_id` BIGINT NULL,
    `title` VARCHAR(150) NOT NULL,
    `message` TEXT NOT NULL,
    `category` VARCHAR(50) NOT NULL,
    `is_read` BOOLEAN DEFAULT FALSE,
    `created_at` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT `fk_notifications_user` FOREIGN KEY (`user_id`) REFERENCES `users`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 15. Table structure for `reviews`
CREATE TABLE IF NOT EXISTS `reviews` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `user_id` BIGINT NOT NULL,
    `book_id` BIGINT NOT NULL,
    `rating` INT CHECK (rating >= 1 AND rating <= 5),
    `comment` TEXT,
    `created_at` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT `fk_reviews_user` FOREIGN KEY (`user_id`) REFERENCES `users`(`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_reviews_book` FOREIGN KEY (`book_id`) REFERENCES `books`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 16. Table structure for `borrowing_rules`
CREATE TABLE IF NOT EXISTS `borrowing_rules` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `role_name` VARCHAR(30) NOT NULL UNIQUE,
    `max_books_allowed` INT NOT NULL DEFAULT 3,
    `borrow_duration_days` INT NOT NULL DEFAULT 14,
    `max_renewals` INT NOT NULL DEFAULT 2,
    `max_reservations` INT NOT NULL DEFAULT 2,
    `fine_rate_per_day` DECIMAL(10,2) NOT NULL DEFAULT 500.00,
    `collection_deadline_hours` INT NOT NULL DEFAULT 48
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 17. Table structure for `audit_logs`
CREATE TABLE IF NOT EXISTS `audit_logs` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `user_id` BIGINT NULL,
    `action` VARCHAR(100) NOT NULL,
    `details` TEXT,
    `ip_address` VARCHAR(45),
    `timestamp` TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;


-- ====================================================================

-- Schema only: no tables are dropped and no demo records are inserted.
                                                                            ``