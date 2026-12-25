# Connectly feature implementation – merge instructions

This ZIP is a **merge patch** for the existing `Connectly/Backend/connectly` project. It contains only changed/new source files, the updated `chat-test.html`, SQL migrations, and documentation. It deliberately does not replace `application.properties`, because the original file contains local database, Gmail, and JWT credentials.

## Before merging

1. Stop the Connectly server.
2. Back up the `connectly` MySQL database.
3. Back up the existing project folder and the `uploads` folder if it already contains files.
4. Extract this ZIP into the folder that contains your existing `Connectly` directory, keeping the folder structure. Allow new files to be added and existing files to be replaced.

## Database migration – existing database only

Connect to the existing `connectly` database in MySQL Workbench and run the scripts in this exact order, **once only**:

1. `database/migrations/V1__phase_a_message_features.sql`
2. `database/migrations/V2__phase_b_attachments.sql`
3. `database/migrations/V3__phase_c_group_chat.sql`
4. `database/migrations/V4__phase_d_conversation_management.sql`
5. `database/migrations/V5__phase_e_privacy_notifications.sql`
6. `database/migrations/V6__phase_f_advanced_messages.sql`
7. `database/migrations/V7__phase_g_query_indexes.sql`
8. `database/migrations/V8__group_message_recipient_receipts.sql`

These migrations add columns, indexes, and new tables; they do not drop or truncate existing users, conversations, messages, or device sessions. They are manual one-time migrations, not Flyway scripts. Do not run them a second time. Apply them **before the first startup with the updated source**. The project currently uses `spring.jpa.hibernate.ddl-auto=update`; starting the new code before running the SQL may cause Hibernate to create some schema objects first, in which case the matching `ALTER TABLE` statements may report duplicate columns. If that happens, stop and inspect the schema rather than dropping tables.

## Add upload settings

Open your existing `src/main/resources/application.properties` and append the contents of `docs/application-properties-additions.properties`. Do not replace your existing datasource, Gmail, or JWT values.

Uploaded files are stored outside the public static folder at `./uploads/connectly`. The server creates this directory automatically. Do not expose it through a static web route. The ZIP also updates `.gitignore` to keep uploaded files out of Git.

## Build and run

From the existing `connectly` project directory:

```bash
mvn clean test
mvn spring-boot:run
```

Keep the existing server port `8080`. Do not change your database or JWT secrets as part of the merge. If you rotate secrets, update your local properties separately.

## End-to-end test

Open `http://localhost:8080/chat-test.html` in two browser tabs. Log in as two different verified users, with different device IDs. Use the test page controls and `docs/FEATURES-AND-API.md` to test the phases. For microphone recording, use localhost and grant microphone permission. Browser notifications require notification permission and a supported browser.

## Verification status

The modified Java sources were compiled with `javac --release 17` against the dependency JARs bundled in the uploaded project's existing built JAR. The `chat-test.html` JavaScript passed `node --check`, and the page's referenced element IDs were checked for missing/duplicate IDs. The workspace used for this patch does not contain Maven or a running MySQL server, so a fresh Maven test run, Spring application-context startup, SQL execution, and two-account runtime test have **not** been claimed as passed. Run those checks in your Windows project environment after applying the merge and migrations.
