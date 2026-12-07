/**
 * Utilidades compartidas de presentación (etiquetas, formateo de duraciones y fechas).
 */

export const STATUS_META = {
  PRESENT: { label: 'Presente', cls: 'badge-green' },
  COMPLETED: { label: 'Completado', cls: 'badge-green' },
  ON_GUARD: { label: 'En Guardia', cls: 'badge-purple' },
  LATE: { label: 'Retraso', cls: 'badge-amber' },
  EARLY_DEPARTURE: { label: 'Salida anticipada', cls: 'badge-amber' },
  PENDING_CLOCK_OUT: { label: 'Salida pendiente', cls: 'badge-red' },
  INCIDENT: { label: 'Incidencia', cls: 'badge-red' },
  ABSENT: { label: 'Ausente', cls: 'badge-gray' },
  HOLIDAY: { label: 'Festivo', cls: 'badge-blue' },
  REST_DAY: { label: 'Descanso', cls: 'badge-blue' },
  EXCUSED_LEAVE: { label: 'Permiso justificado', cls: 'badge-blue' },
  NO_SCHEDULE: { label: 'Sin horario', cls: 'badge-gray' }
};

export const SCHEDULE_TYPE_LABELS = {
  CONTINUOUS: 'Horario corrido',
  SPLIT: 'Horario partido',
  SHIFT_GUARD: 'Turnos y guardias'
};

export const INCIDENT_TYPE_LABELS = {
  LATE_ARRIVAL: 'Entrada tardía',
  EARLY_DEPARTURE: 'Salida anticipada',
  MISSING_CLOCK_OUT: 'Salida pendiente',
  ABSENCE: 'Ausencia',
  OVERTIME: 'Horas extra',
  UNSCHEDULED_CLOCK: 'Fichaje fuera de horario'
};

export const INCIDENT_STATUS_META = {
  OPEN: { label: 'Abierta', cls: 'badge-red' },
  JUSTIFIED: { label: 'Justificada', cls: 'badge-blue' },
  RESOLVED: { label: 'Resuelta', cls: 'badge-green' }
};

export const EXCEPTION_TYPE_LABELS = {
  GUARD_DUTY: 'Guardia (24h / Refuerzo)',
  SHIFT_OVERRIDE: 'Turno específico / Cambio',
  JUSTIFIED_LEAVE: 'Permiso / Baja justificada',
  REST_COMPENSATION: 'Descanso post-guardia'
};

export const DAY_LABELS = {
  MONDAY: 'Lun',
  TUESDAY: 'Mar',
  WEDNESDAY: 'Mié',
  THURSDAY: 'Jue',
  FRIDAY: 'Vie',
  SATURDAY: 'Sáb',
  SUNDAY: 'Dom'
};

export function renderStatusBadge(status) {
  const meta = STATUS_META[status] || { label: status || 'Desconocido', cls: 'badge-gray' };
  return `<span class="badge ${meta.cls}">${escapeHtml(meta.label)}</span>`;
}

export function renderIncidentStatusBadge(status) {
  const meta = INCIDENT_STATUS_META[status] || { label: status, cls: 'badge-gray' };
  return `<span class="badge ${meta.cls}">${escapeHtml(meta.label)}</span>`;
}

export function formatMinutes(mins) {
  if (mins === null || mins === undefined || Number.isNaN(mins)) return '0h 00m';
  const sign = mins < 0 ? '-' : '';
  const abs = Math.abs(Math.round(mins));
  const h = Math.floor(abs / 60);
  const m = abs % 60;
  return `${sign}${h}h ${String(m).padStart(2, '0')}m`;
}

export function formatDeviation(mins) {
  if (!mins) return '<span class="dev-neutral">0h 00m</span>';
  const prefix = mins > 0 ? '+' : '';
  const cls = mins >= 0 ? 'dev-pos' : 'dev-neg';
  return `<span class="${cls}">${prefix}${formatMinutes(mins)}</span>`;
}

export function formatTime(isoDateTime) {
  if (!isoDateTime) return '--:--';
  const parts = String(isoDateTime).split('T');
  return parts.length > 1 ? parts[1].slice(0, 5) : String(isoDateTime).slice(0, 5);
}

export function formatDateTime(iso) {
  if (!iso) return '-';
  return String(iso).replace('T', ' ').slice(0, 16);
}

export function todayIso() {
  const d = new Date();
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

export function shiftDateIso(daysDelta) {
  const d = new Date();
  d.setDate(d.getDate() + daysDelta);
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

export function escapeHtml(str) {
  return String(str ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

export function renderSlotChips(slots) {
  if (!slots || !slots.length) return '<span class="muted">Sin tramos</span>';
  return slots
    .map(
      (s) =>
        `<span class="slot-chip">${escapeHtml(s.label)}: <strong>${escapeHtml(String(s.startTime).slice(0, 5))}–${escapeHtml(String(s.endTime).slice(0, 5))}${s.crossesMidnight ? ' (+1d)' : ''}</strong></span>`
    )
    .join(' ');
}

export async function bindHealthPill(gateway, element) {
  try {
    const h = await gateway.health();
    element.className = 'health-pill online';
    element.innerHTML = `<span class="dot"></span> API Online (${escapeHtml(h.version)})`;
  } catch {
    element.className = 'health-pill offline';
    element.innerHTML = `<span class="dot"></span> API Desconectada`;
  }
}
