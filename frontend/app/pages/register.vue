<script setup lang="ts">
const { register } = useAuth()
const f = reactive({ username: '', password: '', name: '', phone: '', homeTown: 'EKM', role: 'CUSTOMER', bodyType: 'dry', capacityTonnes: 7 })
const error = ref('')
const busy = ref(false)
// Stays false until the page is interactive, so the form cannot submit natively.
const ready = ref(false)
onMounted(() => { ready.value = true })

async function onSubmit() {
  error.value = ''
  busy.value = true
  try {
    const { bodyType, capacityTonnes, ...common } = f
    await register(f.role === 'DRIVER' ? { ...f } : common)
    await navigateTo({ path: '/login', query: { registered: '1' } })
  } catch (e: any) {
    error.value = errorText(e, 'Registration failed. Check the details and try again.')
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <form class="panel narrow" method="post" @submit.prevent="onSubmit">
    <h1>Create account</h1>
    <label>I am a
      <select v-model="f.role">
        <option value="CUSTOMER">Customer</option>
        <option value="DRIVER">Truck driver</option>
      </select>
    </label>
    <label>Username
      <input v-model.trim="f.username" autocomplete="username" required minlength="3" maxlength="50" pattern="[A-Za-z0-9._\-]+">
      <small>3–50 letters, digits, dot, underscore or hyphen</small>
    </label>
    <label>Password
      <input v-model="f.password" type="password" autocomplete="new-password" required minlength="8" maxlength="72" pattern="[ -~]+">
      <small>At least 8 characters</small>
    </label>
    <label>Name<input v-model.trim="f.name" required maxlength="80"></label>
    <label>Phone<input v-model.trim="f.phone" required pattern="\+?[0-9]{10,15}" inputmode="tel"></label>
    <label>Home town
      <select v-model="f.homeTown"><option v-for="(n, id) in TOWNS" :key="id" :value="id">{{ n }}</option></select>
    </label>
    <template v-if="f.role === 'DRIVER'">
      <label>Truck type<select v-model="f.bodyType"><option v-for="b in TRUCK_TYPES" :key="b">{{ b }}</option></select></label>
      <label>Capacity (tonnes)<input v-model.number="f.capacityTonnes" type="number" min="0.5" max="40" step="0.5" required></label>
    </template>
    <p v-if="error" class="bad" role="alert">{{ error }}</p>
    <button :disabled="!ready || busy">{{ busy ? 'Creating…' : 'Create account' }}</button>
    <p><NuxtLink to="/login">I already have an account</NuxtLink></p>
  </form>
</template>
