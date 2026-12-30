<script setup lang="ts">
definePageMeta({ middleware: 'auth' })
const { towns, town } = await useTowns()
const { data: cargo } = await useAsyncData('cargo', () => api<any[]>('/cargo-types'))
const { data: loads, refresh } = await useAsyncData('mine', () => api<any[]>('/customer/loads'))
const { busy, message, failed, run } = useAction()
const f = reactive({ from: 'EKM', to: 'TVM', cargoTypeId: 1, tonnes: 2, price: '' as number | '' })
const quote = ref<any>(null)
watch(() => [f.from, f.to, f.cargoTypeId, f.tonnes], async () => {
  quote.value = null
  const { price, ...query } = f
  if (f.from === f.to || !(f.tonnes >= 0.5 && f.tonnes <= 10)) return
  const key = JSON.stringify(query)
  const q = await api('/quote', { query }).catch(() => null)
  const { price: _, ...now } = f
  if (key === JSON.stringify(now)) quote.value = q
}, { immediate: true })
const post = () => run(async () => {
  await api('/customer/loads', { method: 'POST', body: { ...f, price: f.price || undefined } })
  f.price = ''; await refresh()
}, 'Load posted')
const reprice = (id: number, e: Event) => run(async () => {
  await api(`/customer/loads/${id}`, { method: 'PATCH', body: { price: Number((e.target as HTMLInputElement).value) } })
  await refresh()
}, 'Price saved')
const cancel = (id: number) => run(async () => { await api(`/customer/loads/${id}`, { method: 'DELETE' }); await refresh() }, 'Load cancelled')
</script>
<template>
  <p v-if="message" :class="{ bad: failed }" role="status">{{ message }}</p>
  <div class="cols">
    <form class="panel" @submit.prevent="post">
      <h2>Post a load</h2>
      <label>Pickup<select v-model="f.from"><option v-for="t in towns" :key="t.id" :value="t.id">{{ t.name }}</option></select></label>
      <label>Drop<select v-model="f.to"><option v-for="t in towns" :key="t.id" :value="t.id">{{ t.name }}</option></select></label>
      <label>Goods<select v-model="f.cargoTypeId"><option v-for="c in cargo" :key="c.id" :value="c.id">{{ c.name }}</option></select></label>
      <label>Tonnes<input v-model.number="f.tonnes" type="number" min="0.5" max="10" step="0.1" required></label>
      <template v-if="quote"><div class="big">{{ rupees(f.price || quote.price) }}</div><p class="mut">{{ quote.km }} km, {{ quote.bodyType }} truck, {{ quote.temperature }}</p></template>
      <label>Your price in ₹ (optional)<input v-model.number="f.price" type="number" min="1" step="1"></label>
      <button :disabled="busy || f.from === f.to">Post load</button>
    </form>
    <section class="panel">
      <h2>My loads</h2><button class="quiet" @click="refresh()">Refresh</button>
      <p v-if="!loads?.length" class="mut">No loads yet. Post your first one.</p>
      <div v-for="l in loads" :key="l.id" class="row">
        <div><b>{{ town(l.from_town_id) }} to {{ town(l.to_town_id) }}</b>
          <p class="mut">{{ cargo?.find(c => c.id === l.cargo_type_id)?.name }}, {{ l.tonnes }} t, {{ rupees(l.price) }}</p>
          <p class="mut">{{ l.status.toLowerCase() }}<template v-if="l.driver_name">, driver {{ l.driver_name }}, shared with {{ l.shared_with }}</template></p></div>
        <div v-if="l.status === 'OPEN'">
          <input type="number" min="1" :value="l.price" aria-label="New price in rupees" style="width:110px" @change="reprice(l.id, $event)">
          <button class="quiet" :disabled="busy" @click="cancel(l.id)">Cancel load</button>
        </div>
      </div>
    </section>
  </div>
</template>
