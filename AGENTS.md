# AGENTS.md

BlueMoon apartment fee management: a web app for the building's management board
(Ban quản trị) to manage apartments, households and residents, and to collect fees.
Only board members log in. Residents are records, not users.

Stack: Spring Boot 3.4 (Java 17, Maven) · React 18 (Create React App, Chakra UI) · MySQL 8.

## Read first

- Architecture, package layout and cross-package rules, request flow, error handling, checklist for a new
  endpoint or module, ERD, API conventions:
  [docs/knowledge-base/02-architecture.md](docs/knowledge-base/02-architecture.md)
  (index: [docs/knowledge-base/README.md](docs/knowledge-base/README.md))
- Scope source of truth: [docs/problem_statement.md](docs/problem_statement.md)
- Frontend work against the API contract:
  [docs/knowledge-base/05-frontend-guide.md](docs/knowledge-base/05-frontend-guide.md)
- Local MySQL setup, migrations, seed data, shared DB and data security:
  [docs/knowledge-base/06-database.md](docs/knowledge-base/06-database.md)

## Commands

Backend (run in `backend/bluemoon/`):

| Task        | Command                                                   |
| ----------- | --------------------------------------------------------- |
| Build       | `./mvnw -q package -DskipTests`                           |
| Test (all)  | `./mvnw test`                                             |
| Test (one)  | `./mvnw test -Dtest=ClassName#methodName`                 |
| Run locally | `./mvnw spring-boot:run -Dspring-boot.run.profiles=local` |

Frontend (run in `frontend/`):

| Task    | Command                                 |
| ------- | --------------------------------------- |
| Install | `npm ci`                                |
| Run     | `npm start`                             |
| Test    | `CI=true npm test -- --passWithNoTests` |
| Build   | `npm run build`                         |

Local config: copy `backend/bluemoon/src/main/resources/application-local.properties.example`
to `application-local.properties` (git-ignored) and fill in the DB password, JWT secret,
and initial admin password (`app.admin.init-password`, required when the DB has no ADMIN).
Local dev DB: one MySQL 8 at `127.0.0.1:3306`, DB `bluemoon_db`, shared by every branch and worktree. Credentials
live outside the repo in `~/.config/bluemoon/db.env` (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`,
`ADMIN_INIT_PASSWORD`, `JWT_SECRET`); fill `application-local.properties` from it and never print the values.
Start MySQL first (`sudo service mysql start`). Details: [docs/knowledge-base/06-database.md](docs/knowledge-base/06-database.md).

## Definition of done

- Backend touched: `./mvnw test` passes.
- Frontend touched: the frontend test and build commands pass.
- State which commands you ran. If you could not run one, say so instead of claiming success.

## Hard rules

- Never commit to `main`. Branch from `main` as `<type>/<be|fe>-<topic>`
  (`feature/`, `fix/`, `refactor/`, `chore/`, `docs/`) and open a PR to `main`.
- Never commit secrets (DB password, JWT secret, admin password).
- Never edit a Flyway migration that is already merged. Add a new one:
  `V<yyyyMMdd>_<n>__<description>.sql`.
- Backend: controllers return DTOs, never entities. Money is integer VND (`long`/`BigDecimal`),
  never `double`. Every non-auth endpoint has `@PreAuthorize`.
- Frontend: call the API only through `src/services/apiConfig.js`.
- An API change follows [docs/knowledge-base/04-api-conventions.md](docs/knowledge-base/04-api-conventions.md)
  and updates the endpoint table in `docs/knowledge-base/modules/<module>.md` in the same PR.
- A change to a module's behavior or schema updates `docs/knowledge-base/modules/<module>.md`
  in the same PR.
- Code, identifiers and commit messages in English; the knowledge base is in Vietnamese.
- Files for git to ignore: If the files are only locally used in a single machine, do not put them in `.gitignore`, instead put them in `.git/info/exclude`. This make sure `.gitignore` is not cluttered with personal notes/agents guides/...
  - This rule applies to both project-level `.gitignore` and directory-level `.gitignore`
  - Some exceptions for this rule are well-known editors/IDEs' configuration folder such as `.idea` and `.vscode`, which might be put in `.gitignore`.
