<script setup lang="ts">
definePageMeta({ middleware: 'auth' })
const { user, logout } = useAuth()

const homes: Record<string, { title: string, note: string }> = {
  ROLE_CUSTOMER: { title: 'Customer', note: 'Posting and tracking loads is not connected to your account yet.' },
  ROLE_DRIVER: { title: 'Truck driver', note: 'Finding and accepting trips is not connected to your account yet.' },
  ROLE_DISPATCHER: { title: 'Dispatcher', note: 'Managing loads and rates is not connected to your account yet.' }
}
const home = computed(() => user.value?.roles.map(r => homes[r]).find(Boolean))

async function onLogout() {
  await logout()
  await navigateTo('/login')
}
</script>

<template>
  <section class="card">
    <h1>{{ home?.title ?? 'Account' }}</h1>
    <p>Welcome, {{ user?.username }}</p>
    <p v-if="home">{{ home.note }}</p>
    <p><a href="/planner.html">Open the planner demo</a> (sample data, saved only on this device)</p>
    <button @click="onLogout">Log out</button>
  </section>
</template>
