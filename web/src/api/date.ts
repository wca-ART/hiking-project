export function formatDateTime(t: string) {
  if (!t) return ''
  return new Date(t).toLocaleString()
}
