export default defineNuxtConfig({
  compatibilityDate: '2026-12-30',
  // Pages render in the browser; the files under server/ still run on the server.
  ssr: false,
  css: ['~/assets/main.css'],
  app: { head: { title: 'Kerala Return Loads', link: [{ rel: 'stylesheet',
    href: 'https://fonts.googleapis.com/css2?family=Archivo:wght@600;700&family=Source+Sans+3:wght@400;600&display=swap' }] } },
  runtimeConfig: {
    // Server side only. Override with the NUXT_BACKEND_URL environment variable.
    backendUrl: 'http://localhost:8080'
  }
})
