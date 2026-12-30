<script setup lang="ts">
definePageMeta({ middleware: 'auth' })
const { user, logout } = useAuth()

async function onLogout() {
  await logout()
  await navigateTo('/login')
}
</script>

<template>
  <section class="card">
    <h1>Welcome, {{ user?.username }}</h1>
    <p>Roles: {{ user?.roles.join(', ') }}</p>
    <button @click="onLogout">Log out</button>
  </section>
</template>
