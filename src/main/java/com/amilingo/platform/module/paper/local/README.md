# Local academic database

Run `powershell -ExecutionPolicy Bypass -File .\src\main\java\com\amilingo\platform\module\paper\local\start-academic-local.ps1` from the project root. This bypasses PowerShell's script restriction for this process only. The script builds and starts the existing backend with a persistent H2 database at `tmp/academic-local-db/amilingo.mv.db`. It changes no shared application configuration. Stop the server with Ctrl+C; the data remains for the next run. The test `AcademicDatabaseIntegrationTest` uses an isolated in-memory H2 database and rolls its data back.

The login module and the academic modules already use the same Spring datasource. Login data is stored in `users` (`user_id`); academic ownership columns store that same ID. Requests require the existing JWT in `Authorization: Bearer ...` or the `access_token` cookie. The academic controller aspect rejects unauthenticated requests and checks academic record ownership. No second user database or user table is created.

The public gateway base `https://app.szsummer.com/amilingo/api/` is an external proxy path. The backend controllers already use `/api/paper`, `/api/patent`, and `/api/research`; the proxy must forward `/amilingo/api/...` to `/api/...` without duplicating `/api`. This script does not configure that proxy.

The existing application scans all entities and uses Hibernate `ddl-auto: update`, so this local database also contains tables belonging to other modules. Restricting schema creation to only three modules, adding versioned production migrations, or connecting to a colleague's remote MySQL requires shared datasource/bootstrap changes or database access and should be coordinated with that owner. Do not point this dev script at production data.
