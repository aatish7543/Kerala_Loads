export default defineNuxtConfig({
  compatibilityDate: '2026-12-30',
  css: ['~/assets/main.css'],
  runtimeConfig: {
    // Server side only. Override with the NUXT_BACKEND_URL environment variable.
    backendUrl: 'http://localhost:8080'
  }
})
