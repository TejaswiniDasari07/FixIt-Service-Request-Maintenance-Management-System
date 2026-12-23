import { useState, useEffect, useCallback } from 'react';
import { Routes, Route, Navigate, NavLink, useNavigate } from 'react-router-dom';
import './App.css';
import './pages/Auth.css';
import Technicians from './Technicians';
import UsersPage from './pages/UsersPage';
import AnalyticsPage from './pages/AnalyticsPage';
import LoginPage from './pages/LoginPage';
import RegisterPage from './pages/RegisterPage';
import UnauthorizedPage from './pages/UnauthorizedPage';
import ProtectedRoute from './components/ProtectedRoute';
import PriorityBadge from './components/PriorityBadge';
import { useAuth } from './context/AuthContext';
import { getDashboardPath } from './utils/roleRoutes';
import { requestsApi } from './api/requestsApi';
import { techniciansApi } from './api/techniciansApi';
import { aiApi } from './api/aiApi';

const CATEGORIES = [
  'Electrical',
  'Plumbing',
  'HVAC',
  'Civil',
  'Cleaning',
  'IT Support',
  'Security and Safety',
  'General Maintenance',
  'Other'
];

const LOCATION_TYPES = [
  'Home',
  'Classroom',
  'Laboratory',
  'Office',
  'Washroom',
  'Corridor',
  'Hostel',
  'Cafeteria',
  'Server Room',
  'Outdoor / Parking',
  'Utility Room'
];

function formatConfidence(value) {
  if (typeof value !== 'number' || Number.isNaN(value)) {
    return null;
  }
  return `${Math.round(value * 100)}%`;
}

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
    locationType: 'Office',
    peopleAffected: 1,
    safetyConcern: false,
    essentialServiceInterrupted: false,
    recurringIssue: false,
    category: '',
    priority: 'MEDIUM',
    status: 'PENDING',
    maintenanceNotes: ''
  });

  const [aiAnalysis, setAiAnalysis] = useState(null);
  const [analyzingAi, setAnalyzingAi] = useState(false);
  const [aiError, setAiError] = useState('');

  const [reviewCategory, setReviewCategory] = useState('Other');
  const [reviewPriority, setReviewPriority] = useState('MEDIUM');
  const [savingReview, setSavingReview] = useState(false);

  const [recommendationsData, setRecommendationsData] = useState(null);
  const [loadingRecs, setLoadingRecs] = useState(false);
  const [recError, setRecError] = useState('');
  const [manualTechId, setManualTechId] = useState('');
  const [overrideUnavailable, setOverrideUnavailable] = useState(false);
  const [overrideReason, setOverrideReason] = useState('');
  const [assigningTech, setAssigningTech] = useState(false);

  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  const [searchTerm, setSearchTerm] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [priorityFilter, setPriorityFilter] = useState('ALL');
  const [locationTypeFilter, setLocationTypeFilter] = useState('ALL');
  const [assignmentFilter, setAssignmentFilter] = useState('ALL');
  const [lastSubmitted, setLastSubmitted] = useState(null);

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
    const value =
      e.target.type === 'checkbox'
        ? e.target.checked
        : e.target.name === 'peopleAffected'
        ? Math.max(0, Number(e.target.value) || 0)
        : e.target.value;

    setFormData({
      ...formData,
      [e.target.name]: value
    });
  };

  const openDetails = (request) => {
    setSelectedRequest(request);
    setNotesDraft(request.maintenanceNotes || '');
    setReviewCategory(request.category || request.predictedCategory || 'Other');
    setReviewPriority(request.priority || request.suggestedPriority || 'MEDIUM');
    setRecommendationsData(null);
    setRecError('');
    setManualTechId(request.technician?.id ? String(request.technician.id) : '');
    setOverrideUnavailable(false);
    setOverrideReason('');
    setMessage('');
    setError('');
  };

  const handleLoadRecommendations = async (requestId) => {
    setLoadingRecs(true);
    setRecError('');
    try {
      const data = await techniciansApi.recommend(requestId);
      setRecommendationsData(data);
    } catch (err) {
      setRecError(err.message || 'Unable to load technician recommendations.');
    } finally {
      setLoadingRecs(false);
    }
  };

  const handleAssignTechnician = async (techId, options = null) => {
    if (!selectedRequest || !techId) return;
    setAssigningTech(true);
    setRecError('');
    setError('');
    setMessage('');

    try {
      const updated = await requestsApi.assignTechnician(
        selectedRequest.id,
        Number(techId),
        options
      );
      setSelectedRequest(updated);
      setManualTechId(updated.technician?.id ? String(updated.technician.id) : '');
      setOverrideUnavailable(false);
      setOverrideReason('');
      setMessage('Technician assigned successfully!');
      await Promise.all([fetchRequests(), fetchTechnicians()]);
      setRecommendationsData(null);
    } catch (err) {
      setRecError(err.message || 'Unable to assign technician.');
    } finally {
      setAssigningTech(false);
    }
  };

  const openForm = () => {
    setEditingId(null);
    setFormData({
      title: '',
      description: '',
      location: '',
      locationType: 'Office',
      peopleAffected: 1,
      safetyConcern: false,
      essentialServiceInterrupted: false,
      recurringIssue: false,
      category: '',
      priority: 'MEDIUM',
      status: 'PENDING',
      maintenanceNotes: ''
    });
    setAiAnalysis(null);
    setAiError('');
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
    setAiAnalysis(null);
    setAiError('');
  };

  const handleAnalyzeWithAi = async () => {
    if (!formData.description.trim()) {
      setAiError('Please enter a complaint description before running AI analysis.');
      return;
    }

    setAnalyzingAi(true);
    setAiError('');
    setAiAnalysis(null);

    try {
      const result = await aiApi.analyze({
        description: formData.description.trim(),
        category: formData.category || undefined,
        locationType: formData.locationType,
        peopleAffected: Number(formData.peopleAffected) || 0,
        safetyConcern: Boolean(formData.safetyConcern),
        essentialServiceInterrupted: Boolean(formData.essentialServiceInterrupted),
        recurringIssue: Boolean(formData.recurringIssue)
      });

      setAiAnalysis(result);

      if (result.aiAvailable) {
        setFormData((prev) => ({
          ...prev,
          category: result.predictedCategory || prev.category,
          priority: result.suggestedPriority || prev.priority
        }));
      }
    } catch (err) {
      setAiError(err.message || 'AI analysis unavailable.');
    } finally {
      setAnalyzingAi(false);
    }
  };

  const handleEdit = (request) => {
    setEditingId(request.id);
    setFormData({
      title: request.title || '',
      description: request.description || '',
      location: request.location || '',
      locationType: request.locationType || 'Office',
      peopleAffected: request.peopleAffected ?? 1,
      safetyConcern: Boolean(request.safetyConcern),
      essentialServiceInterrupted: Boolean(request.essentialServiceInterrupted),
      recurringIssue: Boolean(request.recurringIssue),
      category: request.category || '',
      priority: request.priority || 'MEDIUM',
      status: request.status || 'PENDING',
      maintenanceNotes: request.maintenanceNotes || ''
    });
    setAiAnalysis(null);
    setAiError('');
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
      locationType: formData.locationType,
      peopleAffected: Number(formData.peopleAffected) || 0,
      safetyConcern: Boolean(formData.safetyConcern),
      essentialServiceInterrupted: Boolean(formData.essentialServiceInterrupted),
      recurringIssue: Boolean(formData.recurringIssue),
      category: formData.category || undefined,
      priority: formData.priority,
      status: editingId ? formData.status : 'PENDING',
      maintenanceNotes:
        isAdmin || isTechnician ? formData.maintenanceNotes : undefined,
      technicianId: isAdmin && technicianId ? Number(technicianId) : null,
      unassignTechnician: Boolean(isAdmin && editingId && !technicianId)
    };

    try {
      let savedRequest;
      if (editingId) {
        savedRequest = await requestsApi.update(editingId, requestData);
        setLastSubmitted(null);
      } else {
        savedRequest = await requestsApi.create(requestData);
        setLastSubmitted(savedRequest);
      }

      setMessage(
        editingId
          ? 'Request updated successfully!'
          : savedRequest?.technician
          ? `Request #${savedRequest.id} submitted and automatically assigned to ${savedRequest.technician.name} (${savedRequest.technician.roleTitle || savedRequest.technician.specialization}).`
          : `Request #${savedRequest?.id || ''} submitted. Waiting to assign an available technician.`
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

  const handleSaveAiReview = async (acceptSuggested) => {
    if (!selectedRequest) return;
    setSavingReview(true);
    setMessage('');
    setError('');

    const payload = acceptSuggested
      ? {
          confirmedCategory:
            selectedRequest.predictedCategory ||
            selectedRequest.category ||
            'Other',
          confirmedPriority:
            selectedRequest.suggestedPriority ||
            selectedRequest.priority ||
            'MEDIUM'
        }
      : {
          confirmedCategory: reviewCategory,
          confirmedPriority: reviewPriority
        };

    try {
      const updated = await requestsApi.reviewAiSuggestion(
        selectedRequest.id,
        payload
      );
      setSelectedRequest(updated);
      setReviewCategory(updated.category || 'Other');
      setReviewPriority(updated.priority || 'MEDIUM');
      setMessage(
        updated.aiOverridden
          ? 'AI suggestion overridden and saved.'
          : 'AI suggestion accepted and confirmed.'
      );
      await fetchRequests();
    } catch (err) {
      setError(err.message || 'Unable to save AI review.');
    } finally {
      setSavingReview(false);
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
      (request.locationType || '').toLowerCase().includes(search) ||
      (request.category || '').toLowerCase().includes(search) ||
      (request.technician?.name || '').toLowerCase().includes(search);

    const matchesStatus =
      statusFilter === 'ALL' || request.status === statusFilter;

    const matchesPriority =
      priorityFilter === 'ALL' || request.priority === priorityFilter;

    const matchesLocationType =
      locationTypeFilter === 'ALL' ||
      (request.locationType || '').toLowerCase() === locationTypeFilter.toLowerCase();

    const isUnassigned = !request.technician && request.status !== 'COMPLETED' && request.status !== 'CANCELLED';
    const isEmergency = Boolean(request.emergencyAttentionRequired || request.aiSafetyEscalated || request.priority === 'CRITICAL');
    const matchesAssignment =
      assignmentFilter === 'ALL' ||
      (assignmentFilter === 'UNASSIGNED' && (isUnassigned || request.needsManualAssignment)) ||
      (assignmentFilter === 'EMERGENCY' && isEmergency) ||
      (assignmentFilter === 'AUTO_ASSIGNED' && Boolean(request.autoAssigned)) ||
      (assignmentFilter === 'MANUAL_ASSIGNED' && Boolean(request.technician) && !request.autoAssigned);

    return matchesSearch && matchesStatus && matchesPriority && matchesLocationType && matchesAssignment;
  });

  const totalRequests = requests.length;
  const pendingRequests = requests.filter((r) => r.status === 'PENDING').length;
  const inProgressRequests = requests.filter((r) => r.status === 'IN_PROGRESS').length;
  const completedRequests = requests.filter((r) => r.status === 'COMPLETED').length;
  const unassignedActiveCount = requests.filter(
    (r) =>
      (!r.technician || r.needsManualAssignment) &&
      r.status !== 'COMPLETED' &&
      r.status !== 'CANCELLED'
  ).length;
  const emergencyActiveCount = requests.filter(
    (r) =>
      (r.emergencyAttentionRequired || r.aiSafetyEscalated || r.priority === 'CRITICAL') &&
      r.status !== 'COMPLETED' &&
      r.status !== 'CANCELLED'
  ).length;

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

  const dashboardTitle = isAdmin
    ? 'Admin Dashboard'
    : isTechnician
    ? 'Technician Dashboard'
    : 'User Dashboard';

  return (
    <>
      <header className="top-header">
        <div>
          <h2>{dashboardTitle}</h2>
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

      {message && !lastSubmitted && <div className="success-message">{message}</div>}
      {error && <div className="error-message">{error}</div>}

      {lastSubmitted && (
        <div
          className={`submission-summary-card ${
            lastSubmitted.emergencyAttentionRequired ? 'emergency' : lastSubmitted.technician ? 'assigned' : 'waiting'
          }`}
        >
          <div className="submission-summary-header">
            <div>
              <strong>
                {lastSubmitted.technician
                  ? `Your complaint has been successfully submitted and assigned to ${lastSubmitted.technician.name} (${lastSubmitted.technician.roleTitle || lastSubmitted.technician.specialization}).`
                  : 'Your complaint has been submitted successfully. We are waiting to assign an available technician.'}
              </strong>
            </div>
            <button
              type="button"
              className="summary-dismiss-btn"
              onClick={() => setLastSubmitted(null)}
            >
              ×
            </button>
          </div>
          {lastSubmitted.emergencyAttentionRequired && (
            <div className="ai-safety-banner" style={{ marginTop: 10 }}>
              <strong>⚠ Immediate Safety Alert:</strong> This complaint is flagged as{' '}
              <strong>CRITICAL / Emergency</strong>. Standard technician assignment is not a
              substitute for emergency response. Administrators have been flagged for immediate
              action.
              {lastSubmitted.aiEmergencyGuidance && (
                <span> {lastSubmitted.aiEmergencyGuidance}</span>
              )}
            </div>
          )}
          <div className="submission-summary-grid">
            <div>
              <span>Complaint ID</span>
              <strong>#{lastSubmitted.id}</strong>
            </div>
            <div>
              <span>Category</span>
              <strong>{lastSubmitted.category || lastSubmitted.predictedCategory || 'Other'}</strong>
            </div>
            <div>
              <span>Predicted Priority</span>
              <strong>{lastSubmitted.priority || lastSubmitted.suggestedPriority || 'MEDIUM'}</strong>
            </div>
            <div>
              <span>Assignment Status</span>
              <strong>{lastSubmitted.technician ? (lastSubmitted.autoAssigned ? 'Auto-Assigned' : 'Assigned') : 'Pending Assignment'}</strong>
            </div>
            <div>
              <span>Assigned Technician</span>
              <strong>{lastSubmitted.technician?.name || 'Awaiting available specialist'}</strong>
            </div>
            <div>
              <span>Specialization</span>
              <strong>{lastSubmitted.technician ? (lastSubmitted.technician.roleTitle || lastSubmitted.technician.specialization) : '—'}</strong>
            </div>
            <div>
              <span>Complaint Status</span>
              <strong>{lastSubmitted.status?.replace('_', ' ')}</strong>
            </div>
          </div>
        </div>
      )}

      {isAdmin && (emergencyActiveCount > 0 || unassignedActiveCount > 0) && (
        <div className="admin-alert-row">
          {emergencyActiveCount > 0 && (
            <button
              type="button"
              className="admin-alert-pill emergency"
              onClick={() => setAssignmentFilter('EMERGENCY')}
            >
              ⚠ {emergencyActiveCount} Critical / Emergency request{emergencyActiveCount > 1 ? 's' : ''} require immediate attention
            </button>
          )}
          {unassignedActiveCount > 0 && (
            <button
              type="button"
              className="admin-alert-pill warning"
              onClick={() => setAssignmentFilter('UNASSIGNED')}
            >
              ⏳ {unassignedActiveCount} Unassigned request{unassignedActiveCount > 1 ? 's' : ''} need manual assignment
            </button>
          )}
        </div>
      )}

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
            <option value="CRITICAL">Critical</option>
            <option value="HIGH">High</option>
            <option value="MEDIUM">Medium</option>
            <option value="LOW">Low</option>
          </select>

          <select
            className="filter-select"
            value={locationTypeFilter}
            onChange={(e) => setLocationTypeFilter(e.target.value)}
          >
            <option value="ALL">All Location Types</option>
            {LOCATION_TYPES.map((loc) => (
              <option key={loc} value={loc}>
                {loc}
              </option>
            ))}
          </select>

          {isAdmin && (
            <select
              className="filter-select"
              value={assignmentFilter}
              onChange={(e) => setAssignmentFilter(e.target.value)}
            >
              <option value="ALL">All Assignments</option>
              <option value="UNASSIGNED">Needs Manual Assignment</option>
              <option value="EMERGENCY">Emergency / Critical</option>
              <option value="AUTO_ASSIGNED">Auto-Assigned</option>
              <option value="MANUAL_ASSIGNED">Manually Assigned</option>
            </select>
          )}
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
                  <th>Category</th>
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
                        {(request.emergencyAttentionRequired || request.aiSafetyEscalated) && (
                          <div>
                            <span className="emergency-chip">⚠ Emergency</span>
                          </div>
                        )}
                      </td>
                      <td>
                        <span className="ai-category-pill">
                          {request.category || request.predictedCategory || 'Uncategorized'}
                        </span>
                      </td>
                      <td>
                        <div>{request.location}</div>
                        {request.locationType && (
                          <small style={{ color: '#647187', fontSize: 11 }}>
                            {request.locationType}
                          </small>
                        )}
                      </td>
                      <td>
                        <PriorityBadge priority={request.priority} />
                      </td>
                      <td>
                        <span className={`status ${request.status?.toLowerCase()}`}>
                          {request.status?.replace('_', ' ')}
                        </span>
                      </td>
                      <td>
                        {request.technician ? (
                          <div>
                            <strong>{request.technician.name}</strong>
                            <div className="assign-meta-line">
                              <span className={`assign-mode-chip ${request.autoAssigned ? 'auto' : 'manual'}`}>
                                {request.autoAssigned ? 'Auto' : 'Manual'}
                              </span>
                              <span>{request.technician.roleTitle || request.technician.specialization}</span>
                            </div>
                          </div>
                        ) : (
                          <span className="assign-mode-chip unassigned">
                            {request.needsManualAssignment ? 'Needs Assignment' : 'Unassigned'}
                          </span>
                        )}
                      </td>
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
                    <td colSpan="8" className="empty-message">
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

              {!isTechnician && (
                <div className="ai-context-box">
                  <h4>Context &amp; AI Assistance</h4>

                  <label>Location Type</label>
                  <select
                    name="locationType"
                    value={formData.locationType}
                    onChange={handleChange}
                  >
                    {LOCATION_TYPES.map((loc) => (
                      <option key={loc} value={loc}>
                        {loc}
                      </option>
                    ))}
                  </select>

                  <label>People Affected</label>
                  <input
                    type="number"
                    name="peopleAffected"
                    min="0"
                    max="100000"
                    value={formData.peopleAffected}
                    onChange={handleChange}
                  />

                  <div className="ai-checkbox-grid">
                    <label className="ai-checkbox-label">
                      <input
                        type="checkbox"
                        name="safetyConcern"
                        checked={Boolean(formData.safetyConcern)}
                        onChange={handleChange}
                      />
                      Safety concern (risk of injury, shock, fire, hazard)
                    </label>

                    <label className="ai-checkbox-label">
                      <input
                        type="checkbox"
                        name="essentialServiceInterrupted"
                        checked={Boolean(formData.essentialServiceInterrupted)}
                        onChange={handleChange}
                      />
                      Essential service interrupted
                    </label>

                    <label className="ai-checkbox-label">
                      <input
                        type="checkbox"
                        name="recurringIssue"
                        checked={Boolean(formData.recurringIssue)}
                        onChange={handleChange}
                      />
                      Recurring issue
                    </label>
                  </div>

                  <button
                    type="button"
                    className="ai-analyze-btn"
                    disabled={analyzingAi}
                    onClick={handleAnalyzeWithAi}
                  >
                    {analyzingAi ? 'Analyzing complaint...' : '✨ Analyze with AI'}
                  </button>

                  {aiError && (
                    <div className="error-message" style={{ marginTop: 10, marginBottom: 0 }}>
                      {aiError}
                    </div>
                  )}

                  {aiAnalysis && !aiAnalysis.aiAvailable && (
                    <div className="ai-result-card unavailable">
                      <strong>AI analysis unavailable</strong>
                      <p className="ai-meta-text">
                        {aiAnalysis.reason ||
                          'You can still submit this request normally.'}
                      </p>
                    </div>
                  )}

                  {aiAnalysis && aiAnalysis.aiAvailable && (
                    <div className="ai-result-card">
                      <div className="ai-result-row">
                        <span>
                          <strong>Category:</strong>{' '}
                          <span className="ai-category-pill">
                            {aiAnalysis.predictedCategory || 'Unknown'}
                          </span>
                          {formatConfidence(aiAnalysis.categoryConfidence) && (
                            <small style={{ color: '#647187', marginLeft: 6 }}>
                              ({formatConfidence(aiAnalysis.categoryConfidence)})
                            </small>
                          )}
                        </span>
                        <PriorityBadge priority={aiAnalysis.suggestedPriority} />
                      </div>

                      {aiAnalysis.requiresAdminReview && (
                        <span className="ai-badge-review">Admin Review Required</span>
                      )}

                      {aiAnalysis.reason && (
                        <p className="ai-meta-text">{aiAnalysis.reason}</p>
                      )}

                      {aiAnalysis.priorityConfidence !== null &&
                        aiAnalysis.priorityConfidence !== undefined && (
                          <p className="ai-meta-text">
                            Priority confidence:{' '}
                            <strong>{formatConfidence(aiAnalysis.priorityConfidence)}</strong>
                          </p>
                        )}

                      {aiAnalysis.safetyEscalated && aiAnalysis.emergencyGuidance && (
                        <div className="ai-safety-banner">
                          <strong>⚠ Safety Warning:</strong>{' '}
                          {aiAnalysis.emergencyGuidance}
                        </div>
                      )}
                    </div>
                  )}
                </div>
              )}

              <label>Category</label>
              <select
                name="category"
                value={formData.category}
                onChange={handleChange}
                disabled={isTechnician}
              >
                <option value="">Auto-detect on submit</option>
                {CATEGORIES.map((cat) => (
                  <option key={cat} value={cat}>
                    {cat}
                  </option>
                ))}
              </select>

              <label>Priority</label>
              <select
                name="priority"
                value={formData.priority}
                onChange={handleChange}
                disabled={isTechnician}
              >
                <option value="LOW">LOW (Neutral)</option>
                <option value="MEDIUM">MEDIUM (Informational)</option>
                <option value="HIGH">HIGH (Warning)</option>
                <option value="CRITICAL">CRITICAL (Urgent)</option>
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
                <p>
                  📍 {selectedRequest.location}
                  {selectedRequest.locationType && (
                    <span className="ai-category-pill" style={{ marginLeft: 8 }}>
                      {selectedRequest.locationType}
                    </span>
                  )}
                </p>
              </div>

              <div className="detail-grid">
                <div className="detail-item">
                  <label>Category</label>
                  <span className="ai-category-pill">
                    {selectedRequest.category || selectedRequest.predictedCategory || 'Uncategorized'}
                  </span>
                </div>

                <div className="detail-item">
                  <label>Priority</label>
                  <PriorityBadge priority={selectedRequest.priority} />
                </div>

                <div className="detail-item">
                  <label>Status</label>
                  <span className={`status ${selectedRequest.status?.toLowerCase()}`}>
                    {selectedRequest.status?.replace('_', ' ')}
                  </span>
                </div>

                <div className="detail-item">
                  <label>AI Status</label>
                  {selectedRequest.aiOverridden ? (
                    <span className="ai-badge-override">Admin Overridden</span>
                  ) : selectedRequest.aiRequiresAdminReview ? (
                    <span className="ai-badge-review">Review Pending</span>
                  ) : selectedRequest.aiAvailable ? (
                    <span className="ai-category-pill">AI Analyzed</span>
                  ) : (
                    <span className="ai-category-pill">AI Unavailable</span>
                  )}
                </div>
              </div>

              <div className="detail-item ai-review-box">
                <label>AI Analysis &amp; Triage Details</label>
                {selectedRequest.aiAvailable ? (
                  <>
                    <p>
                      <strong>Predicted Category:</strong>{' '}
                      {selectedRequest.predictedCategory || '—'}
                      {formatConfidence(selectedRequest.categoryConfidence) &&
                        ` (${formatConfidence(selectedRequest.categoryConfidence)} confidence)`}
                      {selectedRequest.categorySource && ` • ${selectedRequest.categorySource}`}
                    </p>
                    <p>
                      <strong>Suggested Priority:</strong>{' '}
                      {selectedRequest.suggestedPriority || '—'}
                      {formatConfidence(selectedRequest.priorityConfidence) &&
                        ` (${formatConfidence(selectedRequest.priorityConfidence)} confidence)`}
                      {selectedRequest.prioritySource && ` • ${selectedRequest.prioritySource}`}
                    </p>
                    {selectedRequest.aiReason && (
                      <p className="ai-meta-text">{selectedRequest.aiReason}</p>
                    )}
                    {selectedRequest.aiSafetyEscalated && selectedRequest.aiEmergencyGuidance && (
                      <div className="ai-safety-banner">
                        <strong>⚠ Safety Guidance:</strong>{' '}
                        {selectedRequest.aiEmergencyGuidance}
                      </div>
                    )}
                  </>
                ) : (
                  <p className="ai-meta-text">
                    {selectedRequest.aiErrorMessage ||
                      'AI analysis unavailable for this request.'}
                  </p>
                )}

                {selectedRequest.aiReviewedAt && (
                  <p className="ai-meta-text" style={{ marginTop: 8 }}>
                    Reviewed by <strong>{selectedRequest.aiReviewedByName || 'Admin'}</strong>{' '}
                    on {formatDate(selectedRequest.aiReviewedAt)}
                    {selectedRequest.aiOverridden ? ' (Overridden)' : ' (Accepted)'}
                  </p>
                )}

                {isAdmin && (
                  <div style={{ marginTop: 12, borderTop: '1px solid #e2e8f0', paddingTop: 10 }}>
                    <label>Admin Review — Confirm or Override</label>
                    <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', marginBottom: 8 }}>
                      <select
                        value={reviewCategory}
                        onChange={(e) => setReviewCategory(e.target.value)}
                        style={{ flex: 1, minWidth: 140, padding: '8px 10px', borderRadius: 6, border: '1px solid #cbd5e1' }}
                      >
                        {CATEGORIES.map((cat) => (
                          <option key={cat} value={cat}>
                            {cat}
                          </option>
                        ))}
                      </select>
                      <select
                        value={reviewPriority}
                        onChange={(e) => setReviewPriority(e.target.value)}
                        style={{ flex: 1, minWidth: 140, padding: '8px 10px', borderRadius: 6, border: '1px solid #cbd5e1' }}
                      >
                        <option value="LOW">LOW (Neutral)</option>
                        <option value="MEDIUM">MEDIUM (Informational)</option>
                        <option value="HIGH">HIGH (Warning)</option>
                        <option value="CRITICAL">CRITICAL (Urgent)</option>
                      </select>
                    </div>
                    <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                      {selectedRequest.predictedCategory && selectedRequest.suggestedPriority && (
                        <button
                          type="button"
                          className="view-btn"
                          disabled={savingReview}
                          onClick={() => handleSaveAiReview(true)}
                        >
                          Accept AI Suggestion
                        </button>
                      )}
                      <button
                        type="button"
                        className="edit-btn"
                        disabled={savingReview}
                        onClick={() => handleSaveAiReview(false)}
                      >
                        {savingReview ? 'Saving...' : 'Save Confirmed Review'}
                      </button>
                    </div>
                  </div>
                )}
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
                {(selectedRequest.emergencyAttentionRequired || selectedRequest.aiSafetyEscalated) && (
                  <div className="ai-safety-banner" style={{ marginBottom: 10 }}>
                    <strong>⚠ Emergency Attention Required:</strong> Follow immediate safety and
                    emergency response procedures. Standard technician assignment is not a
                    substitute for emergency services.
                  </div>
                )}
                {selectedRequest.technician ? (
                  <>
                    <h3>
                      {selectedRequest.technician.name}{' '}
                      <span className={`assign-mode-chip ${selectedRequest.autoAssigned ? 'auto' : 'manual'}`}>
                        {selectedRequest.autoAssigned ? 'Auto-Assigned' : 'Manual Assignment'}
                      </span>
                    </h3>
                    <p>Role: {selectedRequest.technician.roleTitle || selectedRequest.technician.specialization}</p>
                    <p>Email: {selectedRequest.technician.email}</p>
                    <p>Phone: {selectedRequest.technician.phone}</p>
                    <p>Specialization: {selectedRequest.technician.specialization}</p>
                    <p>Availability: {selectedRequest.technician.availability}</p>
                    {selectedRequest.assignedAt && (
                      <p className="ai-meta-text">
                        <strong>Assigned At:</strong> {formatDate(selectedRequest.assignedAt)}
                      </p>
                    )}
                    {selectedRequest.assignmentScore !== null &&
                      selectedRequest.assignmentScore !== undefined && (
                        <p className="ai-meta-text">
                          <strong>Match Score:</strong> {selectedRequest.assignmentScore}/100
                        </p>
                      )}
                    {selectedRequest.assignmentReason && (
                      <p className="ai-meta-text">
                        <strong>Selection Reason:</strong> {selectedRequest.assignmentReason}
                      </p>
                    )}
                    {selectedRequest.assignmentOverrideReason && (
                      <p className="ai-meta-text">
                        <strong>Override Reason:</strong>{' '}
                        {selectedRequest.assignmentOverrideReason}
                      </p>
                    )}
                  </>
                ) : (
                  <>
                    <p>
                      No technician assigned yet.
                      {selectedRequest.needsManualAssignment && (
                        <span className="assign-mode-chip unassigned" style={{ marginLeft: 8 }}>
                          Manual Assignment Required
                        </span>
                      )}
                    </p>
                    {selectedRequest.assignmentReason && (
                      <p className="ai-meta-text">{selectedRequest.assignmentReason}</p>
                    )}
                  </>
                )}

                {isAdmin &&
                  selectedRequest.status !== 'COMPLETED' &&
                  selectedRequest.status !== 'CANCELLED' && (
                    <div className="ai-review-box" style={{ marginTop: 12 }}>
                      <div className="ai-result-row">
                        <strong style={{ fontSize: 13 }}>
                          Intelligent Technician Recommendation
                        </strong>
                        <button
                          type="button"
                          className="view-btn"
                          disabled={loadingRecs}
                          onClick={() => handleLoadRecommendations(selectedRequest.id)}
                        >
                          {loadingRecs
                            ? 'Loading...'
                            : recommendationsData
                            ? 'Refresh Recommendations'
                            : 'Get Recommendations'}
                        </button>
                      </div>
                      <small style={{ color: '#647187', display: 'block', marginBottom: 6 }}>
                        Rule-based weighted scoring: Specialization 50% • Availability 25% • Workload 25%
                      </small>

                      {recError && (
                        <div className="error-message" style={{ marginTop: 8, marginBottom: 8 }}>
                          {recError}
                        </div>
                      )}

                      {recommendationsData && (
                        <div>
                          <p className="ai-meta-text">{recommendationsData.message}</p>
                          {recommendationsData.recommendations.map((rec) => (
                            <div key={rec.technicianId} className="rec-card">
                              <div className="rec-header">
                                <strong>{rec.technicianName}</strong>
                                <span className="rec-score">
                                  Score: {rec.score}/100
                                </span>
                              </div>
                              <div className="rec-stats">
                                <span>{rec.specialization}</span>
                                <span>• {rec.availability}</span>
                                <span>• Active: {rec.activeWorkload}</span>
                                <span>• Pending: {rec.pendingCount}</span>
                              </div>
                              <p className="ai-meta-text">{rec.reason}</p>
                              <button
                                type="button"
                                className="primary-btn"
                                style={{ marginTop: 8, padding: '7px 12px', fontSize: 12 }}
                                disabled={
                                  assigningTech ||
                                  selectedRequest.technician?.id === rec.technicianId
                                }
                                onClick={() => handleAssignTechnician(rec.technicianId)}
                              >
                                {selectedRequest.technician?.id === rec.technicianId
                                  ? 'Already Assigned'
                                  : assigningTech
                                  ? 'Assigning...'
                                  : 'Assign Technician'}
                              </button>
                            </div>
                          ))}
                        </div>
                      )}

                      <div style={{ marginTop: 12, borderTop: '1px solid #e2e8f0', paddingTop: 10 }}>
                        <label>Manual Assignment</label>
                        <select
                          value={manualTechId}
                          onChange={(e) => setManualTechId(e.target.value)}
                          style={{
                            width: '100%',
                            padding: '8px 10px',
                            borderRadius: 6,
                            border: '1px solid #cbd5e1',
                            marginBottom: 8
                          }}
                        >
                          <option value="">Select technician...</option>
                          {technicians.map((tech) => (
                            <option key={tech.id} value={tech.id}>
                              {tech.name} — {tech.specialization} ({tech.availability})
                            </option>
                          ))}
                        </select>

                        {(() => {
                          const picked = technicians.find(
                            (t) => String(t.id) === String(manualTechId)
                          );
                          const isBusy = picked && picked.availability !== 'AVAILABLE';
                          if (!isBusy) return null;
                          return (
                            <div style={{ marginBottom: 8 }}>
                              <label className="ai-checkbox-label" style={{ marginBottom: 6 }}>
                                <input
                                  type="checkbox"
                                  checked={overrideUnavailable}
                                  onChange={(e) => setOverrideUnavailable(e.target.checked)}
                                />
                                Override unavailable ({picked.availability}) status
                              </label>
                              {overrideUnavailable && (
                                <input
                                  type="text"
                                  value={overrideReason}
                                  onChange={(e) => setOverrideReason(e.target.value)}
                                  placeholder="Required reason for override..."
                                  style={{
                                    width: '100%',
                                    padding: '8px 10px',
                                    borderRadius: 6,
                                    border: '1px solid #cbd5e1'
                                  }}
                                />
                              )}
                            </div>
                          );
                        })()}

                        <button
                          type="button"
                          className="edit-btn"
                          disabled={assigningTech || !manualTechId}
                          onClick={() => {
                            const picked = technicians.find(
                              (t) => String(t.id) === String(manualTechId)
                            );
                            const isBusy = picked && picked.availability !== 'AVAILABLE';
                            handleAssignTechnician(
                              manualTechId,
                              isBusy
                                ? {
                                    overrideUnavailable,
                                    overrideReason
                                  }
                                : null
                            );
                          }}
                        >
                          {assigningTech ? 'Assigning...' : 'Confirm Manual Assignment'}
                        </button>
                      </div>
                    </div>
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
            to={getDashboardPath(user?.role)}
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
              <NavLink
                to="/analytics"
                className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}
              >
                <span>📊</span> Analytics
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
        element={
          user ? <Navigate to={getDashboardPath(user.role)} replace /> : <LoginPage />
        }
      />
      <Route
        path="/register"
        element={
          user ? <Navigate to={getDashboardPath(user.role)} replace /> : <RegisterPage />
        }
      />
      <Route path="/unauthorized" element={<UnauthorizedPage />} />

      <Route
        path="/"
        element={
          <Navigate
            to={user ? getDashboardPath(user.role) : '/login'}
            replace
          />
        }
      />
      <Route
        path="/user/dashboard"
        element={
          <ProtectedRoute allowedRoles={['USER']}>
            <AppLayout>
              <DashboardContent />
            </AppLayout>
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/dashboard"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AppLayout>
              <DashboardContent />
            </AppLayout>
          </ProtectedRoute>
        }
      />
      <Route
        path="/technician/dashboard"
        element={
          <ProtectedRoute allowedRoles={['TECHNICIAN']}>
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
      <Route
        path="/analytics"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AppLayout>
              <AnalyticsPage />
            </AppLayout>
          </ProtectedRoute>
        }
      />
      <Route
        path="*"
        element={
          <Navigate
            to={user ? getDashboardPath(user.role) : '/login'}
            replace
          />
        }
      />
    </Routes>
  );
}

export default App;
