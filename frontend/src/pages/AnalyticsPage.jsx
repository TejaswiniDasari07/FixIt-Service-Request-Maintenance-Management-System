import { useState, useEffect } from 'react';
import {
  ResponsiveContainer,
  PieChart,
  Pie,
  Cell,
  BarChart,
  Bar,
  LineChart,
  Line,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  Legend
} from 'recharts';
import { analyticsApi } from './../api/analyticsApi';
import './Analytics.css';

const STATUS_COLORS = {
  PENDING: '#d97706',
  IN_PROGRESS: '#2454a6',
  COMPLETED: '#16a34a',
  CANCELLED: '#64748b'
};

const PRIORITY_COLORS = {
  LOW: '#64748b',
  MEDIUM: '#2563eb',
  HIGH: '#d97706',
  CRITICAL: '#dc2626'
};

const CATEGORY_COLORS = ['#2454a6', '#0ea5e9', '#16a34a', '#d97706', '#7c3aed', '#ec4899', '#64748b'];

function toIsoDate(date) {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

function getPresetDates(preset) {
  const today = new Date();
  const end = toIsoDate(today);
  if (preset === 'ALL') return { startDate: '', endDate: '' };
  if (preset === 'TODAY') return { startDate: end, endDate: end };
  const start = new Date(today);
  if (preset === '7D') start.setDate(today.getDate() - 6);
  if (preset === '30D') start.setDate(today.getDate() - 29);
  if (preset === '3M') start.setMonth(today.getMonth() - 3);
  return { startDate: toIsoDate(start), endDate: end };
}

export default function AnalyticsPage() {
  const [preset, setPreset] = useState('ALL');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');

  const [overview, setOverview] = useState(null);
  const [byStatus, setByStatus] = useState([]);
  const [byCategory, setByCategory] = useState([]);
  const [byPriority, setByPriority] = useState([]);
  const [byLocationType, setByLocationType] = useState([]);
  const [monthlyTrends, setMonthlyTrends] = useState([]);
  const [weeklyTrends, setWeeklyTrends] = useState([]);
  const [techPerformance, setTechPerformance] = useState([]);
  const [aiPerformance, setAiPerformance] = useState(null);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [downloading, setDownloading] = useState('');

  const applyPreset = (key) => {
    setPreset(key);
    if (key !== 'CUSTOM') {
      const dates = getPresetDates(key);
      setStartDate(dates.startDate);
      setEndDate(dates.endDate);
    }
  };

  useEffect(() => {
    let active = true;

    const loadAnalytics = async () => {
      try {
        const [ov, st, cat, pri, loc, mo, wk, tech, ai] = await Promise.all([
          analyticsApi.getOverview(startDate, endDate),
          analyticsApi.getByStatus(startDate, endDate),
          analyticsApi.getByCategory(startDate, endDate),
          analyticsApi.getByPriority(startDate, endDate),
          analyticsApi.getByLocationType(startDate, endDate),
          analyticsApi.getMonthlyTrends(startDate, endDate),
          analyticsApi.getWeeklyTrends(startDate, endDate),
          analyticsApi.getTechnicianPerformance(startDate, endDate),
          analyticsApi.getAiPerformance(startDate, endDate)
        ]);
        if (!active) return;
        setOverview(ov);
        setByStatus(st);
        setByCategory(cat);
        setByPriority(pri);
        setByLocationType(loc);
        setMonthlyTrends(mo);
        setWeeklyTrends(wk);
        setTechPerformance(tech);
        setAiPerformance(ai);
        setError('');
      } catch (err) {
        if (active) {
          setError(err.message || 'Unable to load analytics data.');
        }
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    };

    loadAnalytics();

    return () => {
      active = false;
    };
  }, [startDate, endDate]);

  const handleExport = async (format) => {
    setDownloading(format);
    setError('');
    try {
      await analyticsApi.downloadReport(format, startDate, endDate);
    } catch (err) {
      setError(err.message || `Failed to export ${format.toUpperCase()} report.`);
    } finally {
      setDownloading('');
    }
  };

  const openVsCompletedData = overview
    ? [
        { label: 'Open (Pending + In Progress)', count: overview.openRequests },
        { label: 'Completed', count: overview.completedRequests }
      ]
    : [];

  const reviewOutcomeData = aiPerformance
    ? [
        { label: 'Accepted', count: aiPerformance.acceptedCount },
        { label: 'Overridden', count: aiPerformance.overriddenCount }
      ].filter((d) => d.count > 0)
    : [];

  const hasStatusData = byStatus.some((d) => d.count > 0);
  const hasPriorityData = byPriority.some((d) => d.count > 0);

  return (
    <div className="analytics-page">
      <div className="analytics-header">
        <div>
          <h1>Analytics &amp; Reports</h1>
          <p>Live operational statistics calculated strictly from MySQL records.</p>
        </div>

        <div className="export-buttons">
          <button
            className="export-btn"
            disabled={Boolean(downloading)}
            onClick={() => handleExport('csv')}
          >
            {downloading === 'csv' ? 'Exporting...' : '⬇ CSV Report'}
          </button>
          <button
            className="export-btn"
            disabled={Boolean(downloading)}
            onClick={() => handleExport('excel')}
          >
            {downloading === 'excel' ? 'Exporting...' : '⬇ Excel (.xlsx)'}
          </button>
          <button
            className="export-btn primary"
            disabled={Boolean(downloading)}
            onClick={() => handleExport('pdf')}
          >
            {downloading === 'pdf' ? 'Exporting...' : '⬇ PDF Report'}
          </button>
        </div>
      </div>

      <div className="date-filter-bar" role="region" aria-label="Date range filters">
        {[
          { key: 'ALL', label: 'All Time' },
          { key: 'TODAY', label: 'Today' },
          { key: '7D', label: 'Last 7 Days' },
          { key: '30D', label: 'Last 30 Days' },
          { key: '3M', label: 'Last 3 Months' }
        ].map((item) => (
          <button
            key={item.key}
            type="button"
            className={`preset-btn ${preset === item.key ? 'active' : ''}`}
            onClick={() => applyPreset(item.key)}
          >
            {item.label}
          </button>
        ))}

        <div className="custom-date-inputs">
          <input
            type="date"
            aria-label="Start date"
            value={startDate}
            onChange={(e) => {
              setPreset('CUSTOM');
              setStartDate(e.target.value);
            }}
          />
          <span>to</span>
          <input
            type="date"
            aria-label="End date"
            value={endDate}
            onChange={(e) => {
              setPreset('CUSTOM');
              setEndDate(e.target.value);
            }}
          />
        </div>
      </div>

      {error && <div className="error-message">{error}</div>}

      {loading ? (
        <div className="analytics-section-card">
          <p className="empty-message">Loading live analytics...</p>
        </div>
      ) : (
        <>
          <section className="kpi-grid-8" aria-label="Key performance indicators">
            <div className="kpi-card">
              <p>Total Requests</p>
              <h2>{overview?.totalRequests ?? 0}</h2>
              <small>{overview?.dateRange}</small>
            </div>
            <div className="kpi-card">
              <p>Pending</p>
              <h2>{overview?.pendingRequests ?? 0}</h2>
              <small>Awaiting action</small>
            </div>
            <div className="kpi-card">
              <p>In Progress</p>
              <h2>{overview?.inProgressRequests ?? 0}</h2>
              <small>Currently active</small>
            </div>
            <div className="kpi-card">
              <p>Completed</p>
              <h2>{overview?.completedRequests ?? 0}</h2>
              <small>Resolved requests</small>
            </div>
            <div className="kpi-card high-kpi">
              <p>High Priority</p>
              <h2>{overview?.highPriorityRequests ?? 0}</h2>
              <small>▲ Warning level</small>
            </div>
            <div className="kpi-card critical-kpi">
              <p>Critical Priority</p>
              <h2>{overview?.criticalPriorityRequests ?? 0}</h2>
              <small>⚠ Urgent level</small>
            </div>
            <div className="kpi-card">
              <p>Total Technicians</p>
              <h2>{overview?.totalTechnicians ?? 0}</h2>
              <small>Registered team</small>
            </div>
            <div className="kpi-card">
              <p>Available Technicians</p>
              <h2>{overview?.availableTechnicians ?? 0}</h2>
              <small>Ready for dispatch</small>
            </div>
          </section>

          <section className="charts-grid" aria-label="Service request analytics charts">
            <div className="chart-card">
              <h3>Requests by Status</h3>
              <p className="chart-sub">Distribution across lifecycle states</p>
              {hasStatusData ? (
                <ResponsiveContainer width="100%" height={260}>
                  <PieChart>
                    <Pie
                      data={byStatus.filter((d) => d.count > 0)}
                      dataKey="count"
                      nameKey="label"
                      cx="50%"
                      cy="50%"
                      innerRadius={55}
                      outerRadius={90}
                      label
                    >
                      {byStatus
                        .filter((d) => d.count > 0)
                        .map((entry) => (
                          <Cell
                            key={entry.label}
                            fill={STATUS_COLORS[entry.label] || '#64748b'}
                          />
                        ))}
                    </Pie>
                    <Tooltip />
                    <Legend />
                  </PieChart>
                </ResponsiveContainer>
              ) : (
                <div className="chart-empty">No requests in selected date range.</div>
              )}
            </div>

            <div className="chart-card">
              <h3>Requests by Category</h3>
              <p className="chart-sub">Final confirmed or predicted maintenance categories</p>
              {byCategory.length > 0 ? (
                <ResponsiveContainer width="100%" height={260}>
                  <BarChart data={byCategory}>
                    <CartesianGrid strokeDasharray="3 3" />
                    <XAxis dataKey="label" tick={{ fontSize: 11 }} />
                    <YAxis allowDecimals={false} />
                    <Tooltip />
                    <Legend />
                    <Bar dataKey="count" name="Requests">
                      {byCategory.map((entry, idx) => (
                        <Cell
                          key={entry.label}
                          fill={CATEGORY_COLORS[idx % CATEGORY_COLORS.length]}
                        />
                      ))}
                    </Bar>
                  </BarChart>
                </ResponsiveContainer>
              ) : (
                <div className="chart-empty">No category records in selected date range.</div>
              )}
            </div>

            <div className="chart-card">
              <h3>Requests by Location Type</h3>
              <p className="chart-sub">Breakdown across Home, Classroom, Laboratory, Office, and more</p>
              {byLocationType.length > 0 ? (
                <ResponsiveContainer width="100%" height={260}>
                  <BarChart data={byLocationType}>
                    <CartesianGrid strokeDasharray="3 3" />
                    <XAxis dataKey="label" tick={{ fontSize: 11 }} />
                    <YAxis allowDecimals={false} />
                    <Tooltip />
                    <Legend />
                    <Bar dataKey="count" name="Requests">
                      {byLocationType.map((entry, idx) => (
                        <Cell
                          key={entry.label}
                          fill={CATEGORY_COLORS[idx % CATEGORY_COLORS.length]}
                        />
                      ))}
                    </Bar>
                  </BarChart>
                </ResponsiveContainer>
              ) : (
                <div className="chart-empty">No location type records in selected date range.</div>
              )}
            </div>

            <div className="chart-card">
              <h3>Requests by Priority</h3>
              <p className="chart-sub">Breakdown across LOW, MEDIUM, HIGH, and CRITICAL</p>
              {hasPriorityData ? (
                <ResponsiveContainer width="100%" height={260}>
                  <BarChart data={byPriority}>
                    <CartesianGrid strokeDasharray="3 3" />
                    <XAxis dataKey="label" />
                    <YAxis allowDecimals={false} />
                    <Tooltip />
                    <Legend />
                    <Bar dataKey="count" name="Requests">
                      {byPriority.map((entry) => (
                        <Cell
                          key={entry.label}
                          fill={PRIORITY_COLORS[entry.label] || '#64748b'}
                        />
                      ))}
                    </Bar>
                  </BarChart>
                </ResponsiveContainer>
              ) : (
                <div className="chart-empty">No priority records in selected date range.</div>
              )}
            </div>

            <div className="chart-card">
              <h3>Open vs Completed Requests</h3>
              <p className="chart-sub">Active backlog compared with resolved volume</p>
              {(overview?.openRequests || 0) + (overview?.completedRequests || 0) > 0 ? (
                <ResponsiveContainer width="100%" height={260}>
                  <BarChart data={openVsCompletedData}>
                    <CartesianGrid strokeDasharray="3 3" />
                    <XAxis dataKey="label" tick={{ fontSize: 11 }} />
                    <YAxis allowDecimals={false} />
                    <Tooltip />
                    <Legend />
                    <Bar dataKey="count" name="Requests">
                      <Cell fill="#2454a6" />
                      <Cell fill="#16a34a" />
                    </Bar>
                  </BarChart>
                </ResponsiveContainer>
              ) : (
                <div className="chart-empty">No open or completed requests in range.</div>
              )}
            </div>

            <div className="chart-card">
              <h3>Monthly Request Trends</h3>
              <p className="chart-sub">Total, open, and completed requests per month</p>
              {monthlyTrends.length > 0 ? (
                <ResponsiveContainer width="100%" height={260}>
                  <LineChart data={monthlyTrends}>
                    <CartesianGrid strokeDasharray="3 3" />
                    <XAxis dataKey="period" />
                    <YAxis allowDecimals={false} />
                    <Tooltip />
                    <Legend />
                    <Line type="monotone" dataKey="total" name="Total" stroke="#2454a6" strokeWidth={2} />
                    <Line type="monotone" dataKey="open" name="Open" stroke="#d97706" strokeWidth={2} />
                    <Line type="monotone" dataKey="completed" name="Completed" stroke="#16a34a" strokeWidth={2} />
                  </LineChart>
                </ResponsiveContainer>
              ) : (
                <div className="chart-empty">No monthly trend data available.</div>
              )}
            </div>

            <div className="chart-card">
              <h3>Weekly Request Trends</h3>
              <p className="chart-sub">ISO-week request volume (open vs completed)</p>
              {weeklyTrends.length > 0 ? (
                <ResponsiveContainer width="100%" height={260}>
                  <BarChart data={weeklyTrends}>
                    <CartesianGrid strokeDasharray="3 3" />
                    <XAxis dataKey="period" />
                    <YAxis allowDecimals={false} />
                    <Tooltip />
                    <Legend />
                    <Bar dataKey="open" name="Open" fill="#d97706" />
                    <Bar dataKey="completed" name="Completed" fill="#16a34a" />
                  </BarChart>
                </ResponsiveContainer>
              ) : (
                <div className="chart-empty">No weekly trend data available.</div>
              )}
            </div>
          </section>

          <section className="analytics-section-card">
            <h2>Technician Workload &amp; Resolution Summary</h2>
            <p className="analytics-note">
              Note: Avoid ranking technicians directly when active workloads differ or
              timed completion history is limited. Legacy completed requests created
              before Phase 8 do not have resolution timestamps.
            </p>
            <div className="table-container">
              <table>
                <thead>
                  <tr>
                    <th>Technician</th>
                    <th>Specialization</th>
                    <th>Availability</th>
                    <th>Total Assigned</th>
                    <th>Active</th>
                    <th>Pending</th>
                    <th>Completed</th>
                    <th>Avg Resolution (hrs)</th>
                    <th>Data Note</th>
                  </tr>
                </thead>
                <tbody>
                  {techPerformance.length > 0 ? (
                    techPerformance.map((t) => (
                      <tr key={t.technicianId}>
                        <td><strong>{t.technicianName}</strong></td>
                        <td>{t.specialization}</td>
                        <td>
                          <span className={`tech-availability ${t.availability?.toLowerCase()}`}>
                            {t.availability}
                          </span>
                        </td>
                        <td>{t.totalAssigned}</td>
                        <td>{t.activeWorkload}</td>
                        <td>{t.pendingCount}</td>
                        <td>{t.completedCount}</td>
                        <td>
                          {t.averageResolutionHours !== null &&
                          t.averageResolutionHours !== undefined
                            ? t.averageResolutionHours
                            : 'Insufficient data'}
                        </td>
                        <td><small style={{ color: '#647187' }}>{t.historyNote}</small></td>
                      </tr>
                    ))
                  ) : (
                    <tr>
                      <td colSpan="9" className="empty-message">
                        No technicians registered.
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </section>

          <section className="analytics-section-card">
            <h2>AI Classification &amp; Priority Analytics</h2>
            {aiPerformance && (
              <>
                <p className="analytics-note">{aiPerformance.note}</p>
                <div className="kpi-grid-8" style={{ marginBottom: 18 }}>
                  <div className="kpi-card">
                    <p>Total AI Analyses</p>
                    <h2>{aiPerformance.totalClassifications}</h2>
                    <small>
                      {aiPerformance.requestAnalysesPerformed} request /{' '}
                      {aiPerformance.previewAnalysesPerformed} preview
                    </small>
                  </div>
                  <div className="kpi-card">
                    <p>Low-Confidence / Fallback</p>
                    <h2>{aiPerformance.lowConfidencePredictions}</h2>
                    <small>Flagged for review</small>
                  </div>
                  <div className="kpi-card critical-kpi">
                    <p>Safety Escalations</p>
                    <h2>{aiPerformance.safetyEscalations}</h2>
                    <small>Rule-based overrides</small>
                  </div>
                  <div className="kpi-card">
                    <p>Accepted vs Overridden</p>
                    <h2>
                      {aiPerformance.acceptedCount} / {aiPerformance.overriddenCount}
                    </h2>
                    <small>{aiPerformance.pendingReviewCount} pending review</small>
                  </div>
                </div>

                <div className="charts-grid" style={{ marginBottom: 0 }}>
                  <div className="chart-card">
                    <h3>AI Predicted Category Distribution</h3>
                    <p className="chart-sub">From persisted ai_classification_logs</p>
                    {aiPerformance.categoryDistribution.length > 0 ? (
                      <ResponsiveContainer width="100%" height={220}>
                        <BarChart data={aiPerformance.categoryDistribution}>
                          <CartesianGrid strokeDasharray="3 3" />
                          <XAxis dataKey="label" tick={{ fontSize: 11 }} />
                          <YAxis allowDecimals={false} />
                          <Tooltip />
                          <Bar dataKey="count" name="Predictions" fill="#2454a6" />
                        </BarChart>
                      </ResponsiveContainer>
                    ) : (
                      <div className="chart-empty">
                        No AI classifications logged in selected date range yet.
                      </div>
                    )}
                  </div>

                  <div className="chart-card">
                    <h3>Admin Review: Accepted vs Overridden</h3>
                    <p className="chart-sub">Human review outcomes on saved requests</p>
                    {reviewOutcomeData.length > 0 ? (
                      <ResponsiveContainer width="100%" height={220}>
                        <PieChart>
                          <Pie
                            data={reviewOutcomeData}
                            dataKey="count"
                            nameKey="label"
                            cx="50%"
                            cy="50%"
                            outerRadius={78}
                            label
                          >
                            <Cell fill="#16a34a" />
                            <Cell fill="#7c3aed" />
                          </Pie>
                          <Tooltip />
                          <Legend />
                        </PieChart>
                      </ResponsiveContainer>
                    ) : (
                      <div className="chart-empty">
                        No admin AI reviews recorded in selected date range yet.
                      </div>
                    )}
                  </div>
                </div>
              </>
            )}
          </section>
        </>
      )}
    </div>
  );
}
