<template>
  <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7"
    stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" v-html="paths[name] || paths.info" />
</template>

<script setup>
const props = defineProps({
  name: { type: String, default: 'info' },
})

const paths = {
  home: '<path d="M3 10.6 12 3l9 7.6V21h-6v-6H9v6H3z"/>',
  pulse: '<path d="M2 12h4l2.2-6.5L12.8 19l2.4-7H22"/>',
  chat: '<path d="M21 11.6a7.8 7.8 0 0 1-8 7.6 9 9 0 0 1-3.4-.6L4 21l1.3-4.2A7.4 7.4 0 0 1 4 11.6 7.8 7.8 0 0 1 12 4a7.8 7.8 0 0 1 9 7.6Z"/>',
  archive: '<path d="M4 7h16v13H4zM4 7l2-4h12l2 4M9 11h6"/>',
  user: '<circle cx="12" cy="8" r="3.4"/><path d="M5 20c.8-4 3.2-6 7-6s6.2 2 7 6"/>',
  grid: '<path d="M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h6v6h-6z"/>',
  users: '<circle cx="9" cy="8.4" r="3"/><path d="M3 20c.7-3.8 2.7-5.7 6-5.7s5.3 1.9 6 5.7"/><circle cx="17" cy="9" r="2.4"/><path d="M15.5 14.4c2.9 0 4.7 1.7 5.5 5"/>',
  book: '<path d="M4 5.5A2.5 2.5 0 0 1 6.5 3H20v18H6.5A2.5 2.5 0 0 1 4 18.5zM4 18.5A2.5 2.5 0 0 1 6.5 16H20M8 7h8"/>',
  activity: '<path d="M3 12h4l2-7 4 14 2-7h6"/>',
  sliders: '<path d="M4 7h16M4 17h16"/><circle cx="9" cy="7" r="2.2"/><circle cx="15" cy="17" r="2.2"/>',
  search: '<circle cx="11" cy="11" r="6.4"/><path d="m16 16 4.4 4.4"/>',
  bell: '<path d="M18 16v-5a6 6 0 1 0-12 0v5l-2 3h16zM10 21h4"/>',
  arrow: '<path d="M4 12h16M14 6l6 6-6 6"/>',
  check: '<path d="m5 13 4 4L19 7"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  close: '<path d="m6 6 12 12M18 6 6 18"/>',
  upload: '<path d="M12 16V4M6 10l6-6 6 6M4 20h16"/>',
  download: '<path d="M12 4v12M6 10l6 6 6-6M4 20h16"/>',
  star: '<path d="m12 3 2.6 5.5 6 .8-4.4 4.2 1.1 6-5.3-2.9-5.3 2.9 1.1-6L3.4 9.3l6-.8z"/>',
  clock: '<circle cx="12" cy="12" r="8.5"/><path d="M12 7v5.4l3.4 2"/>',
  shield: '<path d="M12 3 20 6v6c0 4.2-3.2 7.4-8 9-4.8-1.6-8-4.8-8-9V6z"/><path d="m9 12 2 2 4-4"/>',
  chevron: '<path d="m6 9 6 6 6-6"/>',
  filter: '<path d="M3 5h18M7 12h10M10 19h4"/>',
  alert: '<path d="M12 3 22 20H2z"/><path d="M12 9v5M12 17.5v.1"/>',
  info: '<circle cx="12" cy="12" r="9"/><path d="M12 11v6M12 7.5v.1"/>',
  spark: '<path d="m12 3 1.9 5.4L19 10.3l-5.1 1.9L12 17.6l-1.9-5.4L5 10.3l5.1-1.9z"/>',
  mic: '<rect x="9" y="3" width="6" height="11" rx="3"/><path d="M5 11a7 7 0 0 0 14 0M12 18v3"/>',
  menu: '<path d="M4 7h16M4 12h16M4 17h16"/>',
  logout: '<path d="M15 4h4v16h-4M10 8l-4 4 4 4M6 12h10"/>',
  refresh: '<path d="M20 11a8 8 0 1 0-.6 4M20 5v6h-6"/>',
  edit: '<path d="M4 20h4L20 8l-4-4L4 16zM13 7l4 4"/>',
  trash: '<path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13M10 11v5M14 11v5"/>',
  eye: '<path d="M2 12s3.6-6 10-6 10 6 10 6-3.6 6-10 6S2 12 2 12Z"/><circle cx="12" cy="12" r="2.6"/>',
  document: '<path d="M6 3h8l4 4v14H6zM14 3v5h4M9 12h6M9 16h6"/>',
  heart: '<path d="M12 20s-7-4.4-7-9a4 4 0 0 1 7-2.4A4 4 0 0 1 19 11c0 4.6-7 9-7 9Z"/>',
  calendar: '<rect x="4" y="5" width="16" height="16" rx="2"/><path d="M8 3v4M16 3v4M4 10h16"/>',
  send: '<path d="M21 3 3 10l7 3 3 7z"/><path d="m10 13 5-5"/>',
  flask: '<path d="M9 3h6M10 3v6L4 20h16L14 9V3"/><path d="M7.5 15h9"/>',
  database: '<ellipse cx="12" cy="5" rx="8" ry="3"/><path d="M4 5v14c0 1.7 3.6 3 8 3s8-1.3 8-3V5M4 12c0 1.7 3.6 3 8 3s8-1.3 8-3"/>',
  lock: '<rect x="5" y="10" width="14" height="11" rx="2"/><path d="M8 10V7a4 4 0 0 1 8 0v3"/>',
  mail: '<rect x="3" y="5" width="18" height="14" rx="2"/><path d="m3 7 9 6 9-6"/>',
  phone: '<rect x="7" y="2" width="10" height="20" rx="2"/><path d="M11 18h2"/>',
  wave: '<path d="M3 12h3l2-5 3 10 2-6 2 3h6"/>',
  target: '<circle cx="12" cy="12" r="8.5"/><circle cx="12" cy="12" r="4.5"/><circle cx="12" cy="12" r="1"/>',
  key: '<circle cx="8" cy="15" r="4"/><path d="m11 12 8-8M16 4l4 4M14 6l3 3"/>',
  copy: '<rect x="9" y="9" width="11" height="11" rx="2"/><path d="M15 9V4H4v11h5"/>',
}
</script>
