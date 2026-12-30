<script setup lang="ts">
const { user, logout } = useAuth()
async function onLogout() {
  await logout()
  await navigateTo('/login')
}
</script>
<template>
  <header>
    <strong>Kerala Return Loads</strong>
    <span v-if="user">{{ user.username }} <button class="quiet" @click="onLogout">Log out</button></span>
  </header>
  <main><NuxtPage /></main>
</template>
