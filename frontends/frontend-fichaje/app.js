import { HttpPresenceGateway, ApiContractError } from '/shared/httpPresenceGateway.js';
import {
  bindHealthPill,
  escapeHtml,
  formatDateTime,
  formatMinutes,
  formatTime,
  INCIDENT_TYPE_LABELS,
  renderSlotChips,
  renderStatusBadge,
  SCHEDULE_TYPE_LABELS,
  todayIso
} from '/shared/uiHelpers.js';

const gateway = new HttpPresenceGateway();

const state = {
  employees: [],
  employeeMap: new Map()
};

const els = {
  healthPill: document.getElementById('healthPill'),
  feedbackBanner: document.getElementById('feedbackBanner'),
  liveClock: document.getElementById('liveClock'),
  liveDate: document.getElementById('liveDate'),
  employeeSelect: document.getElementById('employeeSelect'),
  originSelect: document.getElementById('originSelect'),
  simulateTimeToggle: document.getElementById('simulateTimeToggle'),
  simulateTimeFields: document.getElementById('simulateTimeFields'),
  simulatedTimestamp: document.getElementById('simulatedTimestamp'),
  clockNotes: document.getElementById('clockNotes'),
  btnClockIn: document.getElementById('btnClockIn'),
  btnClockOut: document.getElementById('btnClockOut'),
  btnRefreshFeed: document.getElementById('btnRefreshFeed'),
  btnTestUnknownEmp: document.getElementById('btnTestUnknownEmp'),
  btnTestOutOfPeriod: document.getElementById('btnTestOutOfPeriod'),
  statusSubtitle: document.getElementById('statusSubtitle'),
  currentStatusBadge: document.getElementById('currentStatusBadge'),
  statCenter: document.getElementById('statCenter'),
  statSchedule: document.getElementById('statSchedule'),
  statRule: document.getElementById('statRule'),
  statHours: document.getElementById('statHours'),
  statSlots: document.getElementById('statSlots'),
  todayEventsList: document.getElementById('todayEventsList'),
  todayIncidentsBox: document.getElementById('todayIncidentsBox'),
  todayIncidentsList: document.getElementById('todayIncidentsList'),
  recentFeedBody: document.getElementById('recentFeedBody')
};

function startClock() {
  const tick = () => {
    const now = new Date();
    els.liveClock.textContent = now.toLocaleTimeString('es-ES', { hour12: false });
    els.liveDate.textContent = now.toLocaleDateString('es-ES', {
      weekday: 'long',
      year: 'numeric',
      month: 'long',
      day: 'numeric'
    });
  };
  tick();
  setInterval(tick, 1000);
}

function showFeedback(kind, title, details, errorCode = null, status = null) {
  els.feedbackBanner.className = `alert visible alert-${kind}`;
  const codeBadge = errorCode
    ? `<span class="error-code-tag">HTTP ${status || ''} · ${escapeHtml(errorCode)}</span>`
    : '';
  els.feedbackBanner.innerHTML = `${codeBadge}<strong>${escapeHtml(title)}</strong> ${escapeHtml(details || '')}`;
}

function clearFeedback() {
  els.feedbackBanner.className = 'alert';
}

function getEffectiveDateAndTimestamp() {
  if (els.simulateTimeToggle.checked && els.simulatedTimestamp.value) {
    const val = els.simulatedTimestamp.value;
    const ts = val.length === 16 ? `${val}:00` : val;
    return { date: ts.slice(0, 10), timestamp: ts };
  }
  return { date: todayIso(), timestamp: null };
}

async function loadEmployees() {
  const list = await gateway.listEmployees();
  state.employees = list;
  state.employeeMap = new Map(list.map((e) => [e.id, e]));

  els.employeeSelect.innerHTML = list
    .map(
      (e) =>
        `<option value="${escapeHtml(e.id)}">${escapeHtml(e.code)} · ${escapeHtml(e.fullName)} (${escapeHtml(e.workCenter)})</option>`
    )
    .join('');

  if (list.length > 0) {
    await refreshSelectedEmployeeStatus();
  }
}

async function refreshSelectedEmployeeStatus() {
  const employeeId = els.employeeSelect.value;
  if (!employeeId) return;

  const { date, timestamp } = getEffectiveDateAndTimestamp();
  try {
    const summary = await gateway.getDailySummary({
      employeeId,
      date,
      now: timestamp || undefined
    });
    renderSummary(summary);
  } catch (err) {
    handleError(err);
  }
}

function renderSummary(s) {
  els.statusSubtitle.textContent = `${s.employeeCode} · ${s.employeeName} · Fecha evaluada: ${s.date}`;
  els.currentStatusBadge.innerHTML = renderStatusBadge(s.status);
  els.statCenter.textContent = s.workCenter || '-';
  els.statSchedule.textContent = s.scheduleName
    ? `${s.scheduleName} (${SCHEDULE_TYPE_LABELS[s.scheduleType] || s.scheduleType})`
    : 'Sin horario asignado';
  els.statRule.textContent = s.ruleApplied || '-';
  els.statHours.textContent = `${formatMinutes(s.workedMinutes)} / ${formatMinutes(s.expectedMinutes)}`;
  els.statSlots.innerHTML = renderSlotChips(s.expectedSlots);

  if (!s.clockEvents || s.clockEvents.length === 0) {
    els.todayEventsList.innerHTML = `<li class="muted">No hay fichajes registrados en la fecha ${escapeHtml(s.date)}.</li>`;
  } else {
    els.todayEventsList.innerHTML = s.clockEvents
      .map(
        (ev) => `
          <li>
            <div>
              <span class="badge ${ev.type === 'IN' ? 'badge-green' : 'badge-red'}">${ev.type === 'IN' ? 'ENTRADA' : 'SALIDA'}</span>
              <strong style="margin-left:8px;">${formatTime(ev.timestamp)}</strong>
              <span class="muted" style="margin-left:8px;">${escapeHtml(ev.notes || '')}</span>
            </div>
            <span class="badge badge-gray">${escapeHtml(ev.origin)}</span>
          </li>`
      )
      .join('');
  }

  if (s.incidents && s.incidents.length > 0) {
    els.todayIncidentsBox.classList.remove('hidden');
    els.todayIncidentsList.innerHTML = s.incidents
      .map(
        (inc) =>
          `<li><strong>${escapeHtml(INCIDENT_TYPE_LABELS[inc.type] || inc.type)}</strong> (${escapeHtml(inc.status)}): ${escapeHtml(inc.description)}</li>`
      )
      .join('');
  } else {
    els.todayIncidentsBox.classList.add('hidden');
  }
}

async function loadRecentFeed() {
  try {
    const events = await gateway.listClockEvents({ limit: 15 });
    if (!events.length) {
      els.recentFeedBody.innerHTML = '<tr><td colspan="6" class="muted">Sin fichajes recientes.</td></tr>';
      return;
    }
    els.recentFeedBody.innerHTML = events
      .map((ev) => {
        const emp = state.employeeMap.get(ev.employeeId);
        const empLabel = emp ? `${emp.code} · ${emp.fullName}` : ev.employeeId;
        return `
          <tr>
            <td class="mono">${escapeHtml(formatDateTime(ev.timestamp))}</td>
            <td>${escapeHtml(empLabel)}</td>
            <td><span class="badge ${ev.type === 'IN' ? 'badge-green' : 'badge-red'}">${ev.type}</span></td>
            <td><span class="badge badge-gray">${escapeHtml(ev.origin)}</span></td>
            <td>${escapeHtml(ev.workCenter)}</td>
            <td class="muted">${escapeHtml(ev.notes || '-')}</td>
          </tr>`;
      })
      .join('');
  } catch (err) {
    handleError(err);
  }
}

async function submitClock(type) {
  clearFeedback();
  const employeeId = els.employeeSelect.value;
  const { timestamp } = getEffectiveDateAndTimestamp();

  try {
    const result = await gateway.registerClockEvent({
      employeeId,
      type,
      timestamp,
      origin: els.originSelect.value,
      notes: els.clockNotes.value.trim()
    });
    const ev = result.event;
    showFeedback(
      'success',
      `Fichaje ${ev.type === 'IN' ? 'de ENTRADA' : 'de SALIDA'} registrado correctamente.`,
      `ID ${ev.id} · ${formatDateTime(ev.timestamp)} · Estado: ${result.dailySummary.status}`
    );
    els.clockNotes.value = '';
    renderSummary(result.dailySummary);
    await loadRecentFeed();
  } catch (err) {
    handleError(err);
  }
}

function handleError(err) {
  if (err instanceof ApiContractError) {
    showFeedback('error', 'Operación rechazada por el backend:', err.message, err.errorCode, err.status);
  } else {
    showFeedback('error', 'Error inesperado:', err.message || String(err));
  }
}

function initListeners() {
  els.employeeSelect.addEventListener('change', () => {
    clearFeedback();
    refreshSelectedEmployeeStatus();
  });

  els.simulateTimeToggle.addEventListener('change', () => {
    els.simulateTimeFields.classList.toggle('hidden', !els.simulateTimeToggle.checked);
    if (els.simulateTimeToggle.checked && !els.simulatedTimestamp.value) {
      els.simulatedTimestamp.value = `${todayIso()}T09:00`;
    }
    refreshSelectedEmployeeStatus();
  });

  els.simulatedTimestamp.addEventListener('change', refreshSelectedEmployeeStatus);
  els.btnClockIn.addEventListener('click', () => submitClock('IN'));
  els.btnClockOut.addEventListener('click', () => submitClock('OUT'));
  els.btnRefreshFeed.addEventListener('click', loadRecentFeed);

  els.btnTestUnknownEmp.addEventListener('click', async () => {
    try {
      await gateway.registerClockEvent({ employeeId: 'emp-inexistente-999', type: 'IN', origin: 'KIOSK' });
    } catch (err) {
      handleError(err);
    }
  });

  els.btnTestOutOfPeriod.addEventListener('click', async () => {
    const employeeId = els.employeeSelect.value || 'emp-oficina-01';
    try {
      await gateway.registerClockEvent({
        employeeId,
        type: 'IN',
        timestamp: '2020-01-15T08:00:00',
        origin: 'WEB'
      });
    } catch (err) {
      handleError(err);
    }
  });
}

async function init() {
  startClock();
  initListeners();
  await bindHealthPill(gateway, els.healthPill);
  try {
    await loadEmployees();
    await loadRecentFeed();
  } catch (err) {
    handleError(err);
  }
}

init();
