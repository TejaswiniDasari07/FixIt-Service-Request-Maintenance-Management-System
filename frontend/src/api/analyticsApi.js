import { apiRequest, API_BASE_URL } from './client';

function buildQuery(startDate, endDate) {
  const params = new URLSearchParams();
  if (startDate) params.set('startDate', startDate);
  if (endDate) params.set('endDate', endDate);
  const qs = params.toString();
  return qs ? `?${qs}` : '';
}

export const analyticsApi = {
  getOverview: (startDate, endDate) =>
    apiRequest(`/api/analytics/overview${buildQuery(startDate, endDate)}`),

  getByStatus: (startDate, endDate) =>
    apiRequest(`/api/analytics/requests-by-status${buildQuery(startDate, endDate)}`),

  getByCategory: (startDate, endDate) =>
    apiRequest(`/api/analytics/requests-by-category${buildQuery(startDate, endDate)}`),

  getByPriority: (startDate, endDate) =>
    apiRequest(`/api/analytics/requests-by-priority${buildQuery(startDate, endDate)}`),

  getByLocationType: (startDate, endDate) =>
    apiRequest(`/api/analytics/requests-by-location-type${buildQuery(startDate, endDate)}`),

  getMonthlyTrends: (startDate, endDate) =>
    apiRequest(`/api/analytics/monthly-trends${buildQuery(startDate, endDate)}`),

  getWeeklyTrends: (startDate, endDate) =>
    apiRequest(`/api/analytics/weekly-trends${buildQuery(startDate, endDate)}`),

  getTechnicianPerformance: (startDate, endDate) =>
    apiRequest(`/api/analytics/technician-performance${buildQuery(startDate, endDate)}`),

  getAiPerformance: (startDate, endDate) =>
    apiRequest(`/api/analytics/ai-performance${buildQuery(startDate, endDate)}`),

  downloadReport: async (format, startDate, endDate) => {
    const ext = format === 'excel' ? 'xlsx' : format;
    const response = await fetch(
      `${API_BASE_URL}/api/reports/${format}${buildQuery(startDate, endDate)}`,
      { credentials: 'include' }
    );

    if (!response.ok) {
      let msg = `Report download failed (${response.status})`;
      try {
        const data = await response.json();
        if (data?.message) msg = data.message;
      } catch {
        // ignore JSON parse failure
      }
      throw new Error(msg);
    }

    const blob = await response.blob();
    const url = window.URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `maintenance_report.${ext}`;
    document.body.appendChild(link);
    link.click();
    link.remove();
    window.URL.revokeObjectURL(url);
  }
};
