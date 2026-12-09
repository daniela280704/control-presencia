/**
 * Adaptador HTTP+JSON sustituible para la comunicación entre los frontends y el backend.
 * Ninguna aplicación frontend accede directamente a la base de datos.
 */

export class ApiContractError extends Error {
  constructor({ status, errorCode, message, path, timestamp }) {
    super(message || 'Error de comunicación con el backend');
    this.name = 'ApiContractError';
    this.status = status || 0;
    this.errorCode = errorCode || 'NETWORK_ERROR';
    this.path = path || '';
    this.timestamp = timestamp || new Date().toISOString();
  }
}

export function resolveApiBaseUrl() {
  const params = new URLSearchParams(window.location.search);
  const fromQuery = params.get('api');
  if (fromQuery) {
    localStorage.setItem('control_presencia_api_url', fromQuery);
    return fromQuery.replace(/\/+$/, '');
  }
  const saved = localStorage.getItem('control_presencia_api_url');
  return (saved || 'http://localhost:8080/api').replace(/\/+$/, '');
}

export class HttpPresenceGateway {
  constructor(baseUrl = resolveApiBaseUrl()) {
    this.baseUrl = baseUrl.replace(/\/+$/, '');
  }

  setBaseUrl(url) {
    this.baseUrl = url.replace(/\/+$/, '');
    localStorage.setItem('control_presencia_api_url', this.baseUrl);
  }

  async request(path, options = {}) {
    const url = `${this.baseUrl}${path}`;
    const headers = { ...(options.headers || {}) };
    if (options.body !== undefined) {
      headers['Content-Type'] = 'application/json';
    }

    let response;
    try {
      response = await fetch(url, {
        ...options,
        headers,
        body: options.body !== undefined ? JSON.stringify(options.body) : undefined
      });
    } catch (networkErr) {
      throw new ApiContractError({
        status: 0,
        errorCode: 'BACKEND_UNREACHABLE',
        message: `No se pudo conectar con el backend en ${this.baseUrl}. Comprueba que el servidor Java esté arrancado.`,
        path
      });
    }

    if (response.status === 204) {
      return null;
    }

    const contentType = response.headers.get('content-type') || '';
    const payload = contentType.includes('application/json')
      ? await response.json()
      : await response.text();

    if (!response.ok) {
      if (typeof payload === 'object' && payload !== null) {
        throw new ApiContractError(payload);
      }
      throw new ApiContractError({
        status: response.status,
        errorCode: 'HTTP_ERROR',
        message: String(payload || response.statusText),
        path
      });
    }
    return payload;
  }

  // Health
  health() {
    return this.request('/health');
  }

  // Employees
  listEmployees() {
    return this.request('/employees');
  }

  createEmployee(data) {
    return this.request('/employees', { method: 'POST', body: data });
  }

  // Clock Events
  registerClockEvent(data) {
    return this.request('/clock-events', { method: 'POST', body: data });
  }

  listClockEvents({ employeeId, from, to, limit } = {}) {
    const params = new URLSearchParams();
    if (employeeId) params.set('employeeId', employeeId);
    if (from) params.set('from', from);
    if (to) params.set('to', to);
    if (limit) params.set('limit', String(limit));
    const qs = params.toString();
    return this.request(`/clock-events${qs ? '?' + qs : ''}`);
  }

  // Attendance Queries
  getCurrentPresenceBoard({ date, now } = {}) {
    const params = new URLSearchParams();
    if (date) params.set('date', date);
    if (now) params.set('now', now);
    const qs = params.toString();
    return this.request(`/attendance/current${qs ? '?' + qs : ''}`);
  }

  getDailySummary({ employeeId, date, now }) {
    const params = new URLSearchParams({ employeeId });
    if (date) params.set('date', date);
    if (now) params.set('now', now);
    return this.request(`/attendance/daily?${params.toString()}`);
  }

  getPeriodReport({ employeeId, from, to, now }) {
    const params = new URLSearchParams({ employeeId, from, to });
    if (now) params.set('now', now);
    return this.request(`/attendance/period?${params.toString()}`);
  }

  exportReportUrl({ employeeId, from, to, format = 'csv' }) {
    const params = new URLSearchParams({ employeeId, from, to, format });
    return `${this.baseUrl}/reports/export?${params.toString()}`;
  }

  // Schedules, Assignments & Shift Exceptions
  listSchedules() {
    return this.request('/schedules');
  }

  getSchedule(id) {
    return this.request(`/schedules/${encodeURIComponent(id)}`);
  }

  createSchedule(data) {
    return this.request('/schedules', { method: 'POST', body: data });
  }

  updateSchedule(id, data) {
    return this.request(`/schedules/${encodeURIComponent(id)}`, { method: 'PUT', body: data });
  }

  deleteSchedule(id, actor = 'admin') {
    return this.request(`/schedules/${encodeURIComponent(id)}?actor=${encodeURIComponent(actor)}`, { method: 'DELETE' });
  }

  listAssignments(employeeId) {
    const qs = employeeId ? `?employeeId=${encodeURIComponent(employeeId)}` : '';
    return this.request(`/assignments${qs}`);
  }

  assignSchedule(data) {
    return this.request('/assignments', { method: 'POST', body: data });
  }

  listShiftExceptions(employeeId) {
    const qs = employeeId ? `?employeeId=${encodeURIComponent(employeeId)}` : '';
    return this.request(`/shift-exceptions${qs}`);
  }

  registerShiftException(data) {
    return this.request('/shift-exceptions', { method: 'POST', body: data });
  }

  deleteShiftException(id, actor = 'admin') {
    return this.request(`/shift-exceptions/${encodeURIComponent(id)}?actor=${encodeURIComponent(actor)}`, { method: 'DELETE' });
  }

  // Incidents
  listIncidents({ employeeId, from, to, type, status } = {}) {
    const params = new URLSearchParams();
    if (employeeId) params.set('employeeId', employeeId);
    if (from) params.set('from', from);
    if (to) params.set('to', to);
    if (type) params.set('type', type);
    if (status) params.set('status', status);
    const qs = params.toString();
    return this.request(`/incidents${qs ? '?' + qs : ''}`);
  }

  justifyIncident(id, { justification, actor }) {
    return this.request(`/incidents/${encodeURIComponent(id)}/justify`, {
      method: 'PATCH',
      body: { justification, actor }
    });
  }

  resolveIncident(id, { note, actor }) {
    return this.request(`/incidents/${encodeURIComponent(id)}/resolve`, {
      method: 'PATCH',
      body: { note, actor }
    });
  }

  // Holidays
  listHolidays() {
    return this.request('/holidays');
  }

  createHoliday(data) {
    return this.request('/holidays', { method: 'POST', body: data });
  }

  deleteHoliday(id, actor = 'admin') {
    return this.request(`/holidays/${encodeURIComponent(id)}?actor=${encodeURIComponent(actor)}`, { method: 'DELETE' });
  }

  // Audit Log
  listAuditLogs(limit = 60) {
    return this.request(`/audit-logs?limit=${limit}`);
  }
}
