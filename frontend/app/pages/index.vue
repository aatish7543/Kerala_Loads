<script setup lang="ts">
// The auth middleware sends each user on to their own page.
definePageMeta({ middleware: 'auth' })
</script>
<template><p>Loading…</p></template>
