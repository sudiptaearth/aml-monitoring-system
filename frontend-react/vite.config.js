import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// The API gateway is the only backend the portal talks to. In development the
// Vite server proxies /api to it so the browser stays same-origin (cookies + CSRF).
const gatewayUrl = process.env.VITE_GATEWAY_URL ?? "http://localhost:8080";

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      "/api": { target: gatewayUrl, changeOrigin: true },
    },
  },
  test: {
    environment: "jsdom",
    globals: true,
    setupFiles: ["./src/test/setup.js"],
    css: false,
  },
});
