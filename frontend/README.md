# Task Planner Frontend

React 18 + Vite single-page app for the Spring Boot backend in the repository root.

## Development

Requires Node.js 20 or newer.

Start the backend from the repository root:

```bash
mvn spring-boot:run
```

Start the frontend in a second terminal:

```bash
cd frontend
npm install
npm run dev
```

Open http://localhost:5173. The dev server proxies `/api`, `/oauth2` and `/login/oauth2` to the backend on http://localhost:8080.

## Tests

```bash
npm test
```

Checks the date and day-strip logic in `src/dates.js` with Node's built-in test runner.

## Production build

```bash
npm run build
```

Output goes to `dist/`. The `Dockerfile` builds it and serves it with nginx (`nginx.conf`), which proxies the same paths to a host named `backend` on port 8080.
