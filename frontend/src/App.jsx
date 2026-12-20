import { useState, useEffect, useCallback } from 'react';
import { Routes, Route, Navigate, NavLink, useNavigate } from 'react-router-dom';
import './App.css';
import './pages/Auth.css';
import Technicians from './Technicians';
import UsersPage from './pages/UsersPage';
import LoginPage from './pages/LoginPage';
import RegisterPage from './pages/RegisterPage';
import UnauthorizedPage from './pages/UnauthorizedPage';
import ProtectedRoute from './components/ProtectedRoute';
import { useAuth } from './context/AuthContext';
import { requestsApi } from './api/requestsApi';
import { techniciansApi } from './api/techniciansApi';

function DashboardContent() {
  const { user } = useAuth();
  const isAdmin = user?.role === 'ADMIN';
  const isUser = user?.role === 'USER';
  const isTechnician = user?.role === 'TECHNICIAN';

  const [requests, setRequests] = useState([]);
  const [technicians, setTechnicians] = useState([]);

  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);

  const [showForm, setShowForm] = useState(false);
  const [editingId, setEditingId] = useState(null);
  const [selectedRequest, setSelectedRequest] = useState(null);
  const [notesDraft, setNotesDraft] = useState('');
  const [savingNotes, setSavingNotes] = useState(false);

  const [technicianId, setTechnicianId] = useState('');

  const [formData, setFormData] = useState({
    title: '',
    description: '',
    location: '',
    priority: 'MEDIUM',
    status: 'PENDING',
    maintenanceNotes: ''
  });

  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  const [searchTerm, setSearchTerm] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [priorityFilter, setPriorityFilter] = useState('ALL');

  const fetchRequests = useCallback(async () => {
    try {
      setLoading(true);
      const data = await requestsApi.getAll();
      setRequests(data);
      setError('');
    } catch (err) {
      setError(
        err.message ||
          'Unable to connect to the server. Please check your backend.'
      );
    } finally {
      setLoading(false);
    }
  }, []);

  const fetchTechnicians = useCallback(async () => {
    if (!isAdmin) return;
    try {
      const data = await techniciansApi.getAll();
      setTechnicians(data);
    } catch (err) {
      setError((prev) => prev || err.message || 'Unable to load technicians.');
    }
  }, [isAdmin]);

  useEffect(() => {
    let active = true;

    const load = async () => {
      try {
        const data = await requestsApi.getAll();
        if (active) {
          setRequests(data);
          setError('');
        }
      } catch (err) {
        if (active) {
          setError(err.message || 'Unable to load service requests.');
        }
      } finally {
        if (active) {
          setLoading(false);
        }
      }

      if (isAdmin) {
        try {
          const techData = await techniciansApi.getAll();
          if (active) {
            setTechnicians(techData);
          }
        } catch (err) {
          if (active) {
            setError((prev) => prev || err.message || 'Unable to load technicians.');
          }
        }
      }
    };

    load();
    return () => {
      active = false;
    };
  }, [isAdmin]);

  const handleChange = (e) => {
    setFormData({
      ...formData,
      [e.target.name]: e.target.value
    });
  };

  const openDetails = (request) => {
    setSelectedRequest(request);
    setNotesDraft(request.maintenanceNotes || '');
    setMessage('');
    setError('');
  };

  const openForm = () => {
    setEditingId(null);
    setFormData({
      title: '',
      description: '',
      location: '',
      priority: 'MEDIUM',
      status: 'PENDING',
      maintenanceNotes: ''
    });
    setTechnicianId('');
    setShowForm(true);
    setSelectedRequest(null);
    setMessage('');
    setError('');
    if (isAdmin) {
      fetchTechnicians();
    }
  };

  const closeForm = () => {
    setShowForm(false);
    setEditingId(null);
    setTechnicianId('');
  };

  const handleEdit = (request) => {
    setEditingId(request.id);
    setFormData({
      title: request.title || '',
      description: request.description || '',
      location: request.location || '',
      priority: request.priority || 'MEDIUM',
      status: request.status || 'PENDING',
      maintenanceNotes: request.maintenanceNotes || ''
    });
    setTechnicianId(
      request.technician?.id ? String(request.technician.id) : ''
    );
    setSelectedRequest(null);
    setShowForm(true);
    setMessage('');
    setError('');
    if (isAdmin) {
      fetchTechnicians();
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    setMessage('');
    setError('');

    const requestData = {
      title: formData.title,
      description: formData.description,
      location: formData.location,
      priority: formData.priority,
      status: editingId ? formData.status : 'PENDING',
      maintenanceNotes:
        isAdmin || isTechnician ? formData.maintenanceNotes : undefined,
      technicianId: isAdmin && technicianId ? Number(technicianId) : null,
      unassignTechnician: Boolean(isAdmin && editingId && !technicianId)
    };

    try {
      if (editingId) {
        await requestsApi.update(editingId, requestData);
      } else {
        await requestsApi.create(requestData);
      }

      setMessage(
        editingId
          ? 'Request updated successfully!'
          : 'Request created successfully!'
      );

      closeForm();
      await Promise.all([fetchRequests(), fetchTechnicians()]);
    } catch (err) {
      setError(
        err.message || 'Something went wrong while saving the request.'
      );
    } finally {
      setSubmitting(false);
    }
  };

  const handleCancelRequest = async (request) => {
    const confirmed = window.confirm(
      'Are you sure you want to cancel this service request?'
    );
    if (!confirmed) return;

    try {
      await requestsApi.update(request.id, {
        title: request.title,
        description: request.description,
        location: request.location,
        priority: request.priority || 'MEDIUM',
        status: 'CANCELLED'
      });
      setSelectedRequest(null);
      setMessage('Request cancelled successfully.');
      setError('');
      await fetchRequests();
    } catch (err) {
      setError(err.message || 'Unable to cancel request.');
    }
  };

  const handleSaveNotesAndStatus = async (nextStatus) => {
    if (!selectedRequest) return;
    setSavingNotes(true);
    setMessage('');
    setError('');

    try {
      let updated;
      if (nextStatus) {
        updated = await requestsApi.update(selectedRequest.id, {
          title: selectedRequest.title,
          description: selectedRequest.description,
          location: selectedRequest.location,
          priority: selectedRequest.priority || 'MEDIUM',
          status: nextStatus,
          maintenanceNotes: notesDraft
        });
      } else {
        updated = await requestsApi.updateNotes(selectedRequest.id, notesDraft);
      }

      setSelectedRequest(updated);
      setNotesDraft(updated.maintenanceNotes || '');
      setMessage(
        nextStatus
          ? `Request marked as ${nextStatus.replace('_', ' ')}.`
          : 'Maintenance notes saved.'
      );
      await fetchRequests();
      if (isAdmin) {
        await fetchTechnicians();
      }
    } catch (err) {
      setError(err.message || 'Unable to update request.');
    } finally {
      setSavingNotes(false);
    }
  };

  const handleDelete = async (id) => {
    const confirmed = window.confirm(
      'Are you sure you want to delete this request?'
    );
    if (!confirmed) return;

    try {
      await requestsApi.remove(id);
      setRequests((previous) => previous.filter((r) => r.id !== id));
      setSelectedRequest(null);
      setMessage('Request deleted successfully!');
      setError('');
      if (isAdmin) {
        await fetchTechnicians();
      }
    } catch (err) {
      setError(err.message || 'Unable to delete request.');
    }
  };

  const filteredRequests = requests.filter((request) => {
    const search = searchTerm.toLowerCase().trim();
    const matchesSearch =
      !search ||
      String(request.id || '').includes(search) ||
      (request.title || '').toLowerCase().includes(search) ||
      (request.description || '').toLowerCase().includes(search) ||
      (request.location || '').toLowerCase().includes(search) ||
      (request.technician?.name || '').toLowerCase().includes(search);

    const matchesStatus =
      statusFilter === 'ALL' || request.status === statusFilter;

    const matchesPriority =
      priorityFilter === 'ALL' || request.priority === priorityFilter;

    return matchesSearch && matchesStatus && matchesPriority;
  });

  const totalRequests = requests.length;
  const pendingRequests = requests.filter((r) => r.status === 'PENDING').length;
  const inProgressRequests = requests.filter((r) => r.status === 'IN_PROGRESS').length;
  const completedRequests = requests.filter((r) => r.status === 'COMPLETED').length;

  const formatDate = (date) => {
    if (!date) return 'Not available';
    const parsedDate = new Date(date);
    if (Number.isNaN(parsedDate.getTime())) return 'Not available';
    return parsedDate.toLocaleString();
  };

  const canCreate = isAdmin || isUser;
  const canEditSelected =
    selectedRequest &&
    (isAdmin ||
      isTechnician ||
      (isUser && selectedRequest.status === 'PENDING'));
  const canCancelSelected =
    selectedRequest && isUser && selectedRequest.status === 'PENDING';
  const canDeleteSelected =
    selectedRequest &&
    (isAdmin ||
      (isUser &&
        (selectedRequest.status === 'PENDING' ||
          selectedRequest.status === 'CANCELLED')));

  const bannerSubtitle = isAdmin
    ? 'Manage all service requests, technicians, and system users in one place.'
    : isTechnician
    ? 'View your assigned maintenance tasks, add notes, and mark work complete.'
    : 'Submit new maintenance requests and track their progress.';

  const sectionTitle = isAdmin
    ? 'Service Requests'
    : isTechnician
    ? 'Assigned Requests'
    : 'My Service Requests';

  return (
    <>
      <header className="top-header">
        <div>
          <h2>Dashboard</h2>
          <p>Welcome back, {user?.fullName}!</p>
        </div>

        <div className="admin-profile">
          <div className="profile-icon">
            {(user?.fullName || 'U').charAt(0).toUpperCase()}
          </div>
          <div>
            <strong>{user?.fullName}</strong>
            <small>{user?.role}</small>
          </div>
        </div>
      </header>

      <section className="welcome-banner">
        <div>
          <h1>Welcome to FixIt 👋</h1>
          <p>{bannerSubtitle}</p>
        </div>

        {canCreate && (
          <button className="primary-btn" onClick={openForm}>
            + New Request
          </button>
        )}
      </section>

      {message && <div className="success-message">{message}</div>}
      {error && <div className="error-message">{error}</div>}

      <section className="stats-grid">
        <div className="stat-card">
          <p>Total Requests</p>
          <h2>{totalRequests}</h2>
          <span>{isTechnician ? 'Assigned to you' : isUser ? 'Submitted by you' : 'All service requests'}</span>
        </div>

        <div className="stat-card pending-card">
          <p>Pending</p>
          <h2>{pendingRequests}</h2>
          <span>Awaiting attention</span>
        </div>

        <div className="stat-card progress-card">
          <p>In Progress</p>
          <h2>{inProgressRequests}</h2>
          <span>Currently being handled</span>
        </div>

        <div className="stat-card completed-card">
          <p>Completed</p>
          <h2>{completedRequests}</h2>
          <span>Successfully resolved</span>
        </div>
      </section>

      <section className="requests-section">
        <div className="section-heading">
          <div>
            <h2>{sectionTitle}</h2>
            <p>View and manage maintenance requests.</p>
          </div>
        </div>

        <div className="filter-container">
          <input
            type="text"
            className="search-input"
            placeholder="Search by ID, title, description, location, or technician..."
            value={searchTerm}
            onChange={(e) => setSearchTerm(e.target.value)}
          />

          <select
            className="filter-select"
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
          >
            <option value="ALL">All Statuses</option>
            <option value="PENDING">Pending</option>
            <option value="IN_PROGRESS">In Progress</option>
            <option value="COMPLETED">Completed</option>
            <option value="CANCELLED">Cancelled</option>
          </select>

          <select
            className="filter-select"
            value={priorityFilter}
            onChange={(e) => setPriorityFilter(e.target.value)}
          >
            <option value="ALL">All Priorities</option>
            <option value="HIGH">High</option>
            <option value="MEDIUM">Medium</option>
            <option value="LOW">Low</option>
          </select>
        </div>

        <div className="table-container">
          {loading ? (
            <p className="empty-message">Loading requests...</p>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Request ID</th>
                  <th>Issue</th>
                  <th>Location</th>
                  <th>Priority</th>
                  <th>Status</th>
                  <th>Technician</th>
                  <th>Actions</th>
                </tr>
              </thead>

              <tbody>
                {filteredRequests.length > 0 ? (
                  filteredRequests.map((request) => (
                    <tr key={request.id}>
                      <td>#{request.id}</td>
                      <td>
                        <strong>{request.title}</strong>
                      </td>
                      <td>{request.location}</td>
                      <td>
                        <span className={`priority ${request.priority?.toLowerCase()}`}>
                          {request.priority}
                        </span>
                      </td>
                      <td>
                        <span className={`status ${request.status?.toLowerCase()}`}>
                          {request.status?.replace('_', ' ')}
                        </span>
                      </td>
                      <td>{request.technician?.name || 'Unassigned'}</td>
                      <td className="action-buttons">
                        <button
                          className="view-btn"
                          onClick={() => openDetails(request)}
                        >
                          View Details
                        </button>
                      </td>
                    </tr>
                  ))
                ) : (
                  <tr>
                    <td colSpan="7" className="empty-message">
                      {requests.length === 0
                        ? isTechnician
                          ? 'No service requests are currently assigned to you.'
                          : 'No service requests found.'
                        : 'No matching requests found.'}
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          )}
        </div>
      </section>

      {showForm && (
        <div className="modal-overlay" onClick={closeForm}>
          <div className="modal-content" onClick={(e) => e.stopPropagation()}>
            <div className="modal-header">
              <h2>
                {editingId
                  ? isTechnician
                    ? 'Update Assigned Request'
                    : 'Edit Request'
                  : 'Create New Request'}
              </h2>
              <button className="close-btn" onClick={closeForm}>
                ×
              </button>
            </div>

            <form onSubmit={handleSubmit}>
              <label>Issue Title</label>
              <input
                type="text"
                name="title"
                value={formData.title}
                onChange={handleChange}
                placeholder="Enter issue title"
                disabled={isTechnician}
                required
              />

              <label>Description</label>
              <textarea
                name="description"
                value={formData.description}
                onChange={handleChange}
                placeholder="Describe the issue"
                disabled={isTechnician}
                required
              />

              <label>Location</label>
              <input
                type="text"
                name="location"
                value={formData.location}
                onChange={handleChange}
                placeholder="Enter location"
                disabled={isTechnician}
                required
              />

              <label>Priority</label>
              <select
                name="priority"
                value={formData.priority}
                onChange={handleChange}
                disabled={isTechnician}
              >
                <option value="HIGH">High</option>
                <option value="MEDIUM">Medium</option>
                <option value="LOW">Low</option>
              </select>

              {isAdmin && (
                <>
                  <label>Assign Technician</label>
                  <select
                    value={technicianId}
                    onChange={(e) => setTechnicianId(e.target.value)}
                  >
                    <option value="">No technician assigned</option>
                    {technicians.map((technician) => (
                      <option key={technician.id} value={technician.id}>
                        {technician.name} - {technician.specialization} ({technician.availability})
                      </option>
                    ))}
                  </select>
                </>
              )}

              {editingId && (isAdmin || isTechnician) && (
                <>
                  <label>Status</label>
                  <select
                    name="status"
                    value={formData.status}
                    onChange={handleChange}
                  >
                    <option value="PENDING">Pending</option>
                    <option value="IN_PROGRESS">In Progress</option>
                    <option value="COMPLETED">Completed</option>
                    {isAdmin && <option value="CANCELLED">Cancelled</option>}
                  </select>

                  <label>Maintenance Notes</label>
                  <textarea
                    name="maintenanceNotes"
                    value={formData.maintenanceNotes}
                    onChange={handleChange}
                    placeholder="Add inspection findings or work completed..."
                  />
                </>
              )}

              <div className="form-actions">
                <button type="button" className="cancel-btn" onClick={closeForm}>
                  Cancel
                </button>
                <button type="submit" className="primary-btn" disabled={submitting}>
                  {submitting
                    ? 'Saving...'
                    : editingId
                    ? 'Update Request'
                    : 'Create Request'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {selectedRequest && (
        <div className="modal-overlay" onClick={() => setSelectedRequest(null)}>
          <div
            className="modal-content details-modal"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="modal-header">
              <div>
                <h2>Request Details</h2>
                <p className="request-number">Request #{selectedRequest.id}</p>
              </div>
              <button
                className="close-btn"
                onClick={() => setSelectedRequest(null)}
              >
                ×
              </button>
            </div>

            <div className="details-content">
              <div className="detail-item">
                <label>Issue Title</label>
                <h3>{selectedRequest.title}</h3>
              </div>

              <div className="detail-item">
                <label>Description</label>
                <p>{selectedRequest.description || 'No description provided.'}</p>
              </div>

              <div className="detail-item">
                <label>Location</label>
                <p>📍 {selectedRequest.location}</p>
              </div>

              <div className="detail-grid">
                <div className="detail-item">
                  <label>Priority</label>
                  <span className={`priority ${selectedRequest.priority?.toLowerCase()}`}>
                    {selectedRequest.priority}
                  </span>
                </div>

                <div className="detail-item">
                  <label>Status</label>
                  <span className={`status ${selectedRequest.status?.toLowerCase()}`}>
                    {selectedRequest.status?.replace('_', ' ')}
                  </span>
                </div>
              </div>

              {selectedRequest.createdByName && (
                <div className="detail-item">
                  <label>Requested By</label>
                  <p>
                    {selectedRequest.createdByName} ({selectedRequest.createdByEmail})
                  </p>
                </div>
              )}

              <div className="detail-item">
                <label>Assigned Technician</label>
                {selectedRequest.technician ? (
                  <>
                    <h3>{selectedRequest.technician.name}</h3>
                    <p>Email: {selectedRequest.technician.email}</p>
                    <p>Phone: {selectedRequest.technician.phone}</p>
                    <p>Specialization: {selectedRequest.technician.specialization}</p>
                    <p>Availability: {selectedRequest.technician.availability}</p>
                  </>
                ) : (
                  <p>No technician assigned.</p>
                )}
              </div>

              <div className="detail-item">
                <label>Maintenance Notes</label>
                {isTechnician || isAdmin ? (
                  <>
                    <textarea
                      value={notesDraft}
                      onChange={(e) => setNotesDraft(e.target.value)}
                      placeholder="Add maintenance notes or resolution details..."
                      style={{
                        width: '100%',
                        minHeight: 80,
                        border: '1px solid #dce2eb',
                        borderRadius: 7,
                        padding: 10,
                        marginBottom: 8
                      }}
                    />
                    <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                      <button
                        type="button"
                        className="view-btn"
                        disabled={savingNotes}
                        onClick={() => handleSaveNotesAndStatus(null)}
                      >
                        {savingNotes ? 'Saving...' : 'Save Notes'}
                      </button>
                      {isTechnician && selectedRequest.status === 'PENDING' && (
                        <button
                          type="button"
                          className="edit-btn"
                          disabled={savingNotes}
                          onClick={() => handleSaveNotesAndStatus('IN_PROGRESS')}
                        >
                          Start Work
                        </button>
                      )}
                      {selectedRequest.status !== 'COMPLETED' &&
                        selectedRequest.status !== 'CANCELLED' && (
                          <button
                            type="button"
                            className="primary-btn"
                            style={{ padding: '8px 14px', fontSize: 12 }}
                            disabled={savingNotes}
                            onClick={() => handleSaveNotesAndStatus('COMPLETED')}
                          >
                            Mark Completed
                          </button>
                        )}
                    </div>
                  </>
                ) : (
                  <p>{selectedRequest.maintenanceNotes || 'No maintenance notes yet.'}</p>
                )}
              </div>

              <div className="detail-item">
                <label>Date Created</label>
                <p>{formatDate(selectedRequest.createdAt)}</p>
              </div>
            </div>

            <div className="form-actions">
              <button
                className="cancel-btn"
                onClick={() => setSelectedRequest(null)}
              >
                Close
              </button>

              {canEditSelected && (
                <button
                  className="edit-btn"
                  onClick={() => handleEdit(selectedRequest)}
                >
                  Edit Request
                </button>
              )}

              {canCancelSelected && (
                <button
                  className="delete-btn"
                  onClick={() => handleCancelRequest(selectedRequest)}
                >
                  Cancel Request
                </button>
              )}

              {canDeleteSelected && (
                <button
                  className="delete-btn"
                  onClick={() => handleDelete(selectedRequest.id)}
                >
                  Delete Request
                </button>
              )}
            </div>
          </div>
        </div>
      )}
    </>
  );
}

function AppLayout({ children }) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = async () => {
    await logout();
    navigate('/login', { replace: true });
  };

  return (
    <div className="app-container">
      <aside className="sidebar">
        <div className="logo">
          <span>🔧</span> FixIt
        </div>

        <nav>
          <NavLink
            to="/"
            end
            className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}
          >
            <span>▦</span> Dashboard
          </NavLink>

          {user?.role === 'ADMIN' && (
            <>
              <NavLink
                to="/technicians"
                className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}
              >
                <span>👨‍🔧</span> Technicians
              </NavLink>
              <NavLink
                to="/users"
                className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}
              >
                <span>👥</span> Users
              </NavLink>
            </>
          )}
        </nav>

        <div className="sidebar-bottom">
          <div className="sidebar-user-card">
            <strong>{user?.fullName}</strong>
            <small>{user?.email}</small>
            <div style={{ marginTop: 6 }}>
              <span className={`role-badge ${user?.role?.toLowerCase()}`}>
                {user?.role}
              </span>
            </div>
          </div>
          <button type="button" className="logout-btn" onClick={handleLogout}>
            Sign Out
          </button>
        </div>
      </aside>

      <main className="main-content">{children}</main>
    </div>
  );
}

function App() {
  const { user, loading } = useAuth();

  if (loading) {
    return (
      <div className="auth-loading">
        <p>Loading application...</p>
      </div>
    );
  }

  return (
    <Routes>
      <Route
        path="/login"
        element={user ? <Navigate to="/" replace /> : <LoginPage />}
      />
      <Route
        path="/register"
        element={user ? <Navigate to="/" replace /> : <RegisterPage />}
      />
      <Route path="/unauthorized" element={<UnauthorizedPage />} />

      <Route
        path="/"
        element={
          <ProtectedRoute allowedRoles={['ADMIN', 'USER', 'TECHNICIAN']}>
            <AppLayout>
              <DashboardContent />
            </AppLayout>
          </ProtectedRoute>
        }
      />
      <Route
        path="/technicians"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AppLayout>
              <Technicians />
            </AppLayout>
          </ProtectedRoute>
        }
      />
      <Route
        path="/users"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AppLayout>
              <UsersPage />
            </AppLayout>
          </ProtectedRoute>
        }
      />
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}

export default App;
