# RP Huye College E-Library System Documentation

## 1. Purpose and scope

RP Huye College E-Library is an Android application backed by a PHP REST API and a MySQL-compatible database. It supports a searchable digital catalog, PDF reading and downloads, student/staff document submissions, librarian review, and physical-copy circulation workflows.

This document describes the current implementation in this project. The Android app is the client; the PHP API owns authentication, role checks, catalog/submission rules, and database access. PDF files are stored separately from MySQL in private server-side storage.

## 2. Technology and runtime

| Component | Implementation |
|---|---|
| Android client | Java, Android Gradle Plugin 9.2.1, Gradle 9.4.1 wrapper |
| Android SDK | Compile/target SDK 36; minimum SDK 24; Java 11 source compatibility |
| Android UI/network | AndroidX, Material Components, Retrofit 2.11, Gson, OkHttp, Glide 4.16 |
| API | PHP 8.1+; PDO; `pdo_mysql`, `openssl`, and `fileinfo` extensions |
| Database | MySQL 8+ or compatible MariaDB/XAMPP instance; database name `rp_huye_elibrary` by default |
| PDF storage | Private files under `backend-php/storage/pdfs` by default |
| API prefix | `/api/` |

Important project directories:

```text
app/src/main/java/rw/rp/huye/elibrary/
  activities/     App screens and role-specific workflows
  adapters/       RecyclerView and onboarding adapters
  api/            Retrofit services, API models, URL and PDF helpers
  fragments/       Home, Explore, My Library, Notifications, Profile
  models/         Client-side domain models
  repository/     Session, catalog, reading history, notification state
  utils/          Search, recommendations, PDF covers and assistant logic
backend-php/
  public/         API entry point and web-server routing
  src/            Authentication, database connection, HTTP and API logic
  bin/            Optional demo-data seeder
  storage/pdfs/   Private uploaded PDF storage
database/schema.sql
                Database schema (creates tables without dropping data)
```

## 3. Architecture and request flow

1. `SplashActivity` initializes the configured API endpoint and routes first-time users through onboarding, then to login.
2. `LoginActivity` or `RegisterActivity` calls the API through `RetrofitClient` and `ApiService`.
3. On successful sign-in, the client stores the account ID, role, profile fields, and bearer token in private Android preferences. `RetrofitClient` adds `Authorization: Bearer <token>` to subsequent API requests.
4. The PHP front controller (`backend-php/public/index.php`) normalizes the `/api` path, loads configuration, opens a PDO connection, authenticates protected requests, and dispatches to `Api`.
5. API queries and updates are made against `rp_huye_elibrary`. PHP validates roles and resource access before returning catalog data or streaming a PDF.
6. The app maps API response objects to its `Book`, `BorrowingResponse`, and other UI models. Catalog responses are held in the in-memory `BookRepository`; durable device-only state is kept in Android private preferences and Android `DownloadManager`.

The Android application does not connect directly to MySQL. Keep MySQL private to the server and expose only the API port to client devices.

## 4. Account roles and capabilities

The API uses `ROLE_STUDENT`, `ROLE_STAFF`, and `ROLE_LIBRARIAN`. Public registration permits only student or staff; librarian accounts must be provisioned by an administrator or the database operator.

| Capability | Student | Staff | Librarian |
|---|:---:|:---:|:---:|
| Browse and search approved catalog resources | Yes | Yes | Yes |
| Read/download PDFs subject to resource permissions | Yes | Yes | Yes |
| Save/bookmark resources | Yes | Yes | Yes |
| Submit an academic document | Year-specific project rules | Yes | No |
| View own submission status | Yes | Yes | N/A |
| Review and approve/reject submissions | No | No | Yes |
| Manage books, categories, users, and dashboard | No | No | Yes |
| Request a physical book | Yes | Yes | No |
| Approve requests and manage circulation desk | No | No | Yes |

Student registration IDs use the format `NNrpNNNNN` (for example `24rp11536`) and require a year from Y1 to Y4. Public registration passwords must be 8–12 characters. Staff and student registration require a unique email and ID. The app’s login screen also checks that the selected account type matches the returned API role.

## 5. Main application workflows

### Catalog and resource access

- Explore loads approved resources from `GET /api/books`, then applies text/category filtering locally to the loaded list. The API also exposes `GET /api/books/search` for API clients.
- Resource cards, details, and submission/notification cards can display a server-provided cover image URL.
- Access permission values include `READ_ONLY`, `DOWNLOADABLE`, `DOWNLOAD_ONLY`, and `RESTRICTED`. The API controls whether the caller can read or download; a client-side UI choice does not override server permissions.
- Student year restrictions are checked by the API for approved resources when a resource specifies a target year.

### PDF reading and downloads

- PDFs are uploaded as multipart data and streamed to private server storage. The database stores a generated storage filename and resource metadata, not a public URL to the PDF file.
- Inline reading downloads/caches the PDF in app-private storage and renders pages with Android `PdfRenderer`.
- Download mode returns an attachment handled by Android `DownloadManager`; My Library counts only downloads that DownloadManager reports as completed.
- The API validates the upload error state, 1-byte-to-100-MB file size, uploaded-file status, PDF signature, and MIME type.
- Normal API calls and file transfers use separate OkHttp clients; the file-transfer client has longer timeouts for large PDFs.

### Student/staff submissions and review

1. A student or staff member submits a title, author, existing category, metadata, document type, and PDF through Profile -> Submit Academic Document.
2. The API sets the submitter from the authenticated account (it does not trust a client-supplied submitter ID) and sets status to `PENDING_APPROVAL`.
3. Staff and students can see their own current submissions in My Library -> Submissions and Notifications.
4. Librarians review the pending queue in the librarian dashboard. The PDF can be reviewed before approval or rejection.
5. Approval changes status to `APPROVED` and makes the resource eligible for the public catalog. Rejection changes it to `REJECTED`. Only pending submissions can be decided.
6. On the next refresh/open of the student/staff status screens, the current server status is displayed.

For student final-year projects, Y1/Y2 cannot submit final-year/capstone projects; Y3 may submit one `FINAL_YEAR_PROJECT`, and Y4 may submit one `CAPSTONE_PROJECT`. Staff may submit documents without those student project restrictions. The UI offers document types; the API is the authority for permission and duplicate-project checks.

### My Library

- **Saved** uses the app's local bookmark ID set. The API also supports adding a bookmark, but this client list is backed by local preferences.
- **Recent Reading** records book IDs when the reader opens a PDF. Page progress and the recent list are stored on that device, keyed by local user ID.
- **Downloaded** is built from recorded Android DownloadManager IDs, and only successful downloads are shown.
- Reading/download history is device-local, not synchronized to the PHP database. The history list is capped at 50 entries.
- **Submissions** is visible to staff and shows that user's live submission records and approval statuses.

### Notifications

- On opening or refreshing Notifications, the app requests borrowing records and either the current user's submission list or the librarian's pending approvals.
- Submission states are shown as pending, approved, or rejected. Borrowing states include pending, approved, collected, and overdue notices.
- Dismissal/clear actions are stored locally per user; they hide matching items on that device and do not delete server records or change a submission/borrowing.
- The custom targeted-announcement repository is also local Android preference storage. This implementation does not provide Firebase push notifications or a server-backed announcements API.

### Smart Assistant and recommendations

- `LibraryAssistant` is an on-device rules/FAQ and catalog-matching helper, not a hosted generative-AI service.
- It gives short answers to common library, submission, and reading questions; searches catalog title/author/category/description and returns up to three matches; and can show a few department-oriented recommendations.
- It intentionally does not invent unconfigured library hours or contact information.
- The backend also exposes recommendation endpoints; these are distinct from the local assistant answer logic.

### Physical circulation

The PHP API includes a physical-copy borrowing workflow: a student/staff user requests a book, a librarian approves the request, an approved copy is collected with a QR value, and the copy can later be returned. The server validates borrowing status and copy/QR relationships and uses database transactions for approval, collection, and return updates.

## 6. API reference

All paths below are relative to `/api`. Except for `POST /auth/login` and `POST /auth/register`, routes require a valid `Authorization: Bearer <JWT>` header. Role and ownership checks are enforced server-side. JSON request bodies use camelCase where applicable. Successful responses are JSON except for PDF streaming and `204 No Content` operations.

| Method and path | Access | Purpose |
|---|---|---|
| `POST /auth/login` | Public | Sign in with `identifier` (email or ID) and `password`; returns a bearer token and session profile. |
| `POST /auth/register` | Public | Register a student or staff account; public registration cannot create a librarian. |
| `GET /books` | Any authenticated user | List approved catalog resources visible to the caller. |
| `GET /books/search?query=...&category=...` | Any authenticated user | Search the accessible catalog. |
| `GET /books/{id}` | Authenticated; access filtered | Fetch one book; librarian and submitter visibility rules apply. |
| `POST /books` | Librarian | Create/publish catalog metadata. |
| `PUT /books/{id}` | Librarian | Update catalog metadata. |
| `DELETE /books/{id}` | Librarian | Delete a book and remove its associated stored PDF. |
| `GET /books/{id}/pdf?mode=inline\|download` | Authenticated; access filtered | Stream the PDF if status, role, target year, and read/download permission permit it. |
| `POST /books/{id}/pdf` | Librarian | Attach or replace a PDF for a book. Multipart field: `pdf`. |
| `GET /books/{id}/copies` | Librarian | List physical copies for a book. |
| `POST /books/submit` | Student or staff | Submit metadata and PDF. Multipart fields: `metadata` (JSON) and `pdf`. |
| `GET /books/my-submissions` | Student or staff | List the authenticated user's own submissions and live statuses. |
| `GET /books/pending-approvals` | Librarian | List submissions awaiting review. |
| `POST /books/{id}/approve` | Librarian | Approve a pending submission and publish it. |
| `POST /books/{id}/reject` | Librarian | Reject a pending submission. |
| `GET /categories` | Any authenticated user | List catalog categories. |
| `POST /categories` | Librarian | Create a category. |
| `GET /users` | Librarian | List user accounts. |
| `PUT /users/{id}/status?status=ACTIVE\|DEACTIVATED` | Librarian | Change an account's active status. |
| `GET /dashboard/stats` | Librarian | Return catalog, borrowing, copy, submission, reservation, and fine summary counts. |
| `GET /borrowings` | Librarian | List borrowing records. |
| `GET /borrowings/user/{userId}` | Librarian or that user | List borrowing history, with user ownership enforced. |
| `POST /borrowings/request?bookId=...&borrowType=...` | Student or staff | Request a physical book. |
| `POST /borrowings/{id}/approve` | Librarian | Approve a pending borrowing. |
| `POST /borrowings/collect-qr?qrCodeData=...&borrowingId=...` | Librarian | Match an approved borrowing to an available physical copy and record collection. |
| `POST /borrowings/{id}/return?qrCodeData=...` | Librarian or borrowing owner | Return a collected/overdue copy after QR validation. |
| `POST /borrowings/check-overdue` | Librarian | Run the overdue update workflow. |
| `GET /recommendations/user/{userId}` | Librarian or that user | Get recommendations for an account. |
| `GET /recommendations/admin/demand-predictions` | Librarian | Get catalog demand predictions. |
| `POST /recommendations/admin/train` | Librarian | Trigger backend recommendation-model training. |
| `POST /bookmarks/{userId}/{bookId}` | Librarian or that user | Add a bookmark; returns 204. |

Errors use an HTTP status code and a plain-text message. Typical statuses are 400 for invalid input or state, 401 for missing/invalid/expired authentication, 403 for denied role/resource access, 404 for an unknown route or record, 409 for duplicate registration data, 413 for a request exceeding upload configuration, and 500 for an internal server error. Detailed server errors are logged server-side and are not returned to the client.

## 7. Data model

The schema is in `database/schema.sql`. It creates database `rp_huye_elibrary` and uses InnoDB foreign keys. It is schema-only: it does not drop tables or insert demo data.

| Table | Responsibility |
|---|---|
| `users`, `roles`, `user_roles` | User identities and role assignments; `users.primary_role` is used by current API authorization. |
| `categories` | Catalog categories. |
| `books` | Catalog metadata and submitted-document records, submitter ID, document type, access and approval status. |
| `digital_resources` | PDF storage filename, format, access type, size, and optional license expiry. |
| `book_copies` | Individual physical copy identifiers, QR values, shelf locations, and availability state. |
| `borrowings` | Request, approval, collection, due, and return lifecycle. |
| `reservations` | Reservation queue data. |
| `fines`, `fine_payments` | Fine balances and payments. |
| `bookmarks`, `reading_history` | Server-side schema for saved/reading data; the Android reading-history implementation currently stores its tracking locally. |
| `notifications` | Notification schema; current app notifications are assembled from live status APIs and local preferences rather than a server notification API. |
| `reviews` | Book rating/comment data. |
| `borrowing_rules` | Configurable circulation policy values. |
| `audit_logs` | Audit-event schema. |

Book approval values used by the app/API are `PENDING_APPROVAL`, `APPROVED`, and `REJECTED`. Borrowing states include `PENDING`, `APPROVED`, `COLLECTED`, `BORROWED`, `RETURNED`, `OVERDUE`, and `CANCELLED`. Database rows and private PDF files are separate backup responsibilities.

## 8. Local setup and configuration

### Prerequisites

- Android Studio with a compatible JDK and Android SDK Platform 36.
- XAMPP or another PHP 8.1+ installation with `pdo_mysql`, `openssl`, and `fileinfo` enabled.
- MySQL/MariaDB running with the `rp_huye_elibrary` schema and valid application data.
- For a phone test, Android debugging enabled and USB debugging authorized, or phone and host on a network that permits client-to-host traffic.

### Configure the backend

1. Start MySQL and create/import the schema if the database is not already provisioned:

   ```powershell
   Get-Content -Raw database\schema.sql | & 'C:\xampp\mysql\bin\mysql.exe' -u root -p
   ```

   Choose the correct MySQL executable/user for the local installation. Back up an existing database before any schema/data maintenance.

2. Create `backend-php/config.local.php` from `backend-php/config.local.example.php`. Set `db_host`, `db_port`, `db_name`, `db_user`, `db_password`, and a unique random `jwt_secret` of at least 32 characters. This local file is ignored and must never be committed or shared.

   The same settings can be supplied through `ELIBRARY_DB_HOST`, `ELIBRARY_DB_PORT`, `ELIBRARY_DB_NAME`, `ELIBRARY_DB_USER`, `ELIBRARY_DB_PASSWORD`, `ELIBRARY_JWT_SECRET`, and `ELIBRARY_PDF_STORAGE_DIR`. The local PHP array overrides environment defaults.

3. Start the project's API from the repository root:

   ```powershell
   C:\xampp\php\php.exe -S 0.0.0.0:8081 -t backend-php\public backend-php\public\index.php
   ```

   Replace the PHP executable path if XAMPP is installed elsewhere. The command-line server remains active in that terminal. Use the PHP executable actually serving the API when checking PHP extensions and `php.ini`.

4. For PDF transfers, configure PHP `upload_max_filesize=100M` and `post_max_size` to at least `110M`; ensure request execution time is long enough for the server and transfer speed. Find the active configuration with:

   ```powershell
   C:\xampp\php\php.exe --ini
   ```

   Restart the PHP server after changing configuration. Keep `backend-php/storage/pdfs` (or the configured storage directory) non-public and writable by the PHP process.

### Configure the Android API address

- The build-time value is `elibraryApiBaseUrl` in the root `gradle.properties`; if absent, `app/build.gradle.kts` has a fallback.
- At the time this documentation was prepared, the workspace property is `http://192.168.52.221:8081/api/`. This is a private, network-dependent IP and may stop working when the host joins a different network.
- Alternatively, before sign-in, open onboarding page two and use **API URL** to enter a host, host plus port, or full HTTP(S) API URL. Use **Test** and then **Save**. This choice is saved on the device and overrides the build-time URL.
- The base path should point to `/api/`. URL normalization adds `http://` if no scheme is entered and adds `/api/` if only a host/root is supplied.

**USB-connected phone (recommended for local development):**

```powershell
$adb = Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe'
& $adb reverse tcp:8081 tcp:8081
```

Use `http://127.0.0.1:8081/api/` as the app base URL while the reverse mapping is active. Re-run `adb reverse` after reconnecting/rebooting the device. Confirm with `adb reverse --list`.

**Wi-Fi phone:**

Use `http://<host-computer-Wi-Fi-IPv4>:8081/api/`. The computer must listen on the network interface, the phone and computer must have a route to one another, and the firewall must allow inbound TCP 8081. Guest Wi-Fi or client isolation may block traffic even when both devices have Internet access. Do not expose MySQL.

The current Android manifest allows cleartext HTTP for local development. Use HTTPS with a trusted certificate and production deployment configuration before sending credentials over untrusted networks.

### Optional demo data

Run this from the repository root only if demo data is useful:

```powershell
C:\xampp\php\php.exe backend-php\bin\seed-demo.php
```

The seeder adds missing sample categories, accounts, and placeholder books; it does not reset or overwrite existing rows. It aborts on conflicting demo identity data. Newly created demo accounts use `Demo1234`; change/remove demo credentials before any shared or deployed use. The seeder does not create a librarian if an account conflict prevents seeding.

## 9. Build, test, and install

From the project root:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

The debug APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Install on a connected/authorized device:

```powershell
$adb = Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe'
& $adb install -r app\build\outputs\apk\debug\app-debug.apk
```

Unit tests are under `app/src/test`; Android instrumentation tests are configured through the AndroidX test runner. For the PHP entry point, lint touched PHP files with the configured PHP executable, for example:

```powershell
C:\xampp\php\php.exe -l backend-php\src\Api.php
```

The Android release build currently disables code shrinking/minification. Configure application signing and production API settings before distributing a release APK; the local debug APK is not a production release.

## 10. Security, privacy, and operations

- Use a unique high-entropy JWT secret (32+ characters minimum) and keep it outside version control. The API uses HS256 bearer tokens with a 24-hour default lifetime.
- User passwords are hashed with PHP's `password_hash`; login verifies the hash and migrates legacy plaintext database values to a hash when such a login succeeds. Ensure existing database credentials are migrated and protected.
- Use role/ownership checks in the PHP API as the authority; the Android UI alone is not an access-control boundary.
- Use HTTPS for deployed environments. The current Android app explicitly permits HTTP and the development API command binds to `0.0.0.0`; do not expose this development configuration directly to the public Internet.
- Keep uploaded PDFs in private storage. Restrict filesystem permissions, limit server access, protect backups, and do not place uploaded PDFs under a public static web root.
- Back up MySQL and the PDF storage directory together on a schedule. Test restore procedures and retention before production.
- The API sets no-store response caching and logs internal exception details server-side while returning generic 500 messages.
- Android session tokens and local activity state are private app data. Logging out clears the app session; uninstalling the app removes device-local saved/read/dismissed state and cached PDFs.
- The current schema contains reservations, fines, payments, reviews, notifications, and audit-log tables, but not every table has an exposed API/client workflow. Do not assume a schema table by itself means the feature is operational.

## 11. Troubleshooting

| Symptom | Checks and remediation |
|---|---|
| App cannot connect | Confirm the PHP server is running on port 8081, MySQL is running, `config.local.php` is valid, and the app base URL is correct. Test the URL from the host first. |
| USB device cannot reach `127.0.0.1` | Run `adb devices`, authorize the device, run `adb reverse tcp:8081 tcp:8081`, and confirm `adb reverse --list`. |
| Wi-Fi reports “No route to host” or times out | Verify the host's current Wi-Fi IPv4, firewall inbound TCP 8081, network profile, phone/host subnet and Wi-Fi client isolation. Use USB reverse if device-to-device routing is unavailable. |
| HTTP 401 | Sign in again; confirm the bearer token is attached and the account is active. Tokens expire after the configured lifetime. |
| HTTP 403 | The authenticated account may lack the required role, may not own the requested record, or may not have the requested PDF access mode/year permission. |
| HTTP 404 for a PDF | Confirm the resource has an attached PDF and its generated private file exists and is readable. |
| PDF upload rejected or truncated | Verify PHP upload extensions and active `php.ini`; set `upload_max_filesize=100M`, `post_max_size>=110M`, adequate execution time, and writable private storage. |
| API returns generic HTTP 500 | Check the PHP server error log and database connectivity. The response intentionally does not disclose internal exception details. |
| API URL Test passes but login fails | A connectivity check does not validate account credentials or the selected account role. Check the API response, account status, identifier, and chosen role. |
| Submission status appears unchanged | Reopen/pull-refresh the staff Notifications or My Library screens. Status is fetched from the API on refresh; it is not pushed instantly. |

## 12. Known implementation boundaries

- The app has no server push mechanism; status notifications refresh from the API when screens load or refresh.
- Targeted custom announcements, dismissed notification keys, bookmarks shown in My Library, reading history, page progress, and download tracking have device-local storage components and are not a complete cross-device synchronization service.
- The Smart Assistant's FAQ/catalog matching runs locally and is not connected to a third-party language model.
- The backend schema is broader than the currently exposed Android/API features. Consult `backend-php/src/Api.php` and `app/src/main/java/rw/rp/huye/elibrary/api/ApiService.java` before treating a database table or proposed feature as implemented.
- Direct Wi-Fi reachability depends on the active network and firewall. The USB ADB reverse route is the reliable local-development alternative when available.

## 13. Source-of-truth files

- Android build and dependencies: `app/build.gradle.kts`, `gradle/libs.versions.toml`, `gradle/wrapper/gradle-wrapper.properties`
- API endpoint and HTTP clients: `ApiEndpoint.java`, `RetrofitClient.java`, `ApiService.java`
- Android catalog/session: `BookRepository.java`, `BookResponse.java`, `Book.java`
- Staff status and notifications: `LibraryFragment.java`, `NotificationsFragment.java`, `PendingSubmissionsActivity.java`
- PHP route authorization/business rules: `backend-php/src/Api.php`, `backend-php/src/Auth.php`
- PHP startup/configuration: `backend-php/public/index.php`, `backend-php/config.php`, `backend-php/config.local.example.php`
- Database model: `database/schema.sql`
- API and network setup notes: `backend-php/README.md`
