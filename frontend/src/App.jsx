
import { useState, useEffect } from 'react';
import './App.css';
import Technicians from './Technicians';

const API_URL = 'http://localhost:8080/api/requests';
const TECHNICIAN_API_URL = 'http://localhost:8080/api/technicians';

function App() {
  const [currentPage, setCurrentPage] = useState('dashboard');

  const [requests, setRequests] = useState([]);
  const [technicians, setTechnicians] = useState([]);

  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);

  const [showForm, setShowForm] = useState(false);
  const [editingId, setEditingId] = useState(null);
  const [selectedRequest, setSelectedRequest] = useState(null);

  const [technicianId, setTechnicianId] = useState('');

  const [formData, setFormData] = useState({
    title: '',
    description: '',
    location: '',
    priority: 'MEDIUM',
    status: 'PENDING'
  });

  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  const [searchTerm, setSearchTerm] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [priorityFilter, setPriorityFilter] = useState('ALL');

  // Fetch service requests
  const fetchRequests = async () => {
    try {
      setLoading(true);

      const response = await fetch(API_URL);

      if (!response.ok) {
        throw new Error('Failed to fetch requests');
      }

      const data = await response.json();
      setRequests(data);
      setError('');
    } catch (err) {
      setError('Unable to connect to the server. Please check your backend.');
    } finally {
      setLoading(false);
    }
  };

  // Fetch technicians
  const fetchTechnicians = async () => {
    try {
      const response = await fetch(TECHNICIAN_API_URL);

      if (!response.ok) {
        throw new Error('Failed to fetch technicians');
      }

      const data = await response.json();
      setTechnicians(data);
    } catch (err) {
      console.error('Error fetching technicians:', err);
    }
  };

  useEffect(() => {
    fetchRequests();
    fetchTechnicians();
  }, []);

  // Handle form inputs
  const handleChange = (e) => {
    setFormData({
      ...formData,
      [e.target.name]: e.target.value
    });
  };

  // Open new request form
  const openForm = () => {
    setEditingId(null);

    setFormData({
      title: '',
      description: '',
      location: '',
      priority: 'MEDIUM',
      status: 'PENDING'
    });

    setTechnicianId('');
    setShowForm(true);
    setSelectedRequest(null);
    setMessage('');
    setError('');

    fetchTechnicians();
  };

  // Close form
  const closeForm = () => {
    setShowForm(false);
    setEditingId(null);
    setTechnicianId('');
  };

  // Edit request
  const handleEdit = (request) => {
    setEditingId(request.id);

    setFormData({
      title: request.title || '',
      description: request.description || '',
      location: request.location || '',
      priority: request.priority || 'MEDIUM',
      status: request.status || 'PENDING'
    });

    setTechnicianId(
      request.technician?.id
        ? String(request.technician.id)
        : ''
    );

    setSelectedRequest(null);
    setShowForm(true);
    setMessage('');
    setError('');

    fetchTechnicians();
  };

  // Create or update request and assign technician
  const handleSubmit = async (e) => {
    e.preventDefault();

    setSubmitting(true);
    setMessage('');
    setError('');

    const requestData = {
      ...formData,
      status: editingId ? formData.status : 'PENDING'
    };

    try {
      // Save service request first
      const response = await fetch(
        editingId ? `${API_URL}/${editingId}` : API_URL,
        {
          method: editingId ? 'PUT' : 'POST',
          headers: {
            'Content-Type': 'application/json'
          },
          body: JSON.stringify(requestData)
        }
      );

      if (!response.ok) {
        throw new Error('Unable to save request');
      }

      const savedRequest = await response.json();

      const requestId = editingId || savedRequest.id;

      // Assign or unassign technician
      if (technicianId) {
        const assignResponse = await fetch(
          `${API_URL}/${requestId}/assign/${technicianId}`,
          {
            method: 'PUT'
          }
        );

        if (!assignResponse.ok) {
          throw new Error(
            'Request saved, but technician assignment failed.'
          );
        }
      } else if (editingId) {
        // Clear previous assignment when editing and selecting none
        const unassignResponse = await fetch(
          `${API_URL}/${requestId}/unassign`,
          {
            method: 'PUT'
          }
        );

        if (!unassignResponse.ok) {
          throw new Error(
            'Request saved, but technician could not be unassigned.'
          );
        }
      }

      setMessage(
        editingId
          ? 'Request updated successfully!'
          : 'Request created successfully!'
      );

      closeForm();

      await fetchRequests();
      await fetchTechnicians();

    } catch (err) {
      setError(
        err.message || 'Something went wrong while saving the request.'
      );
    } finally {
      setSubmitting(false);
    }
  };

  // Delete request
  const handleDelete = async (id) => {
    const confirmed = window.confirm(
      'Are you sure you want to delete this request?'
    );

    if (!confirmed) return;

    try {
      const response = await fetch(`${API_URL}/${id}`, {
        method: 'DELETE'
      });

      if (!response.ok) {
        throw new Error('Delete failed');
      }

      setRequests((previous) =>
        previous.filter((request) => request.id !== id)
      );

      setSelectedRequest(null);
      setMessage('Request deleted successfully!');
      setError('');

    } catch (err) {
      setError('Unable to delete request.');
    }
  };

  // Search and filter
  const filteredRequests = requests.filter((request) => {
    const search = searchTerm.toLowerCase();

    const matchesSearch =
      (request.title || '').toLowerCase().includes(search) ||
      (request.location || '').toLowerCase().includes(search);

    const matchesStatus =
      statusFilter === 'ALL' ||
      request.status === statusFilter;

    const matchesPriority =
      priorityFilter === 'ALL' ||
      request.priority === priorityFilter;

    return matchesSearch && matchesStatus && matchesPriority;
  });

  // Dashboard statistics
  const totalRequests = requests.length;

  const pendingRequests = requests.filter(
    (r) => r.status === 'PENDING'
  ).length;

  const inProgressRequests = requests.filter(
    (r) => r.status === 'IN_PROGRESS'
  ).length;

  const completedRequests = requests.filter(
    (r) => r.status === 'COMPLETED'
  ).length;

  // Format date
  const formatDate = (date) => {
    if (!date) return 'Not available';

    const parsedDate = new Date(date);

    if (Number.isNaN(parsedDate.getTime())) {
      return 'Not available';
    }

    return parsedDate.toLocaleString();
  };

  // Switch pages
  const navigateTo = (page) => {
    setCurrentPage(page);
    setShowForm(false);
    setSelectedRequest(null);
    setMessage('');
    setError('');

    if (page === 'technicians') {
      fetchTechnicians();
    }

    if (page === 'dashboard') {
      fetchRequests();
    }
  };

  return (
    <div className="app-container">

      {/* Sidebar */}
      <aside className="sidebar">

        <div className="logo">
          <span>🔧</span> FixIt
        </div>

        <nav>

          <button
            className={`nav-item ${
              currentPage === 'dashboard' ? 'active' : ''
            }`}
            onClick={() => navigateTo('dashboard')}
          >
            <span>▦</span> Dashboard
          </button>

          <button
            className={`nav-item ${
              currentPage === 'technicians' ? 'active' : ''
            }`}
            onClick={() => navigateTo('technicians')}
          >
            <span>👨‍🔧</span> Technicians
          </button>

        </nav>

        <div className="sidebar-bottom">
          <p>Service Management System</p>
        </div>

      </aside>

      {/* Main Content */}
      <main className="main-content">

        {/* Dashboard Page */}
        {currentPage === 'dashboard' && (

          <>

            {/* Header */}
            <header className="top-header">

              <div>
                <h2>Dashboard</h2>
                <p>Welcome back! Here's your service overview.</p>
              </div>

              <div className="admin-profile">
                <div className="profile-icon">A</div>

                <div>
                  <strong>Admin</strong>
                  <small>Administrator</small>
                </div>
              </div>

            </header>

            {/* Welcome Banner */}
            <section className="welcome-banner">

              <div>
                <h1>Welcome to FixIt 👋</h1>
                <p>
                  Manage and track all your maintenance requests in one place.
                </p>
              </div>

              <button className="primary-btn" onClick={openForm}>
                + New Request
              </button>

            </section>

            {/* Messages */}
            {message && (
              <div className="success-message">
                {message}
              </div>
            )}

            {error && (
              <div className="error-message">
                {error}
              </div>
            )}

            {/* Statistics */}
            <section className="stats-grid">

              <div className="stat-card">
                <p>Total Requests</p>
                <h2>{totalRequests}</h2>
                <span>All service requests</span>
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

            {/* Service Requests */}
            <section className="requests-section">

              <div className="section-heading">

                <div>
                  <h2>Service Requests</h2>
                  <p>View and manage maintenance requests.</p>
                </div>

              </div>

              {/* Search and Filters */}
              <div className="filter-container">

                <input
                  type="text"
                  className="search-input"
                  placeholder="Search by title or location..."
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

              {/* Requests Table */}
              <div className="table-container">

                {loading ? (

                  <p className="empty-message">
                    Loading requests...
                  </p>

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

                            <td>
                              {request.technician?.name || 'Unassigned'}
                            </td>

                            <td className="action-buttons">

                              <button
                                className="view-btn"
                                onClick={() => setSelectedRequest(request)}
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
                              ? 'No service requests found.'
                              : 'No matching requests found.'}
                          </td>
                        </tr>

                      )}

                    </tbody>

                  </table>

                )}

              </div>

            </section>

            {/* Create / Edit Request Modal */}
            {showForm && (

              <div
                className="modal-overlay"
                onClick={closeForm}
              >

                <div
                  className="modal-content"
                  onClick={(e) => e.stopPropagation()}
                >

                  <div className="modal-header">

                    <h2>
                      {editingId ? 'Edit Request' : 'Create New Request'}
                    </h2>

                    <button
                      className="close-btn"
                      onClick={closeForm}
                    >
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
                      required
                    />

                    <label>Description</label>

                    <textarea
                      name="description"
                      value={formData.description}
                      onChange={handleChange}
                      placeholder="Describe the issue"
                      required
                    />

                    <label>Location</label>

                    <input
                      type="text"
                      name="location"
                      value={formData.location}
                      onChange={handleChange}
                      placeholder="Enter location"
                      required
                    />

                    <label>Priority</label>

                    <select
                      name="priority"
                      value={formData.priority}
                      onChange={handleChange}
                    >
                      <option value="HIGH">High</option>
                      <option value="MEDIUM">Medium</option>
                      <option value="LOW">Low</option>
                    </select>

                    {/* Technician Assignment */}
                    <label>Assign Technician</label>

                    <select
                      value={technicianId}
                      onChange={(e) => setTechnicianId(e.target.value)}
                    >
                      <option value="">No technician assigned</option>

                      {technicians.map((technician) => (
                        <option
                          key={technician.id}
                          value={technician.id}
                        >
                          {technician.name} - {technician.specialization}
                          {' '}({technician.availability})
                        </option>
                      ))}
                    </select>

                    {technicians.length === 0 && (
                      <small>
                        No technicians registered. Add a technician from the
                        Technicians page first.
                      </small>
                    )}

                    {editingId && (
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
                        </select>

                      </>
                    )}

                    <div className="form-actions">

                      <button
                        type="button"
                        className="cancel-btn"
                        onClick={closeForm}
                      >
                        Cancel
                      </button>

                      <button
                        type="submit"
                        className="primary-btn"
                        disabled={submitting}
                      >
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

            {/* View Request Details Modal */}
            {selectedRequest && (

              <div
                className="modal-overlay"
                onClick={() => setSelectedRequest(null)}
              >

                <div
                  className="modal-content details-modal"
                  onClick={(e) => e.stopPropagation()}
                >

                  <div className="modal-header">

                    <div>
                      <h2>Request Details</h2>
                      <p className="request-number">
                        Request #{selectedRequest.id}
                      </p>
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
                      <p>
                        {selectedRequest.description || 'No description provided.'}
                      </p>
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

                    {/* Assigned Technician Details */}
                    <div className="detail-item">
                      <label>Assigned Technician</label>

                      {selectedRequest.technician ? (
                        <>
                          <h3>{selectedRequest.technician.name}</h3>
                          <p>
                            Email: {selectedRequest.technician.email}
                          </p>
                          <p>
                            Phone: {selectedRequest.technician.phone}
                          </p>
                          <p>
                            Specialization: {selectedRequest.technician.specialization}
                          </p>
                          <p>
                            Availability: {selectedRequest.technician.availability}
                          </p>
                        </>
                      ) : (
                        <p>No technician assigned.</p>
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

                    <button
                      className="edit-btn"
                      onClick={() => handleEdit(selectedRequest)}
                    >
                      Edit Request
                    </button>

                    <button
                      className="delete-btn"
                      onClick={() => handleDelete(selectedRequest.id)}
                    >
                      Delete Request
                    </button>

                  </div>

                </div>

              </div>

            )}

          </>

        )}

        {/* Technician Management Page */}
        {currentPage === 'technicians' && (
          <Technicians />
        )}

      </main>

    </div>
  );
}

export default App;
