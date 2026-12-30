<script setup lang="ts">
defineProps<{ trips: any[] | null | undefined, canDeliver?: boolean, busy?: boolean }>()
defineEmits<{ deliver: [id: number, leg: string] }>()
const { town } = await useTowns()
</script>
<template>
  <p v-if="!trips?.length" class="mut">No trips yet.</p>
  <div v-for="t in trips" :key="t.id" class="row">
    <div><b>{{ t.driver_name }} to {{ town(t.destination_town_id) }}</b>
      <p class="mut">{{ t.status.toLowerCase() }}, estimate {{ rupees(t.est_profit) }}</p>
      <p v-for="l in t.loads" :key="l.id" class="mut">{{ l.leg === 'OUT' ? 'Going' : 'Return' }}: {{ l.customer }}, {{ l.cargo }} {{ l.tonnes }} t, {{ town(l.from_town_id) }} to {{ town(l.to_town_id) }}</p></div>
    <button v-if="canDeliver && t.status !== 'COMPLETED'" :disabled="busy" @click="$emit('deliver', t.id, t.status === 'GOING' ? 'OUT' : 'BACK')">
      {{ t.status === 'GOING' ? 'Mark going leg delivered' : 'Mark return leg delivered' }}</button>
  </div>
</template>
