import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import path from "path";

export default defineConfig(({ mode }) => {
  const isTauri = mode === "tauri";
  return {
    plugins: [react()],
    base: "./",
    build: {
      outDir: isTauri ? path.resolve(__dirname, "dist") : path.resolve(__dirname, "../docs/app"),
      emptyOutDir: true,
      sourcemap: false,
      rollupOptions: {
        output: {
          manualChunks: {
            firebase: ["firebase/app", "firebase/auth", "firebase/firestore"],
            react: ["react", "react-dom"],
          },
        },
      },
    },
    server: {
      port: 5173,
      strictPort: true,
    },
  };
});
