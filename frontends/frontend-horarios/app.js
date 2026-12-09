import { HttpPresenceGateway, ApiContractError } from '/shared/httpPresenceGateway.js';
import {
  bindHealthPill,
  DAY_LABELS,
  escapeHtml,
  EXCEPTION_TYPE_LABELS,
  renderSlotChips,
  SCHEDULE_TYPE_LABELS,
  shiftDateIso,
  todayIso
} from '/shared/uiHelpers.js';

const gateway = new HttpPresenceGateway();

const state = {
  employees: [],
  schedules: [],
  employeeMap: new Map(),
  scheduleMap: new Map(),
  editingScheduleId: null
};

const els = {
  healthPill: document.getElementById('healthPill'),
  feedbackBanner: document.getElementById('feedbackBanner'),
  scheduleForm: document.getElementById('scheduleForm'),
  scheduleFormTitle: document.getElementById('scheduleFormTitle'),
  scheduleFormSubtitle: document.getElementById('scheduleFormSubtitle'),
  btnSaveSchedule: document.getElementById('btnSaveSchedule'),
  btnCancelEdit: document.getElementById('btnCancelEdit'),
  schCode: document.getElementById('schCode'),
  schType: document.getElementById('schType'),
  schName: document.getElementById('schName'),
  schCenter: document.getElementById('schCenter'),
  schGrace: document.getElementById('schGrace'),
  schDesc: document.getElementById('schDesc'),
  daysPicker: document.getElementById('daysPicker'),
  slotsContainer: document.getElementById('slotsContainer'),
  btnAddSlot: document.getElementById('btnAddSlot'),
  btnReloadSchedules: document.getElementById('btnReloadSchedules'),
  schedulesList: document.getElementById('schedulesList'),
  assignmentForm: document.getElementById('assignmentForm'),
  asnEmployee: document.getElementById('asnEmployee'),
  asnSchedule: document.getElementById('asnSchedule'),
  asnStart: document.getElementById('asnStart'),
  asnEnd: document.getElementById('asnEnd'),
  asnNotes: document.getElementById('asnNotes'),
  assignmentsTableBody: document.getElementById('assignmentsTableBody'),
  employeeForm: document.getElementById('employeeForm'),
  empCode: document.getElementById('empCode'),
  empCenter: document.getElementById('empCenter'),
  empName: document.getElementById('empName'),
  empDept: document.getElementById('empDept'),
  empRole: document.getElementById('empRole'),
  exceptionForm: document.getElementById('exceptionForm'),
  excEmployee: document.getElementById('excEmployee'),
  excDate: document.getElementById('excDate'),
  excType: document.getElementById('excType'),
  excSlotFields: document.getElementById('excSlotFields'),
  excSlotLabel: document.getElementById('excSlotLabel'),
  excSlotStart: document.getElementById('excSlotStart'),
  excSlotEnd: document.getElementById('excSlotEnd'),
  excCrossesMidnight: document.getElementById('excCrossesMidnight'),
  excReason: document.getElementById('excReason'),
  exceptionsTableBody: document.getElementById('exceptionsTableBody'),
  holidayForm: document.getElementById('holidayForm'),
  holDate: document.getElementById('holDate'),
  holName: document.getElementById('holName'),
  holCenter: document.getElementById('holCenter'),
  holidaysTableBody: document.getElementById('holidaysTableBody')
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
    showFeedback('error', 'Error de validación / backend:', err.message, err.errorCode, err.status);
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
}

function addSlotRow({ label = 'Tramo', startTime = '08:00', endTime = '15:00', crossesMidnight = false } = {}) {
  const row = document.createElement('div');
  row.className = 'slot-row';
  row.innerHTML = `
    <input type="text" class="slot-label" value="${escapeHtml(label)}" placeholder="Nombre tramo" required />
    <input type="time" class="slot-start" value="${escapeHtml(startTime)}" required />
    <input type="time" class="slot-end" value="${escapeHtml(endTime)}" required />
    <label class="checkbox-inline" title="Cruza medianoche (+1 día)">
      <input type="checkbox" class="slot-midnight" ${crossesMidnight ? 'checked' : ''} /> +1d
    </label>
    <button type="button" class="btn btn-outline btn-sm btn-remove-slot">&times;</button>
  `;
  row.querySelector('.btn-remove-slot').addEventListener('click', () => {
    if (els.slotsContainer.children.length > 1) {
      row.remove();
    }
  });
  els.slotsContainer.appendChild(row);
}

function applyPreset(preset) {
  els.slotsContainer.innerHTML = '';
  const dayInputs = [...els.daysPicker.querySelectorAll('input[type="checkbox"]')];

  if (preset === 'CONTINUOUS') {
    els.schCode.value = 'HOR-OFI-VERANO';
    els.schType.value = 'CONTINUOUS';
    els.schName.value = 'Oficina - Jornada Intensiva';
    els.schCenter.value = 'OFICINA_CENTRAL';
    els.schGrace.value = 10;
    els.schDesc.value = 'Horario corrido de oficina L-V de 08:00 a 15:00.';
    dayInputs.forEach((cb) => (cb.checked = !['SATURDAY', 'SUNDAY'].includes(cb.value)));
    addSlotRow({ label: 'Jornada continua', startTime: '08:00', endTime: '15:00', crossesMidnight: false });
  } else if (preset === 'SPLIT') {
    els.schCode.value = 'HOR-TIENDA-01';
    els.schType.value = 'SPLIT';
    els.schName.value = 'Tienda / Restaurante - Horario Partido';
    els.schCenter.value = 'RESTAURANTE_ATLANTICO';
    els.schGrace.value = 10;
    els.schDesc.value = 'Dos bloques diarios con pausa intermedia no computable.';
    dayInputs.forEach((cb) => (cb.checked = cb.value !== 'MONDAY'));
    addSlotRow({ label: 'Turno mañana', startTime: '10:00', endTime: '14:00', crossesMidnight: false });
    addSlotRow({ label: 'Turno tarde', startTime: '17:00', endTime: '21:00', crossesMidnight: false });
  } else if (preset === 'SHIFT_GUARD') {
    els.schCode.value = 'HOR-HOS-GUARDIA';
    els.schType.value = 'SHIFT_GUARD';
    els.schName.value = 'Hospital - Turnos y Guardias 24h';
    els.schCenter.value = 'HOSPITAL_INSULAR';
    els.schGrace.value = 10;
    els.schDesc.value = 'Cobertura continua con turnos diurnos, nocturnos (+1d) y guardias 24h.';
    dayInputs.forEach((cb) => (cb.checked = true));
    addSlotRow({ label: 'Turno Mañana', startTime: '08:00', endTime: '15:00', crossesMidnight: false });
    addSlotRow({ label: 'Turno Tarde', startTime: '15:00', endTime: '22:00', crossesMidnight: false });
    addSlotRow({ label: 'Turno Noche', startTime: '22:00', endTime: '08:00', crossesMidnight: true });
    addSlotRow({ label: 'Guardia 24h', startTime: '08:00', endTime: '08:00', crossesMidnight: true });
  }
}

async function loadAllData() {
  const [employees, schedules, assignments, exceptions, holidays] = await Promise.all([
    gateway.listEmployees(),
    gateway.listSchedules(),
    gateway.listAssignments(),
    gateway.listShiftExceptions(),
    gateway.listHolidays()
  ]);

  state.employees = employees;
  state.schedules = schedules;
  state.employeeMap = new Map(employees.map((e) => [e.id, e]));
  state.scheduleMap = new Map(schedules.map((s) => [s.id, s]));

  populateSelectors();
  renderSchedules(schedules);
  renderAssignments(assignments);
  renderExceptions(exceptions);
  renderHolidays(holidays);
}

function populateSelectors() {
  const empOpts = state.employees
    .map((e) => `<option value="${escapeHtml(e.id)}">${escapeHtml(e.code)} · ${escapeHtml(e.fullName)} (${escapeHtml(e.workCenter)})</option>`)
    .join('');
  els.asnEmployee.innerHTML = empOpts;
  els.excEmployee.innerHTML = empOpts;

  els.asnSchedule.innerHTML = state.schedules
    .map((s) => `<option value="${escapeHtml(s.id)}">${escapeHtml(s.code)} · ${escapeHtml(s.name)} [${SCHEDULE_TYPE_LABELS[s.type] || s.type}]</option>`)
    .join('');
}

function normalizeTimeValue(timeStr) {
  if (!timeStr) return '08:00';
  return String(timeStr).slice(0, 5);
}

function setScheduleFormMode(schedule = null) {
  if (schedule) {
    state.editingScheduleId = schedule.id;
    els.scheduleFormTitle.textContent = `Editar horario · ${schedule.code}`;
    els.scheduleFormSubtitle.textContent = `Modificando ${schedule.name} (${schedule.id}) vía PUT /api/schedules/${schedule.id}`;
    els.btnSaveSchedule.textContent = 'Actualizar horario';
    els.btnCancelEdit.classList.remove('hidden');

    els.schCode.value = schedule.code || '';
    els.schType.value = schedule.type || 'CONTINUOUS';
    els.schName.value = schedule.name || '';
    els.schCenter.value = schedule.workCenter || '';
    els.schGrace.value = schedule.graceMinutes ?? 10;
    els.schDesc.value = schedule.description || '';

    const workingDaysSet = new Set(schedule.workingDays || []);
    els.daysPicker.querySelectorAll('input[type="checkbox"]').forEach((cb) => {
      cb.checked = workingDaysSet.has(cb.value);
    });

    els.slotsContainer.innerHTML = '';
    const slots = schedule.slots && schedule.slots.length ? schedule.slots : [{}];
    slots.forEach((slot) =>
      addSlotRow({
        label: slot.label || 'Tramo',
        startTime: normalizeTimeValue(slot.startTime),
        endTime: normalizeTimeValue(slot.endTime),
        crossesMidnight: Boolean(slot.crossesMidnight)
      })
    );
  } else {
    state.editingScheduleId = null;
    els.scheduleFormTitle.textContent = 'Definir nuevo horario';
    els.scheduleFormSubtitle.textContent = 'Corrido (1 tramo), Partido (2+ tramos) o Turnos/Guardias (con cruce de medianoche)';
    els.btnSaveSchedule.textContent = 'Guardar horario';
    els.btnCancelEdit.classList.add('hidden');
  }
  renderSchedules(state.schedules);
}

async function startEditSchedule(scheduleId) {
  try {
    const fresh = await gateway.getSchedule(scheduleId);
    setScheduleFormMode(fresh);
    els.scheduleForm.scrollIntoView({ behavior: 'smooth', block: 'start' });
    showFeedback('info', 'Modo edición activo:', `Editando ${fresh.code} · ${fresh.name}. Guarda los cambios o pulsa Cancelar edición.`);
  } catch (err) {
    handleError(err);
  }
}

async function deleteScheduleById(scheduleId, scheduleLabel) {
  const confirmed = window.confirm(
    `¿Eliminar el horario "${scheduleLabel}"?\n\nEsta acción borrará también las asignaciones vinculadas a este horario y quedará registrada en auditoría.`
  );
  if (!confirmed) return;

  try {
    await gateway.deleteSchedule(scheduleId, 'admin-horarios');
    if (state.editingScheduleId === scheduleId) {
      setScheduleFormMode(null);
      applyPreset('CONTINUOUS');
    }
    showFeedback('success', 'Horario eliminado.', `Se eliminó "${scheduleLabel}" (${scheduleId}) mediante DELETE /api/schedules/${scheduleId}.`);
    await loadAllData();
  } catch (err) {
    handleError(err);
  }
}

const DAY_ORDER = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];

function renderSchedules(schedules) {
  if (!schedules.length) {
    els.schedulesList.innerHTML = '<p class="muted">No hay horarios definidos.</p>';
    return;
  }

  const badgeClass = {
    CONTINUOUS: 'badge-green',
    SPLIT: 'badge-amber',
    SHIFT_GUARD: 'badge-purple'
  };

  els.schedulesList.innerHTML = schedules
    .map((s) => {
      const sortedDays = [...(s.workingDays || [])].sort(
        (a, b) => DAY_ORDER.indexOf(a) - DAY_ORDER.indexOf(b)
      );
      const daysText = sortedDays.map((d) => DAY_LABELS[d] || d).join(', ');
      const isEditing = state.editingScheduleId === s.id;
      return `
        <article class="schedule-item type-${escapeHtml(s.type)}${isEditing ? ' editing' : ''}">
          <div class="schedule-item-top">
            <div>
              <strong>${escapeHtml(s.name)}</strong>
              <span class="mono muted" style="margin-left:8px;">${escapeHtml(s.code)}</span>
              <div class="muted">${escapeHtml(s.description || '')}</div>
            </div>
            <span class="badge ${badgeClass[s.type] || 'badge-gray'}">${escapeHtml(SCHEDULE_TYPE_LABELS[s.type] || s.type)}</span>
          </div>
          <div class="schedule-meta">
            <span><strong>Centro:</strong> ${escapeHtml(s.workCenter)}</span>
            <span><strong>Días:</strong> ${escapeHtml(daysText)}</span>
            <span><strong>Cortesía:</strong> ${s.graceMinutes} min</span>
          </div>
          <div class="schedule-item-footer">
            <div>${renderSlotChips(s.slots)}</div>
            <div class="schedule-item-actions">
              <button type="button" class="btn btn-outline btn-sm btn-edit-schedule" data-id="${escapeHtml(s.id)}">
                ${isEditing ? 'Editando...' : 'Editar'}
              </button>
              <button type="button" class="btn btn-danger-outline btn-sm btn-delete-schedule" data-id="${escapeHtml(s.id)}" data-label="${escapeHtml(`${s.code} · ${s.name}`)}">
                Eliminar
              </button>
            </div>
          </div>
        </article>`;
    })
    .join('');

  els.schedulesList.querySelectorAll('.btn-edit-schedule').forEach((btn) => {
    btn.addEventListener('click', () => startEditSchedule(btn.dataset.id));
  });

  els.schedulesList.querySelectorAll('.btn-delete-schedule').forEach((btn) => {
    btn.addEventListener('click', () => deleteScheduleById(btn.dataset.id, btn.dataset.label));
  });
}

function renderAssignments(assignments) {
  if (!assignments.length) {
    els.assignmentsTableBody.innerHTML = '<tr><td colspan="6" class="muted">Sin asignaciones registradas.</td></tr>';
    return;
  }
  els.assignmentsTableBody.innerHTML = assignments
    .map((a) => {
      const emp = state.employeeMap.get(a.employeeId);
      const sch = state.scheduleMap.get(a.scheduleId);
      return `
        <tr>
          <td class="mono">${escapeHtml(a.id)}</td>
          <td>${escapeHtml(emp ? `${emp.code} · ${emp.fullName}` : a.employeeId)}</td>
          <td><strong>${escapeHtml(sch ? sch.name : a.scheduleId)}</strong></td>
          <td class="mono">${escapeHtml(a.startDate)}</td>
          <td class="mono">${escapeHtml(a.endDate)}</td>
          <td class="muted">${escapeHtml(a.notes || '-')}</td>
        </tr>`;
    })
    .join('');
}

function renderExceptions(exceptions) {
  if (!exceptions.length) {
    els.exceptionsTableBody.innerHTML = '<tr><td colspan="6" class="muted">Sin guardias ni excepciones programadas.</td></tr>';
    return;
  }
  els.exceptionsTableBody.innerHTML = exceptions
    .map((ex) => {
      const emp = state.employeeMap.get(ex.employeeId);
      const slotHtml = ex.customSlot ? renderSlotChips([ex.customSlot]) : '<span class="muted">Sin tramo (descanso/permiso)</span>';
      return `
        <tr>
          <td class="mono"><strong>${escapeHtml(ex.date)}</strong></td>
          <td>${escapeHtml(emp ? `${emp.code} · ${emp.fullName}` : ex.employeeId)}</td>
          <td><span class="badge ${ex.type === 'GUARD_DUTY' ? 'badge-purple' : 'badge-blue'}">${escapeHtml(EXCEPTION_TYPE_LABELS[ex.type] || ex.type)}</span></td>
          <td>${slotHtml}</td>
          <td>${escapeHtml(ex.reason)}</td>
          <td><button class="btn btn-outline btn-sm btn-del-exc" data-id="${escapeHtml(ex.id)}">Eliminar</button></td>
        </tr>`;
    })
    .join('');

  document.querySelectorAll('.btn-del-exc').forEach((btn) => {
    btn.addEventListener('click', async () => {
      try {
        await gateway.deleteShiftException(btn.dataset.id, 'admin-horarios');
        showFeedback('success', 'Excepción eliminada.', `Registro ${btn.dataset.id} borrado y trazado en auditoría.`);
        await loadAllData();
      } catch (err) {
        handleError(err);
      }
    });
  });
}

function renderHolidays(holidays) {
  if (!holidays.length) {
    els.holidaysTableBody.innerHTML = '<tr><td colspan="4" class="muted">Sin festivos registrados.</td></tr>';
    return;
  }
  els.holidaysTableBody.innerHTML = holidays
    .map(
      (h) => `
        <tr>
          <td class="mono"><strong>${escapeHtml(h.date)}</strong></td>
          <td>${escapeHtml(h.name)}</td>
          <td><span class="badge ${h.workCenter === 'ALL' ? 'badge-blue' : 'badge-amber'}">${escapeHtml(h.workCenter)}</span></td>
          <td><button class="btn btn-outline btn-sm btn-del-hol" data-id="${escapeHtml(h.id)}">Eliminar</button></td>
        </tr>`
    )
    .join('');

  document.querySelectorAll('.btn-del-hol').forEach((btn) => {
    btn.addEventListener('click', async () => {
      try {
        await gateway.deleteHoliday(btn.dataset.id, 'admin-horarios');
        showFeedback('success', 'Festivo eliminado.', `Registro ${btn.dataset.id} eliminado.`);
        await loadAllData();
      } catch (err) {
        handleError(err);
      }
    });
  });
}

function initListeners() {
  document.querySelectorAll('.tab-btn').forEach((btn) => {
    btn.addEventListener('click', () => switchTab(btn.dataset.tab));
  });

  document.querySelectorAll('[data-preset]').forEach((btn) => {
    btn.addEventListener('click', () => applyPreset(btn.dataset.preset));
  });

  els.btnAddSlot.addEventListener('click', () => addSlotRow());
  els.btnReloadSchedules.addEventListener('click', loadAllData);
  els.btnCancelEdit.addEventListener('click', () => {
    setScheduleFormMode(null);
    applyPreset('CONTINUOUS');
    showFeedback('info', 'Edición cancelada.', 'El formulario vuelve al modo de creación de nuevo horario.');
  });

  els.excType.addEventListener('change', () => {
    const needsSlot = ['GUARD_DUTY', 'SHIFT_OVERRIDE'].includes(els.excType.value);
    els.excSlotFields.style.display = needsSlot ? 'block' : 'none';
  });

  els.scheduleForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    const workingDays = [...els.daysPicker.querySelectorAll('input:checked')].map((cb) => cb.value);
    const slots = [...els.slotsContainer.querySelectorAll('.slot-row')].map((row) => ({
      label: row.querySelector('.slot-label').value.trim(),
      startTime: row.querySelector('.slot-start').value,
      endTime: row.querySelector('.slot-end').value,
      crossesMidnight: row.querySelector('.slot-midnight').checked
    }));

    const payload = {
      code: els.schCode.value.trim(),
      name: els.schName.value.trim(),
      description: els.schDesc.value.trim(),
      type: els.schType.value,
      workCenter: els.schCenter.value.trim(),
      workingDays,
      slots,
      graceMinutes: Number(els.schGrace.value),
      actor: 'admin-horarios'
    };

    try {
      if (state.editingScheduleId) {
        const saved = await gateway.updateSchedule(state.editingScheduleId, payload);
        setScheduleFormMode(null);
        applyPreset('CONTINUOUS');
        showFeedback('success', 'Horario actualizado correctamente.', `${saved.code} · ${saved.name}`);
      } else {
        const saved = await gateway.createSchedule(payload);
        showFeedback('success', 'Horario creado correctamente.', `${saved.code} · ${saved.name}`);
      }
      await loadAllData();
    } catch (err) {
      handleError(err);
    }
  });

  els.assignmentForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
      const saved = await gateway.assignSchedule({
        employeeId: els.asnEmployee.value,
        scheduleId: els.asnSchedule.value,
        startDate: els.asnStart.value,
        endDate: els.asnEnd.value,
        notes: els.asnNotes.value.trim(),
        actor: 'admin-horarios'
      });
      showFeedback('success', 'Horario asignado.', `Asignación ${saved.id} registrada (${saved.startDate} a ${saved.endDate}).`);
      els.asnNotes.value = '';
      await loadAllData();
    } catch (err) {
      handleError(err);
    }
  });

  els.employeeForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
      const saved = await gateway.createEmployee({
        code: els.empCode.value.trim(),
        fullName: els.empName.value.trim(),
        department: els.empDept.value.trim(),
        workCenter: els.empCenter.value,
        role: els.empRole.value.trim(),
        actor: 'admin-horarios'
      });
      showFeedback('success', 'Empleado registrado.', `${saved.code} · ${saved.fullName}`);
      els.employeeForm.reset();
      await loadAllData();
    } catch (err) {
      handleError(err);
    }
  });

  els.exceptionForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    const type = els.excType.value;
    const needsSlot = ['GUARD_DUTY', 'SHIFT_OVERRIDE'].includes(type);
    const customSlot = needsSlot
      ? {
          label: els.excSlotLabel.value.trim(),
          startTime: els.excSlotStart.value,
          endTime: els.excSlotEnd.value,
          crossesMidnight: els.excCrossesMidnight.checked
        }
      : null;

    try {
      const saved = await gateway.registerShiftException({
        employeeId: els.excEmployee.value,
        date: els.excDate.value,
        type,
        customSlot,
        reason: els.excReason.value.trim(),
        actor: 'admin-horarios'
      });
      showFeedback('success', 'Guardia / excepción registrada.', `${saved.type} para el ${saved.date}.`);
      els.excReason.value = '';
      await loadAllData();
    } catch (err) {
      handleError(err);
    }
  });

  els.holidayForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
      const saved = await gateway.createHoliday({
        date: els.holDate.value,
        name: els.holName.value.trim(),
        workCenter: els.holCenter.value,
        actor: 'admin-horarios'
      });
      showFeedback('success', 'Festivo añadido.', `${saved.name} (${saved.date}) para ${saved.workCenter}.`);
      els.holName.value = '';
      await loadAllData();
    } catch (err) {
      handleError(err);
    }
  });
}

async function init() {
  els.asnStart.value = todayIso();
  els.asnEnd.value = shiftDateIso(180);
  els.excDate.value = todayIso();
  els.holDate.value = shiftDateIso(14);
  applyPreset('CONTINUOUS');

  initListeners();
  await bindHealthPill(gateway, els.healthPill);
  try {
    await loadAllData();
  } catch (err) {
    handleError(err);
  }
}

init();
