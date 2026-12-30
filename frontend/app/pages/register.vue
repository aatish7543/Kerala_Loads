<script setup lang="ts">
const { register } = useAuth()
const username = ref('')
const password = ref('')
const role = ref('CUSTOMER')
const error = ref('')
const busy = ref(false)
const ready = ref(false)
onMounted(() => { ready.value = true })

async function onSubmit() {
  error.value = ''
  busy.value = true
  try {
    await register(username.value, password.value, role.value)
    await navigateTo({ path: '/login', query: { registered: '1' } })
  } catch (e: any) {
    error.value = e?.data?.data?.message ?? 'Registration failed'
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <form class="card" method="post" @submit.prevent="onSubmit">
    <h1>Register</h1>
    <label>I am a
      <select v-model="role" name="role">
        <option value="CUSTOMER">Customer</option>
        <option value="DRIVER">Truck driver</option>
      </select>
    </label>
    <label>Username
      <input v-model="username" name="username" autocomplete="username" required
             minlength="3" maxlength="50" pattern="[A-Za-z0-9._\-]+">
      <small>3–50 letters, digits, dot, underscore or hyphen</small>
    </label>
    <label>Password
      <input v-model="password" name="password" type="password" autocomplete="new-password" required
             minlength="8" maxlength="72" pattern="[ -~]+">
      <small>At least 8 characters</small>
    </label>
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <button :disabled="!ready || busy">{{ busy ? 'Creating…' : 'Create account' }}</button>
    <NuxtLink to="/login">I already have an account</NuxtLink>
  </form>
</template>
