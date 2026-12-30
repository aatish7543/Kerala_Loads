<script setup lang="ts">
definePageMeta({ middleware: 'auth' })
const { town } = await useTowns()
const { data: loads, refresh: rl } = await useAsyncData('all', () => api<any[]>('/dispatcher/loads'))
const { data: trips, refresh: rt } = await useAsyncData('alltrips', () => api<any[]>('/dispatcher/trips'))
const { busy, message, failed, run } = useAction()
const count = (s: string) => loads.value?.filter(l => l.status === s).length ?? 0
const { data: rates, refresh: rr } = await useAsyncData('rates', () => api<any[]>('/dispatcher/rates'))
const rate = reactive({ band: 'small', ratePerTkm: 0, minimum: 0 })
watch([() => rate.band, rates], () => {
  const saved = rates.value?.find(r => r.id === rate.band)
  if (saved) Object.assign(rate, { ratePerTkm: saved.rate_per_tkm, minimum: saved.minimum })
}, { immediate: true })
const clubNow = async () => { let n = 0; await run(async () => { n = (await api('/dispatcher/club', { method: 'POST' })).tripsCreated; await Promise.all([rl(), rt()]) }); if (!failed.value) message.value = `Trips created: ${n}` }
const save = () => run(() => api(`/dispatcher/rates/${rate.band}`, { method: 'PUT', body: { ratePerTkm: rate.ratePerTkm, minimum: rate.minimum } }).then(() => rr()), 'Rate saved')
</script>
<template>
  <p v-if="message" :class="{ bad: failed }" role="status">{{ message }}</p>
  <section class="panel">
    <h2>Overview</h2>
    <p>Open: {{ count('OPEN') }}. Assigned: {{ count('ASSIGNED') }}. Delivered: {{ count('DELIVERED') }}.</p>
    <button :disabled="busy" @click="clubNow">Club all loads</button>
  </section>
  <div class="cols">
    <section class="panel"><h2>Loads</h2>
      <div v-for="l in loads" :key="l.id" class="row"><span>{{ town(l.from_town_id) }} to {{ town(l.to_town_id) }}, {{ l.tonnes }} t</span><span class="mut">{{ rupees(l.price) }}, {{ l.status.toLowerCase() }}</span></div>
    </section>
    <div>
      <section class="panel"><h2>Trips</h2><TripList :trips="trips" /></section>
      <form class="panel" @submit.prevent="save"><h2>Set a rate</h2>
        <label>Load size<select v-model="rate.band"><option value="small">Up to 3 t</option><option value="medium">Over 3 to 9 t</option><option value="large">Over 9 t</option></select></label>
        <label>₹ per tonne-km<input v-model.number="rate.ratePerTkm" type="number" min="0" step="0.1" required></label>
        <label>Minimum ₹<input v-model.number="rate.minimum" type="number" min="0" required></label>
        <button :disabled="busy">Save rate</button>
      </form>
    </div>
  </div>
</template>
