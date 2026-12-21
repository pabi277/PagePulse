import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import tailwindcss from '@tailwindcss/vite';

// Disposable UI reference site (design/reference) — never shipped in the APK.
export default defineConfig({
  base: './',
  plugins: [react(), tailwindcss()],
});
