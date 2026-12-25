# Collaborative Workspace Platform

A production-grade, multi-tenant collaboration platform for team project management and task organization. Built with modern distributed architecture principles: **React 18 + JavaScript (JSX) + Vite** frontend, **Java 21 + Spring Boot 3.x** secure backend, and **Supabase PostgreSQL** with Row-Level Security (RLS).

This is a complete Trello/Notion-inspired clone demonstrating:
- Stateless JWT authentication via Supabase
- Cryptographic token validation in Spring Security
- Database-layer access control (Row-Level Security)
- Real-time Kanban board drag-and-drop UI
- Production-ready error handling and audit logging

## 🏗️ Architecture Overview

```
┌─────────────────────┐
│   React Frontend    │  (Vite + JavaScript + Supabase Auth)
│  ├─ Auth Context    │
│  ├─ Board/Task Mgmt │
│  └─ API Interceptor │
└──────────┬──────────┘
           │ JWT Token in Authorization header
           ▼
┌──────────────────────────────┐
│  Spring Boot Backend         │  (Java 21 + Spring Security)
│  ├─ SupabaseJwtFilter        │  (Token validation + claims extraction)
│  ├─ SecurityConfig           │  (CORS + filter chain registration)
│  ├─ WorkspaceController      │  (Protected REST endpoints)
│  └─ JPA Repositories         │  (PostgreSQL entity mapping)
└──────────┬───────────────────┘
           │ JDBC with auth.uid() context
           ▼
┌──────────────────────────────────┐
│  Supabase PostgreSQL             │
│  ├─ Custom RLS Policies          │  (Row-level access enforcement)
│  ├─ Audit Triggers (PL/pgSQL)    │  (Tamper-resistant logging)
│  └─ B-Tree Indexes               │  (Optimized query performance)
└──────────────────────────────────┘
```

## 📁 Project Structure

```
workspace-platform/
├── .gitignore                          # Comprehensive ignore patterns
├── README.md                           # This file
│
├── database/
│   ├── migrations/
│   │   ├── 001_initial_schema.sql     # Tables, enums, indexes
│   │   └── 004_audit_log_workspace.sql # Audit workspace scope (existing databases)
│   ├── rls/
│   │   └── 002_rls_policies.sql       # Row-level security rules
│   └── triggers/
│       └── 003_audit_trigger.sql      # Audit logging automation
│
├── backend/                            # Java 21 + Spring Boot 3.x
│   ├── pom.xml                        # Maven dependencies (JJWT, Spring Security, PostgreSQL)
│   ├── src/main/java/com/workspace/app/
│   │   ├── WorkspaceApplication.java
│   │   ├── config/
│   │   │   └── SecurityConfig.java         # Spring Security + CORS
│   │   ├── controller/
│   │   │   └── WorkspaceController.java    # REST endpoints
│   │   ├── security/
│   │   │   └── SupabaseJwtFilter.java      # JWT extraction & validation
│   │   ├── service/
│   │   ├── repository/
│   │   ├── model/
│   │   └── dto/
│   └── src/main/resources/
│       └── application.properties    # Database & JWT configuration
│
└── frontend/                           # React 18 + JavaScript + Vite
    ├── package.json                   # NPM dependencies
    ├── vite.config.js                 # Vite build configuration
    ├── index.html                     # Entry HTML
    ├── .env                           # Local environment variables (GITIGNORED)
    ├── .env.example                   # Template for environment setup
    └── src/
        ├── main.jsx                   # React entry point
        ├── index.css                  # Global styles
        ├── App.jsx                    # Root component
        ├── components/
        │   ├── auth/
        │   │   └── LoginForm.jsx
        │   ├── board/
        │   │   └── KanbanBoard.jsx
        │   └── workspace/
        │       └── WorkspaceList.jsx
        ├── hooks/
        │   └── useWorkspaces.js
        ├── services/
        │   └── api.js                 # Authenticated HTTP client + JWT interception
        ├── context/
        │   └── AuthContext.jsx
        └── supabaseClient.js          # Supabase singleton instance
```

## 🔐 Security Architecture

### Authentication Flow
```
Browser                  Supabase Auth          Java API             PostgreSQL
  │                           │                     │                     │
  │──── signIn(email,pwd) ───►│                     │                     │
  │◄─── access_token (JWT) ───│                     │                     │
  │                           │                     │                     │
  │──── GET /api/workspaces ──────────────────────►│                     │
  │     Authorization: Bearer <JWT>                 │                     │
  │                           │   SupabaseJwtFilter │                     │
  │                           │   validates JWT sig │                     │
  │                           │   extracts user UUID│                     │
  │                           │   sets SecurityCtx  │                     │
  │                           │                     │──── SELECT * ──────►│
  │                           │                     │     (RLS checks     │
  │                           │                     │      auth.uid())    │
  │◄── 200 OK [workspaces] ───────────────────────│◄─── filtered rows ───│
```

### Authorization Layers
| Layer | Mechanism | Benefit |
|-------|-----------|---------|
| **Database** | Row-Level Security (RLS) | Even SQL injection cannot access unauthorized rows |
| **Backend** | Spring Security `@PreAuthorize` | Prevents controller logic bugs |
| **Frontend** | React Context + conditional rendering | Better UX (no 403 errors) |

### Data Protection Measures
- **Secrets Management**: Never commit `.env` files; all secrets loaded from environment variables.
- **Audit Logging**: PL/pgSQL triggers log every task/board mutation to `audit_logs` table.
- **CORS Protection**: Requests only accepted from configured frontend origins.
- **CSRF Prevention**: Disabled (stateless JWT architecture has no session cookies).
- **Token Validation**: Every request re-validates JWT signature server-side.

## 🚀 Quick Start

### Prerequisites
- **Java 21** installed (Spring Boot 3.x requirement)
- **Node.js 18+** and npm 8+
- **Supabase** project with PostgreSQL database
- **Maven** (typically bundled with Java IDEs)

### 1️⃣ Database Setup (Supabase)

1. Go to [https://supabase.com](https://supabase.com) and create a new project.
2. Copy your **Project URL** and **anon API Key** from Settings → API.
3. Copy your **JWT Secret** from Settings → API → JWT Secret.
4. Open the **SQL Editor** in your Supabase dashboard.
5. Execute the three migration scripts in order:
   - First: `database/migrations/001_initial_schema.sql`
   - Then: `database/rls/002_rls_policies.sql`
   - Finally: `database/triggers/003_audit_trigger.sql`

   If your database already ran the three files above, it does not have the
   audit workspace scope. Run this one more script to add it:
   - `database/migrations/004_audit_log_workspace.sql`

   It is safe to run again.

### 2️⃣ Backend Configuration

1. Set up environment variables in your system or terminal session:
   ```bash
   export DB_URL="jdbc:postgresql://db.YOUR_PROJECT_ID.supabase.co:5432/postgres"
   export DB_USERNAME="postgres"
   export DB_PASSWORD="YOUR_SUPER_SECURE_PASSWORD"
   export SUPABASE_JWT_SECRET="YOUR_JWT_SECRET_FROM_SUPABASE"
   export CORS_ALLOWED_ORIGINS="http://localhost:3000,https://yourfrontend.com"
   ```

2. Navigate to the backend directory and start the Spring Boot server:
   ```bash
   cd backend
   mvn clean install
   mvn spring-boot:run
   ```
   The backend will start on `http://localhost:8080`.

### 3️⃣ Frontend Setup

1. Navigate to the frontend directory:
   ```bash
   cd frontend
   ```

2. Copy the environment template and fill in your values:
   ```bash
   cp .env.example .env
   ```

3. Edit `.env` with your Supabase credentials:
   ```env
   VITE_SUPABASE_URL=https://YOUR_PROJECT_ID.supabase.co
   VITE_SUPABASE_ANON_KEY=YOUR_ANON_KEY_FROM_SUPABASE
   VITE_API_BASE_URL=http://localhost:8080/api
   ```

4. Install dependencies and start the development server:
   ```bash
   npm install
   npm run dev
   ```
   The frontend will start on `http://localhost:3000` and open automatically.

### 4️⃣ Verify Integration

1. **Sign up** for a new account in the React app.
2. Check that the Supabase Auth dashboard shows your new user.
3. In the browser console, you should see the JWT token printed from `supabaseClient.js`.
4. Click **"Test Authenticated Endpoint"** or navigate to a protected route to verify that the Spring Boot backend receives and validates the token.

## 🧩 Usage Guide

`WorkspaceController` exposes the `/api/workspaces` routes that list, read and
create workspaces for the signed-in Supabase user. Use it from a browser or
server that holds a valid Supabase access token; the caller's UUID comes from
the token, so the client never sends it in the body.

The handlers are currently skeletons: they return `200` or `201` with an
empty body until a service layer is wired in.

```js
// 1. Get the Supabase access token for the signed-in user.
const { data: { session } } = await supabase.auth.getSession();

// 2. Call the Java API. The JWT filter checks the token and sets the user id.
const response = await fetch('http://localhost:8080/api/workspaces', {
  headers: { Authorization: `Bearer ${session.access_token}` },
});

if (!response.ok) throw new Error(`API error ${response.status}`);
const workspaces = await response.json(); // WorkspaceDto[]
```

Start the API with `mvn spring-boot:run` in `backend/`, then open the React app
at `http://localhost:3000`.

## 📚 API Endpoints

All endpoints require an `Authorization: Bearer <jwt>` header.

### Workspaces
- `GET /api/workspaces` — List user's workspaces
- `POST /api/workspaces` — Create a new workspace
- `GET /api/workspaces/{id}` — Get workspace details
- `PATCH /api/workspaces/{id}` — Update workspace

### Boards
- `GET /api/workspaces/{id}/boards` — List boards in a workspace
- `POST /api/boards` — Create a new board
- `GET /api/boards/{id}` — Get board details

### Tasks
- `GET /api/lists/{id}/tasks` — List tasks in a list
- `PATCH /api/tasks/{id}` — Update task fields
- `POST /api/tasks/{id}/move` — Move task between lists
- `DELETE /api/tasks/{id}` — Delete a task

## 🛠️ Development Commands

### Backend
```bash
cd backend
mvn spring-boot:run              # Start dev server (port 8080)
mvn clean install                # Build and package
mvn test                         # Run tests
mvn clean                        # Clean build artifacts
```

### Frontend
```bash
cd frontend
npm run dev                      # Start Vite dev server (port 3000)
npm run build                    # Create optimized production build
npm run preview                  # Preview production build locally
npm run lint                     # Run ESLint
```

## 📦 Deployment

### Production Checklist
- [ ] Set strong database password (store in secrets manager)
- [ ] Update `CORS_ALLOWED_ORIGINS` to production frontend domain
- [ ] Enable HTTPS everywhere (Supabase auto-enables SSL)
- [ ] Configure Spring Boot with production-grade logging
- [ ] Use environment-specific `application-prod.properties`
- [ ] Set `spring.jpa.show-sql=false` in production
- [ ] Deploy frontend build artifact to CDN or static hosting
- [ ] Set up database backups and monitoring
- [ ] Configure rate limiting on API endpoints

### Environment Variables for Production

**Backend:**
```bash
export DB_URL="jdbc:postgresql://db.PROD_ID.supabase.co:5432/postgres"
export DB_USERNAME="postgres"
export DB_PASSWORD="<your-prod-password>"
export SUPABASE_JWT_SECRET="<your-prod-jwt-secret>"
export CORS_ALLOWED_ORIGINS="https://your-frontend-domain.com"
export SPRING_PROFILES_ACTIVE="prod"
```

**Frontend:**
```bash
VITE_SUPABASE_URL=https://your-prod-project.supabase.co
VITE_SUPABASE_ANON_KEY=<your-prod-anon-key>
VITE_API_BASE_URL=https://your-api-domain.com/api
```

## 🧪 Testing

### Backend Tests
```bash
cd backend
mvn test
```

### Frontend Tests
```bash
cd frontend
npm test
```

## 📖 Database Schema Highlights

### Core Tables
- **users** — Synced with Supabase Auth via trigger
- **workspaces** — Top-level organizational units
- **workspace_members** — Many-to-many with role-based access (ADMIN, EDITOR, VIEWER)
- **boards** — Kanban boards within a workspace
- **lists** — Columns within a board
- **tasks** — Kanban cards with priority, assignments, and descriptions
- **audit_logs** — Immutable append-only transaction log

### Row-Level Security
- Users can only view/edit boards/lists/tasks in workspaces they're members of.
- Editors and Admins can modify content; Viewers are read-only.
- Policies are enforced at the PostgreSQL engine layer — no bypassing via SQL.

## 🗄️ Database Integration Checklist (Supabase)

Run these steps in your Supabase project. Do them in order.

- [ ] Create a Supabase project and open **Project Settings → API**. Copy the
      Project URL, the `anon` key and the JWT Secret.
- [ ] In **SQL Editor**, run the files in this order:
      `001_initial_schema.sql`, `002_rls_policies.sql`,
      `003_audit_trigger.sql`. On a database that already ran these three
      files, also run `004_audit_log_workspace.sql`. It is safe to run again.
- [ ] Create the auth user trigger. `001` defines
      `public.handle_new_user()`, but Supabase must attach it to
      `auth.users`:
      ```sql
      CREATE TRIGGER on_auth_user_created
        AFTER INSERT ON auth.users
        FOR EACH ROW EXECUTE FUNCTION public.handle_new_user();
      ```
      Without this trigger, new sign-ups have no row in `public.users` and
      cannot own workspaces.
- [ ] Check the schema matches the Java entities. `ddl-auto=validate` fails
      at startup if a table, column or enum is missing:
      `users`, `workspaces`, `workspace_members`, `boards`, `lists`,
      `tasks`, `audit_logs`; enums `workspace_role` (ADMIN, EDITOR, VIEWER)
      and `task_priority` (LOW, MEDIUM, HIGH, CRITICAL).
- [ ] Check that Row-Level Security is on for `workspaces`,
      `workspace_members`, `boards`, `lists`, `tasks` and `audit_logs`
      (Table Editor → each table → RLS enabled).
- [ ] In **Authentication → URL Configuration**, set the Site URL to
      `http://localhost:3000` and add it to the Redirect URLs for local
      development. Use `npm run dev` on port 3000.
- [ ] Put the real values in the backend environment: `DB_URL` (session
      pooler, port 5432), `DB_USERNAME`, `DB_PASSWORD`,
      `SUPABASE_JWT_SECRET` (plain secret, not base64) and
      `CORS_ALLOWED_ORIGINS`.
- [ ] Start the API with `mvn spring-boot:run`. A clean start proves the
      connection, the schema validation and the JWT filter key are correct.
- [ ] Sign up in the React app. Check **Authentication → Users** for the new
      user and **Table Editor → users** for the matching profile row.
- [ ] Open a task, change a field, then check **Table Editor → audit_logs**.
      A new row must appear with `action = 'UPDATE'` and a filled
      `workspace_id`. A task delete must add an `action = 'DELETE'` row.
- [ ] Never put the `service_role` key in the frontend or in the repo. The
      React app uses the `anon` key only.

## 🤝 Contributing

1. Create a feature branch: `git checkout -b feature/your-feature`
2. Commit changes: `git commit -am 'Add your feature'`
3. Push to branch: `git push origin feature/your-feature`
4. Open a pull request

## 📄 License

MIT License. Copyright (c) 2026 Bashitha07. See [LICENSE](LICENSE) for the full text.
