export function pad(n) {
  return String(n).padStart(2, '0')
}

/** 将后端 LocalDateTime（ISO 字符串）格式化为 yyyy-MM-dd HH:mm */
export function fmtDateTime(value) {
  if (!value) return ''
  if (typeof value === 'string') {
    const s = value.replace('T', ' ')
    return s.slice(0, 16)
  }
  return String(value)
}

/** 仅需要日期 yyyy-MM-dd */
export function fmtDate(value) {
  if (!value) return ''
  const s = String(value).replace('T', ' ')
  return s.slice(0, 10)
}

export function todayStr() {
  const d = new Date()
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

export function nowDateTimeStr() {
  const d = new Date()
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

/** 从 { data } 中安全取数组长度等 */
export function arr(v) {
  return Array.isArray(v) ? v : []
}
