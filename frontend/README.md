# Todo App Frontend

A simple React + Vite frontend for the Todo App (Java Spring Boot backend).

## Quick Start

### 1. Install Node.js (if not installed)

Download and install from https://nodejs.org/ (LTS version recommended).

### 2. Install Dependencies

```bash
npm install
```

### 3. Start Dev Server

```bash
npm run dev
```

The frontend will run on `http://localhost:5173` and automatically forward `/api` requests to `http://localhost:8080` (the backend).

## Running Both Backend & Frontend

**Terminal 1 - Backend:**
```bash
cd d:\todoapp
mvn spring-boot:run
```

**Terminal 2 - Frontend:**
```bash
cd d:\todoapp\frontend
npm run dev
```

Then open http://localhost:5173 in your browser.

## Build for Production

```bash
npm run build
```

Output goes to `dist/`.

## Environment

- **Frontend Dev Server:** http://localhost:5173
- **Backend Server:** http://localhost:8080
- **API Proxy:** `/api` → `http://localhost:8080/api`

## Troubleshooting

- **Port 5173 in use:** Change it in `vite.config.js` → `server.port`
- **Backend not responding:** Ensure backend is running on `http://localhost:8080`
- **CORS errors:** The Vite dev proxy handles this automatically
