# RoomMate Connect – Development Progress

**Project:** Smart roommate matching and accommodation discovery platform (final-year project)
**Repository:** https://github.com/ritubalamaharana/roommate-connect
**Stack:** Java 21, Spring Boot 4.1.2 (Spring Security 7, Hibernate 7), MySQL 8.0.46, Maven wrapper; frontend React + Vite + Tailwind (not started)
**Team:** Backend – Ritu (Developer 1) | Frontend – Arpit (Developer 2)
**Current phase:** Phase 3 – Accommodation Listings (Module 4 done, Module 5 next)

---

## Module status
Numbering follows the project brief (13 modules). Module 0 is project setup and is not one of the 13.

| # | Module | Status |
|---|---|---|
| 0 | Project Setup | Backend DONE. Frontend skeleton deferred |
| 1 | Authentication and Authorization | DONE and tested |
| 2 | User Profile Management | DONE and tested |
| 3 | Roommate Preferences | DONE and tested (built together with Module 2) |
| 4 | Property Management | DONE and tested |
| 5 | Property Search and Filtering | Pending (next) |
| 6 | Roommate Matching Algorithm | Pending |
| 7 | Connection Requests | Pending |
| 8 | Roommate Group Management | Pending |
| 9 | Real-time Messaging | Pending |
| 10 | Notifications | Pending |
| 11 | Property Visit Management | Pending |
| 12 | Property Owner Dashboard | Pending |
| 13 | Admin Dashboard | Pending |

Completed: 4 of 13 modules on the backend. Frontend: 0 of 17 screens.

---

## Database tables created (10)

| Table | Key columns and rules |
|---|---|
| users | id, full_name, email (unique, stored lowercase), password_hash (BCrypt), account_status (ACTIVE/SUSPENDED), email_verified, created_at |
| user_roles | user_id, role; unique (user_id, role). Roles: SEEKER, TENANT, OWNER, ADMIN |
| verification_tokens | user_id, token (unique), expires_at, used |
| refresh_tokens | user_id, token_hash (unique, SHA-256), expires_at, revoked |
| user_profiles | user_id (unique), occupation, bio, preferred_city, preferred_locality, monthly_budget_min/max, move_in_date, accommodation_type, profile_visibility, show_in_recommendations, created_at, updated_at; index on (preferred_city, preferred_locality) |
| roommate_preferences | user_id (unique), cleanliness, noise, social, smoking, food, sharing (all optional) |
| properties | owner_id, title, description, city, locality, approximate_address, latitude, longitude, monthly_rent, deposit, property_type, availability_status, verification_status, available_from, created_at, updated_at, deleted_at; indexes on (city, locality), monthly_rent, owner_id, availability_status |
| rooms | property_id, room_type, total_beds, available_beds, monthly_rent_per_bed, status |
| property_images | property_id, image_url, public_id (Cloudinary), display_order |
| property_amenities | property_id, amenity |

Still to create: roommate_matches, connection_requests, roommate_groups, group_members, group_invitations, conversations, conversation_members, messages, visit_requests, notifications, reports, user_blocks, and a locality-adjacency table for matching.

---

## API endpoints implemented (base path /api/v1)

| Method | Path | Access |
|---|---|---|
| GET | /health | public |
| POST | /auth/register | public |
| POST | /auth/login | public |
| POST | /auth/refresh | public (needs refresh token) |
| POST | /auth/logout | public (needs refresh token) |
| POST | /auth/verify-email | public (needs email token) |
| POST | /auth/resend-verification | public |
| GET | /auth/me | authenticated |
| POST | /auth/roles | authenticated (adds TENANT or OWNER; never ADMIN) |
| GET | /profiles/me | authenticated (own full profile) |
| PUT | /profiles/me | authenticated (replaces profile) |
| GET | /profiles/preferences | authenticated |
| PUT | /profiles/preferences | authenticated (replaces answers) |
| GET | /profiles/{userId} | authenticated (public view, respects visibility) |
| POST | /properties | OWNER or TENANT role (checked in database) and verified email |
| GET | /properties/{id} | authenticated (hidden listings return 404) |
| GET | /properties/my-listings | authenticated (own listings) |
| PUT | /properties/{id} | owner only (replaces content) |
| DELETE | /properties/{id} | owner only (soft delete) |
| PATCH | /properties/{id}/availability | owner only |
| POST | /properties/{id}/images | owner only (multipart, key "file") |
| DELETE | /properties/{id}/images/{imageId} | owner only |
| any | /admin/** | ADMIN role (no controllers yet) |

Response shape for every endpoint: `{ success, message, data, timestamp }`.

---

## Architectural decisions

**General**
- Monorepo: /backend and /frontend. Layered packages: config, controller, service, repository, entity, dto, security, websocket, exception.
- DTOs only at the API; entities are never returned. Money uses BigDecimal (DECIMAL 10,2). Timestamps are stored in UTC.
- Secrets (DB password, JWT secret, Cloudinary credentials) live only in the gitignored `application-local.properties`; the committed `.example` file holds placeholders.
- Spring Boot 4.1.x chosen: 3.5.x is out of open-source support and 4.0 ends in December 2026.
- ddl-auto=update during development (must be revisited before deployment).
- SecurityConfig: specific rules first, `anyRequest().authenticated()` always last. A new public endpoint must be added above it.
- hibernate `default_batch_fetch_size=20` avoids one query per listing for rooms and images.

**Authentication**
- JWT through Spring's built-in resource server (Nimbus), HS256. Access token 30 minutes. Claims: sub (user id), email, roles.
- Refresh tokens are random, stored only as a SHA-256 hash, rotated on every use. Reuse of a revoked token revokes all tokens of that user.
- 401 means not authenticated; 403 means no permission or suspended. Both return JSON.
- Login gives the same error for an unknown email and a wrong password. Email is lowercased everywhere. ADMIN can never be chosen or added through the API.
- Email verification is a console stub for now. Login does not require a verified email; publishing a listing does.

**Ownership and privacy**
- The user id always comes from the token, never from the URL or body.
- ActiveUserService is the one place that checks that a user exists and is not suspended.
- Public profile view never includes email, account status, timestamps or privacy settings. Hidden, missing, suspended and unfilled profiles all return the same 404.
- CONNECTIONS_ONLY visibility behaves like HIDDEN until Module 7 exists.
- Lifestyle options describe living habits only; the food option is a kitchen rule. No protected characteristics are used for matching.

**Properties**
- Listing rights come from the DATABASE roles, not the token, so a newly added role works at once.
- Delete is soft (deleted_at) so later visit requests and reports stay valid.
- A listing is visible to others only when AVAILABLE or FILLED, not REJECTED, and its owner is ACTIVE; otherwise 404.
- availability_status is set by the owner. verification_status is set only by an administrator (Module 13). Editing or changing photos turns VERIFIED back to UNVERIFIED.
- Every listing response carries a plain-language verification note. No listing is called safe or guaranteed. Only an approximate address is stored and shown.
- Images: the file type is read from the file's first bytes (JPEG, PNG, WEBP), at most 5 MB and 10 photos per listing. Only ImageStorageService talks to Cloudinary.

---

## Known issues and pending work
- No rate limiting on login or resend-verification.
- The [EMAIL STUB] log line must be replaced by a real email sender and removed before deployment, because the link is a credential.
- Tokens of suspended users still pass the JWT filter for up to 30 minutes; services re-check the account status in the database.
- Role changes made by SQL apply to the token only after the next login (up to 30 minutes).
- Access tokens stay valid after logout until they expire.
- No cleanup job for expired refresh and verification tokens.
- Admin accounts are created by SQL only.
- City and locality are compared case-sensitively until the matching module handles it.
- Listing photos stay in Cloudinary after a listing is soft-deleted.
- No endpoint to reorder photos (the first photo is the cover).
- Two simultaneous uploads could exceed the 10-photo limit by one (very unlikely).
- Availability changes do not send notifications yet (Module 10).
- Test class is still named BackendApplicationTests.
- Not confirmed by a test: the 413 response for a file over 5 MB.
- No automated tests yet (planned: unit tests for the matching algorithm).
- Frontend not started. Arpit needs an API contract sheet when frontend work begins.

---

## Testing status
- Modules 0 to 4: manual tests with Postman passed (reported by the developer).
- Automated tests: none yet.
- Frontend: not started.

---

## How to run (backend)
1. Create the MySQL database `roommate_connect` and user `roommate_user`.
2. In `backend/src/main/resources`, copy `application-local.properties.example` to `application-local.properties` and fill in: DB password, `app.jwt.secret` (at least 32 random characters), and the three Cloudinary values.
3. `cd backend`, then `mvnw spring-boot:run` (Windows) or `./mvnw spring-boot:run`.
4. Check http://localhost:8080/api/v1/health

## Git workflow
- Branches: `main` (stable), `develop` (integration), `feature/<name>` (work).
- Commit format: `type(scope): description` (feat, fix, chore, docs, refactor, test).
- Merge a finished and tested module into `develop` with `--no-ff`, then into `main`.
- Before every push: `git status` and `git ls-files | findstr "application-local"` must show only the `.example` file.

## Next steps
1. Module 5: GET /properties with filters (city, locality, budget, property type, move-in date, facilities), sorting (rent, relevance) and pagination.
2. Module 6: roommate matching algorithm (weights 30/25/15/15/15), as a separate service with unit tests.
3. Module 7 onward: connections, groups, messaging, notifications, visits, dashboards.
4. Frontend with Arpit, starting from an API contract sheet.