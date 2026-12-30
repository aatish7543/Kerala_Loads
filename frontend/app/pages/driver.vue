<script setup lang="ts">
definePageMeta({ middleware: 'auth' })
const { towns, town } = await useTowns()
const destination = ref('')
// Drivers who registered before trucks were added need to enter one first.
const { data: truck, refresh: refreshTruck } = await useAsyncData('truck', () => api<{ found: boolean }>('/driver/truck'))
const newTruck = reactive({ homeTown: 'EKM', bodyType: 'dry', capacityTonnes: 7 })
const { busy, message, failed, run } = useAction()
const { data: trips, refresh } = await useAsyncData('trips', () => api<any[]>('/driver/trips'))
const active = computed(() => trips.value?.some(t => t.status !== 'COMPLETED'))
const suggestion = ref<any>(null)
async function load() {
  suggestion.value = null
  if (!truck.value?.found) return
  const to = destination.value
  const s = await api('/driver/suggestion', { query: to ? { destination: to } : {} })
  if (to === destination.value) suggestion.value = s
}
const find = () => run(load)
watch(destination, find)
onMounted(find)
const saveTruck = () => run(async () => {
  await api('/driver/truck', { method: 'POST', body: newTruck }); await refreshTruck(); await load()
}, 'Truck saved')
const accept = () => run(async () => {
  const t = suggestion.value.trip
  try {
    await api('/driver/trips', { method: 'POST', body: { destination: t.destination,
      outLoadIds: t.out.loads.map((l: any) => l.id), backLoadIds: t.back.loads.map((l: any) => l.id) } })
  } catch (e) { await load(); throw e }
  await refresh()
}, 'Trip accepted')
const deliver = (id: number, leg: string) => run(async () => {
  await api(`/driver/trips/${id}/deliver`, { method: 'POST', body: { leg } }); await refresh(); await load()
}, 'Leg delivered')
</script>
<template>
  <p v-if="message" :class="{ bad: failed }" role="status">{{ message }}</p>
  <form v-if="truck && !truck.found" class="panel narrow" @submit.prevent="saveTruck">
    <h2>Add your truck</h2>
    <label>Home town<select v-model="newTruck.homeTown"><option v-for="t in towns" :key="t.id" :value="t.id">{{ t.name }}</option></select></label>
    <label>Truck type<select v-model="newTruck.bodyType"><option v-for="b in TRUCK_TYPES" :key="b">{{ b }}</option></select></label>
    <label>Capacity (tonnes)<input v-model.number="newTruck.capacityTonnes" type="number" min="0.5" max="40" step="0.5" required></label>
    <button :disabled="busy">Save truck</button>
  </form>
  <div v-else class="cols">
    <section class="panel">
      <h2>Suggested round trip</h2>
      <label>Destination<select v-model="destination"><option value="">Best for me</option><option v-for="t in towns" :key="t.id" :value="t.id">{{ t.name }}</option></select></label>
      <button class="quiet" :disabled="busy" @click="find">Refresh</button>
      <p v-if="busy" class="mut">Working…</p>
      <p v-else-if="!suggestion?.found" class="mut">No loads fit your truck. Try another destination.</p>
      <template v-else>
        <div class="big" :class="{ bad: suggestion.trip.profit < 0 }">{{ rupees(suggestion.trip.profit) }}</div>
        <p class="mut">Estimated {{ suggestion.trip.profit < 0 ? 'loss' : 'profit' }}, nights: {{ suggestion.trip.nights }}</p>
        <div v-for="k in ['out', 'back']" :key="k" class="leg" :class="k">
          <h3>{{ k === 'out' ? 'Going' : 'Return' }}</h3>
          <p>{{ suggestion.trip[k].path.map(town).join(', ') }}</p>
          <p class="mut">{{ suggestion.trip[k].km }} km, {{ Math.round(suggestion.trip[k].minutes / 60) }} h</p>
          <p v-if="!suggestion.trip[k].loads.length" class="bad">Empty leg</p>
          <p v-for="l in suggestion.trip[k].loads" :key="l.id" class="mut">{{ l.tonnes }} t, {{ town(l.from) }} to {{ town(l.to) }}, {{ rupees(l.price) }}</p>
        </div>
        <button :disabled="busy || active" @click="accept">{{ suggestion.trip.profit < 0 ? 'Accept at a loss' : 'Accept trip' }}</button>
        <p v-if="active" class="mut">Finish your current trip before accepting another.</p>
      </template>
    </section>
    <section class="panel"><h2>My trips</h2><TripList :trips="trips" :busy="busy" can-deliver @deliver="deliver" /></section>
  </div>
</template>
