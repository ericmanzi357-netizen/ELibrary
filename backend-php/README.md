# E-Library PHP API

The API uses the existing `rp_huye_elibrary` MySQL database and preserves the Android app's `/api` route contract. It requires PHP 8.1+ with `pdo_mysql`, `openssl`, and `fileinfo`.

## Local configuration

Create `config.local.php` from `config.local.example.php`, set the database connection details, and replace the example JWT secret with a random value of at least 32 characters. This local file is ignored by Git and must not be committed.

## Local smoke test

From the project root, run the API with PHP's built-in server:

```powershell
C:\xampp\php\php.exe -S 0.0.0.0:8081 -t backend-php\public backend-php\public\index.php
```

Send requests to `http://127.0.0.1:8081/api/...` with JSON bodies and, for protected routes, an `Authorization: Bearer <token>` header. The API does not expose MySQL to Android; Apache/PHP connects to MySQL server-side.

## Optional demo data

Run `C:\xampp\php\php.exe backend-php\bin\seed-demo.php` from the project root to add missing demo categories, accounts, and books. It never resets or modifies existing accounts, passwords, categories, or books. Demo accounts created by the script use password `Demo1234`.

## Run with XAMPP

Start **MySQL** from the XAMPP Control Panel, then run the PHP built-in server command above. It serves this project's API on port `8081` and connects to the existing `rp_huye_elibrary` database through PDO. Do not expose MySQL to the phone.

The Android debug build uses `elibraryApiBaseUrl` from the root `gradle.properties`; the configured host is network-specific and may need updating when the PC changes networks. For a USB-connected phone, set the app URL to `http://127.0.0.1:8081/api/` and keep the `adb reverse tcp:8081 tcp:8081` mapping active. For Wi-Fi, use the PC's current Wi-Fi IPv4 address in the form `http://<PC-Wi-Fi-IPv4>:8081/api/` and allow inbound port `8081` through the firewall for the phone. Rebuild and reinstall the Android app after changing the Gradle property, or enter the address on onboarding page two and tap **API URL**.

See the repository-root `SYSTEM_DOCUMENTATION.md` for the system architecture, role workflows, API reference, data model, local setup, security notes, and troubleshooting.

If Wi-Fi returns "No route to host", the phone cannot reach the PC over that network (for example, because of firewall rules or Wi-Fi client isolation). Use the USB reverse route above or connect both devices to a network that permits device-to-device traffic.

Before signing in, swipe to the second onboarding page and tap **API URL** to change the server address. The editor accepts an IP/host with an optional port or a complete API URL. Use **Test** to check connectivity and **Save** to apply it immediately; the selected URL persists across app launches.

There is no unauthenticated health route. To verify both the API and database, send a `POST` to `http://127.0.0.1:8081/api/auth/login` with JSON fields `identifier` (email or ID) and `password`, or use the app sign-in screen. Do not share the returned bearer token. Keep `config.local.php` and database credentials out of version control.

## PDF uploads, reading, and downloads

PDF files are uploaded through the authenticated PHP API, validated as PDFs, and stored privately in `backend-php/storage/pdfs` (or the path set with `ELIBRARY_PDF_STORAGE_DIR`). Only generated filenames are stored in the existing `digital_resources` table; files are not served directly from Apache's public directory. The Android app streams uploads instead of loading entire PDFs into memory.

The maximum PDF size is **100 MB**. Set the active PHP configuration's `upload_max_filesize` to `100M` and `post_max_size` to at least `110M`, then restart the PHP server. Use `php --ini` to locate the configuration used by the PHP executable serving the API. Allow sufficient execution time and request-body limits for large transfers. The Android file-transfer client uses longer timeouts than normal API calls. The API also validates the file size, PDF signature, authenticated role, document approval status, student year restrictions, and read/download permission.

Student and staff submissions use `POST /api/books/submit` with multipart parts named `metadata` (JSON) and `pdf`. Librarians can attach or replace a PDF with `POST /api/books/{id}/pdf`. Authenticated clients retrieve a PDF from `GET /api/books/{id}/pdf?mode=inline` or `?mode=download`; the API applies access rules and returns an inline or attachment response. The Android reader caches the PDF privately and renders pages with Android's `PdfRenderer`; downloads are saved to the device's Downloads folder.
