import { HttpPresenceGateway, ApiContractError } from '/shared/httpPresenceGateway.js';
import {
  bindHealthPill,
  escapeHtml,
  formatDateTime,
  formatDeviation,
  formatMinutes,
  formatTime,
  INCIDENT_TYPE_LABELS,
  renderIncidentStatusBadge,
  renderSlotChips,
  renderStatusBadge,
  SCHEDULE_TYPE_LABELS,
  shiftDateIso,
  todayIso
} from '/shared/uiHelpers.js';

const gateway = new HttpPresenceGateway();

const state = {
  employees: [],
  employeeMap: new Map(),
  boardData: [],
  activeIncidentId: null,
  activeIncidentAction: 'justify'
};

const els = {
  healthPill: document.getElementById('healthPill'),
  feedbackBanner: document.getElementById('feedbackBanner'),
  boardDate: document.getElementById('boardDate'),
  boardCenterFilter: document.getElementById('boardCenterFilter'),
  btnLoadBoard: document.getElementById('btnLoadBoard'),
  boardKpis: document.getElementById('boardKpis'),
  boardTableBody: document.getElementById('boardTableBody'),
  periodEmployee: document.getElementById('periodEmployee'),
  periodFrom: document.getElementById('periodFrom'),
  periodTo: document.getElementById('periodTo'),
  btnLoadPeriod: document.getElementById('btnLoadPeriod'),
  btnExportCsv: document.getElementById('btnExportCsv'),
  btnExportJson: document.getElementById('btnExportJson'),
  periodKpis: document.getElementById('periodKpis'),
  periodTableBody: document.getElementById('periodTableBody'),
  incFilterEmployee: document.getElementById('incFilterEmployee'),
  incFilterFrom: document.getElementById('incFilterFrom'),
  incFilterTo: document.getElementById('incFilterTo'),
  incFilterType: document.getElementById('incFilterType'),
  incFilterStatus: document.getElementById('incFilterStatus'),
  btnRefreshIncidents: document.getElementById('btnRefreshIncidents'),
  incidentsTableBody: document.getElementById('incidentsTableBody'),
  btnRefreshAudit: document.getElementById('btnRefreshAudit'),
  auditTableBody: document.getElementById('auditTableBody'),
  justifyModal: document.getElementById('justifyModal'),
  justifyModalTitle: document.getElementById('justifyModalTitle'),
  justifyModalDesc: document.getElementById('justifyModalDesc'),
  justifyActor: document.getElementById('justifyActor'),
  justifyReasonLabel: document.getElementById('justifyReasonLabel'),
  justifyReason: document.getElementById('justifyReason'),
  btnCancelJustify: document.getElementById('btnCancelJustify'),
  btnConfirmJustify: document.getElementById('btnConfirmJustify')
};

function showFeedback(kind, title, details, errorCode = null, status = null) {
  els.feedbackBanner.className = `alert visible alert-${kind}`;
  const codeBadge = errorCode
    ? `<span class="error-code-tag">HTTP ${status || ''} · ${escapeHtml(errorCode)}</span>`
    : '';
  els.feedbackBanner.innerHTML = `${codeBadge}<strong>${escapeHtml(title)}</strong> ${escapeHtml(details || '')}`;
}

function handleError(err) {
  if (err instanceof ApiContractError) {
    showFeedback('error', 'Error del backend:', err.message, err.errorCode, err.status);
  } else {
    showFeedback('error', 'Error inesperado:', err.message || String(err));
  }
}

function switchTab(tabName) {
  document.querySelectorAll('.tab-btn').forEach((btn) => {
    btn.classList.toggle('active', btn.dataset.tab === tabName);
  });
  document.querySelectorAll('.tab-panel').forEach((panel) => {
    panel.classList.toggle('active', panel.id === `tab-${tabName}`);
  });
  if (tabName === 'incidents') loadIncidents();
  if (tabName === 'audit') loadAuditLog();
}

async function loadEmployees() {
  const list = await gateway.listEmployees();
  state.employees = list;
  state.employeeMap = new Map(list.map((e) => [e.id, e]));

  const opts = list
    .map((e) => `<option value="${escapeHtml(e.id)}">${escapeHtml(e.code)} · ${escapeHtml(e.fullName)} (${escapeHtml(e.workCenter)})</option>`)
    .join('');

  els.periodEmployee.innerHTML = opts;
  els.incFilterEmployee.innerHTML = `<option value="">Todos los empleados</option>${opts}`;
}

async function loadBoard() {
  try {
    const date = els.boardDate.value || todayIso();
    const data = await gateway.getCurrentPresenceBoard({ date });
    state.boardData = data;
    renderBoard();
  } catch (err) {
    handleError(err);
  }
}

function renderBoard() {
  const centerFilter = els.boardCenterFilter.value;
  const rows = state.boardData.filter((r) => centerFilter === 'ALL' || r.workCenter === centerFilter);

  const presentCount = rows.filter((r) => ['PRESENT', 'COMPLETED', 'ON_GUARD'].includes(r.status)).length;
  const incidentCount = rows.filter((r) => ['LATE', 'EARLY_DEPARTURE', 'PENDING_CLOCK_OUT', 'INCIDENT'].includes(r.status)).length;
  const absentCount = rows.filter((r) => r.status === 'ABSENT').length;
  const restOrHoliday = rows.filter((r) => ['REST_DAY', 'HOLIDAY', 'EXCUSED_LEAVE'].includes(r.status)).length;
  const totalOpenIncidents = rows.reduce(
    (sum, r) => sum + (r.incidents || []).filter((i) => i.status === 'OPEN').length,
    0
  );

  els.boardKpis.innerHTML = `
    <div class="kpi-card">
      <div class="kpi-label">Personas evaluadas</div>
      <div class="kpi-value">${rows.length}</div>
      <div class="kpi-hint">Fecha: ${escapeHtml(els.boardDate.value)}</div>
    </div>
    <div class="kpi-card">
      <div class="kpi-label">Presentes / Completados</div>
      <div class="kpi-value" style="color:var(--success)">${presentCount}</div>
      <div class="kpi-hint">Incluye guardias activas</div>
    </div>
    <div class="kpi-card">
      <div class="kpi-label">Retrasos / Incidencias</div>
      <div class="kpi-value" style="color:var(--warning)">${incidentCount}</div>
      <div class="kpi-hint">${totalOpenIncidents} incidencias abiertas</div>
    </div>
    <div class="kpi-card">
      <div class="kpi-label">Ausentes</div>
      <div class="kpi-value" style="color:var(--danger)">${absentCount}</div>
      <div class="kpi-hint">${restOrHoliday} en descanso/festivo</div>
    </div>
  `;

  if (!rows.length) {
    els.boardTableBody.innerHTML = '<tr><td colspan="9" class="muted">Sin registros para este filtro.</td></tr>';
    return;
  }

  els.boardTableBody.innerHTML = rows
    .map((r) => {
      const openInc = (r.incidents || []).filter((i) => i.status === 'OPEN').length;
      const justInc = (r.incidents || []).filter((i) => i.status === 'JUSTIFIED').length;
      const incText =
        openInc > 0
          ? `<span class="badge badge-red">${openInc} abierta(s)</span>`
          : justInc > 0
            ? `<span class="badge badge-blue">${justInc} justificada(s)</span>`
            : '<span class="muted">Ninguna</span>';

      return `
        <tr>
          <td><strong>${escapeHtml(r.employeeName)}</strong><br><span class="muted mono">${escapeHtml(r.employeeCode)}</span></td>
          <td>${escapeHtml(r.workCenter)}</td>
          <td>${escapeHtml(r.scheduleName || 'Sin horario')}<br><span class="muted">${escapeHtml(SCHEDULE_TYPE_LABELS[r.scheduleType] || '-')}</span></td>
          <td>${renderStatusBadge(r.status)}</td>
          <td>${renderSlotChips(r.expectedSlots)}</td>
          <td><strong>${formatMinutes(r.workedMinutes)}</strong> / ${formatMinutes(r.expectedMinutes)}</td>
          <td>${formatDeviation(r.deviationMinutes)}</td>
          <td>${incText}</td>
          <td><button class="btn btn-outline btn-sm btn-inspect-emp" data-emp="${escapeHtml(r.employeeId)}">Ver periodo</button></td>
        </tr>`;
    })
    .join('');

  document.querySelectorAll('.btn-inspect-emp').forEach((btn) => {
    btn.addEventListener('click', () => {
      els.periodEmployee.value = btn.dataset.emp;
      switchTab('period');
      loadPeriodReport();
    });
  });
}

async function loadPeriodReport() {
  const employeeId = els.periodEmployee.value;
  const from = els.periodFrom.value;
  const to = els.periodTo.value;
  if (!employeeId) return;

  try {
    const report = await gateway.getPeriodReport({ employeeId, from, to });
    els.periodKpis.innerHTML = `
      <div class="kpi-card">
        <div class="kpi-label">Horas trabajadas</div>
        <div class="kpi-value">${formatMinutes(report.totalWorkedMinutes)}</div>
        <div class="kpi-hint">Esperadas: ${formatMinutes(report.totalExpectedMinutes)}</div>
      </div>
      <div class="kpi-card">
        <div class="kpi-label">Desviación acumulada</div>
        <div class="kpi-value">${formatDeviation(report.totalDeviationMinutes)}</div>
        <div class="kpi-hint">Retraso total: ${report.totalLateMinutes} min</div>
      </div>
      <div class="kpi-card">
        <div class="kpi-label">Días con presencia</div>
        <div class="kpi-value">${report.daysPresent}</div>
        <div class="kpi-hint">Ausencias: ${report.daysAbsent} · Con incidencias: ${report.daysWithIncidents}</div>
      </div>
      <div class="kpi-card">
        <div class="kpi-label">Guardias y festivos</div>
        <div class="kpi-value">${report.guardDays} / ${report.holidayDaysWorked}</div>
        <div class="kpi-hint">Días guardia / Festivos trabajados</div>
      </div>
    `;

    els.periodTableBody.innerHTML = report.dailySummaries
      .map((d) => {
        const clocks =
          d.clockEvents && d.clockEvents.length
            ? d.clockEvents
                .map((c) => `<span class="slot-chip">${c.type} ${formatTime(c.timestamp)}</span>`)
                .join('')
            : '<span class="muted">Sin fichajes</span>';

        const extras = [];
        if (d.postGuardRestRecommended) {
          extras.push('<div class="alert-pill alert-pill-guard">Saliente de guardia recomendado (24h)</div>');
        }
        if (d.holidayWorked) {
          extras.push('<div class="alert-pill alert-pill-holiday">Cobertura en festivo</div>');
        }
        if (d.incidents && d.incidents.length) {
          for (const i of d.incidents) {
            extras.push(`<div class="muted">• ${escapeHtml(INCIDENT_TYPE_LABELS[i.type] || i.type)} (${escapeHtml(i.status)})</div>`);
          }
        }
        if (!extras.length && d.notes) {
          extras.push(`<span class="muted">${escapeHtml(d.notes)}</span>`);
        }

        return `
          <tr>
            <td class="mono"><strong>${escapeHtml(d.date)}</strong></td>
            <td>${renderStatusBadge(d.status)}</td>
            <td class="mono">${escapeHtml(d.ruleApplied)}</td>
            <td>${clocks}</td>
            <td>${formatMinutes(d.expectedMinutes)}</td>
            <td><strong>${formatMinutes(d.workedMinutes)}</strong></td>
            <td>${formatDeviation(d.deviationMinutes)}</td>
            <td>${extras.join('')}</td>
          </tr>`;
      })
      .join('');
  } catch (err) {
    handleError(err);
  }
}

function openIncidentModal(action, incidentId, description) {
  state.activeIncidentId = incidentId;
  state.activeIncidentAction = action;
  els.justifyModalDesc.textContent = `${incidentId} · ${description}`;
  els.justifyReason.value = '';

  if (action === 'resolve') {
    els.justifyModalTitle.textContent = 'Resolver incidencia';
    els.justifyReasonLabel.textContent = 'Nota de resolución (opcional)';
    els.justifyReason.placeholder = 'Ej. Verificado con supervisor, cierre operativo confirmado...';
    els.btnConfirmJustify.textContent = 'Marcar como resuelta';
  } else {
    els.justifyModalTitle.textContent = 'Justificar incidencia';
    els.justifyReasonLabel.textContent = 'Motivo de la justificación';
    els.justifyReason.placeholder = 'Ej. Justificante médico aportado, incidencia de transporte autorizada...';
    els.btnConfirmJustify.textContent = 'Guardar justificación';
  }

  els.justifyModal.classList.add('open');
}

async function loadIncidents() {
  try {
    const list = await gateway.listIncidents({
      employeeId: els.incFilterEmployee.value || undefined,
      from: els.incFilterFrom.value || undefined,
      to: els.incFilterTo.value || undefined,
      type: els.incFilterType.value || undefined,
      status: els.incFilterStatus.value || undefined
    });

    if (!list.length) {
      els.incidentsTableBody.innerHTML = '<tr><td colspan="9" class="muted">No hay incidencias que coincidan con los filtros.</td></tr>';
      return;
    }

    els.incidentsTableBody.innerHTML = list
      .map((inc) => {
        const emp = state.employeeMap.get(inc.employeeId);
        const empName = emp ? `${emp.code} · ${emp.fullName}` : inc.employeeId;
        const justInfo = inc.justification
          ? `<strong>${escapeHtml(inc.justification)}</strong><br><span class="muted">Por ${escapeHtml(inc.justifiedBy)}</span>`
          : '<span class="muted">Sin justificar</span>';

        let actionBtns;
        if (inc.status === 'OPEN') {
          actionBtns = `
            <div class="btn-row" style="gap:6px;">
              <button class="btn btn-primary btn-sm btn-open-justify" data-id="${escapeHtml(inc.id)}" data-desc="${escapeHtml(inc.description)}">Justificar</button>
              <button class="btn btn-outline btn-sm btn-open-resolve" data-id="${escapeHtml(inc.id)}" data-desc="${escapeHtml(inc.description)}">Resolver</button>
            </div>`;
        } else if (inc.status === 'JUSTIFIED') {
          actionBtns = `<button class="btn btn-outline btn-sm btn-open-resolve" data-id="${escapeHtml(inc.id)}" data-desc="${escapeHtml(inc.description)}">Resolver</button>`;
        } else {
          actionBtns = '<span class="muted">Resuelta</span>';
        }

        return `
          <tr>
            <td class="mono">${escapeHtml(inc.id)}</td>
            <td class="mono">${escapeHtml(inc.date)}</td>
            <td>${escapeHtml(empName)}</td>
            <td><strong>${escapeHtml(INCIDENT_TYPE_LABELS[inc.type] || inc.type)}</strong></td>
            <td>${renderIncidentStatusBadge(inc.status)}</td>
            <td>${escapeHtml(inc.description)}</td>
            <td>${formatDeviation(inc.deviationMinutes)}</td>
            <td>${justInfo}</td>
            <td>${actionBtns}</td>
          </tr>`;
      })
      .join('');

    document.querySelectorAll('.btn-open-justify').forEach((btn) => {
      btn.addEventListener('click', () => openIncidentModal('justify', btn.dataset.id, btn.dataset.desc));
    });

    document.querySelectorAll('.btn-open-resolve').forEach((btn) => {
      btn.addEventListener('click', () => openIncidentModal('resolve', btn.dataset.id, btn.dataset.desc));
    });
  } catch (err) {
    handleError(err);
  }
}

async function loadAuditLog() {
  try {
    const entries = await gateway.listAuditLogs(80);
    if (!entries.length) {
      els.auditTableBody.innerHTML = '<tr><td colspan="6" class="muted">Sin entradas de auditoría.</td></tr>';
      return;
    }
    els.auditTableBody.innerHTML = entries
      .map(
        (e) => `
          <tr>
            <td class="mono">${escapeHtml(formatDateTime(e.timestamp))}</td>
            <td><strong>${escapeHtml(e.actor)}</strong></td>
            <td><span class="badge badge-blue">${escapeHtml(e.action)}</span></td>
            <td class="mono">${escapeHtml(e.entityType)}</td>
            <td class="mono">${escapeHtml(e.entityId)}</td>
            <td>${escapeHtml(e.details)}</td>
          </tr>`
      )
      .join('');
  } catch (err) {
    handleError(err);
  }
}

function initListeners() {
  document.querySelectorAll('.tab-btn').forEach((btn) => {
    btn.addEventListener('click', () => switchTab(btn.dataset.tab));
  });

  els.btnLoadBoard.addEventListener('click', loadBoard);
  els.boardCenterFilter.addEventListener('change', renderBoard);
  els.btnLoadPeriod.addEventListener('click', loadPeriodReport);
  els.btnRefreshIncidents.addEventListener('click', loadIncidents);
  els.btnRefreshAudit.addEventListener('click', loadAuditLog);

  els.btnExportCsv.addEventListener('click', () => {
    const url = gateway.exportReportUrl({
      employeeId: els.periodEmployee.value,
      from: els.periodFrom.value,
      to: els.periodTo.value,
      format: 'csv'
    });
    window.open(url, '_blank');
  });

  els.btnExportJson.addEventListener('click', () => {
    const url = gateway.exportReportUrl({
      employeeId: els.periodEmployee.value,
      from: els.periodFrom.value,
      to: els.periodTo.value,
      format: 'json'
    });
    window.open(url, '_blank');
  });

  els.btnCancelJustify.addEventListener('click', () => {
    els.justifyModal.classList.remove('open');
  });

  els.btnConfirmJustify.addEventListener('click', async () => {
    if (!state.activeIncidentId) return;
    const actor = els.justifyActor.value.trim() || 'Coordinación RRHH';
    const text = els.justifyReason.value.trim();

    try {
      if (state.activeIncidentAction === 'resolve') {
        await gateway.resolveIncident(state.activeIncidentId, { note: text, actor });
        els.justifyModal.classList.remove('open');
        showFeedback('success', 'Incidencia resuelta.', `Incidencia marcada como RESOLVED y trazada en auditoría (${state.activeIncidentId}).`);
      } else {
        await gateway.justifyIncident(state.activeIncidentId, { justification: text, actor });
        els.justifyModal.classList.remove('open');
        showFeedback('success', 'Incidencia justificada.', `Registro actualizado y trazado en auditoría (${state.activeIncidentId}).`);
      }
      await loadIncidents();
      await loadBoard();
    } catch (err) {
      handleError(err);
    }
  });
}

async function init() {
  els.boardDate.value = todayIso();
  els.periodFrom.value = shiftDateIso(-5);
  els.periodTo.value = todayIso();

  initListeners();
  await bindHealthPill(gateway, els.healthPill);
  try {
    await loadEmployees();
    await loadBoard();
    await loadPeriodReport();
    const initialTab = new URLSearchParams(window.location.search).get('tab');
    if (initialTab && ['board', 'period', 'incidents', 'audit'].includes(initialTab)) {
      switchTab(initialTab);
    }
  } catch (err) {
    handleError(err);
  }
}

init();
