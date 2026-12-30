<script setup lang="ts">
const { login } = useAuth()
const route = useRoute()
const username = ref('')
const password = ref('')
const error = ref('')
const busy = ref(false)
// Stays false until the page is interactive, so the form cannot submit natively.
const ready = ref(false)
onMounted(() => { ready.value = true })

async function onSubmit() {
  error.value = ''
  busy.value = true
  try {
    await login(username.value, password.value)
    await navigateTo('/')
  } catch (e: any) {
    error.value = e?.data?.data?.message ?? 'Login failed'
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <form class="panel narrow" method="post" @submit.prevent="onSubmit">
    <h1>Log in</h1>
    <p v-if="route.query.registered" class="ok">Account created. Please log in.</p>
    <label>Username
      <input v-model="username" name="username" autocomplete="username" required maxlength="50">
    </label>
    <label>Password
      <input v-model="password" name="password" type="password" autocomplete="current-password" required maxlength="72">
    </label>
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <button :disabled="!ready || busy">{{ busy ? 'Logging in…' : 'Log in' }}</button>
    <p><NuxtLink to="/register">Create an account</NuxtLink></p>
    <p><a href="/planner.html">Try the planner demo</a> <small>(sample data, saved only on this device)</small></p>
  </form>
</template>
