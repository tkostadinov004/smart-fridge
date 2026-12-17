import react from "@vitejs/plugin-react";
import { defineConfig } from "vite";

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    // Заявките към /api отиват при Spring Boot, затова не е нужен CORS.
    proxy: { "/api": "http://localhost:8080" },
  },
});
