Project: DisputeDesk AI frontend, a backend-for-frontend (BFF) in Node.js + Express
that serves one static HTML page and forwards API calls to the Spring Boot backend.
- server.js serves /public and forwards /api requests to the backend.
- Backend URL comes from the BACKEND_URL environment variable, default http://localhost:8080.
- Plain HTML, CSS and JavaScript (fetch). No frameworks, no build tools.
- Clean, professional banking look. Always show clear error messages, never a blank screen.
- Keep code simple and commented, I am new to Node.js.