# ShopEase – React frontend
1. `npm install`
2. copy `.env.example` to `.env` (set `VITE_API_URL` if the backend is not on :8080)
3. `npm run dev` (or `npm start`) → http://localhost:5173
4. Backend: add `http://localhost:5173` to the allowed CORS origins in `SecurityConfig.java`.
Build for production: `npm run build` (output in `dist/`).
