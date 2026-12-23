import { useState, useEffect } from 'react';
import './Technicians.css';
import { techniciansApi } from './api/techniciansApi';

const SPECIALIZATIONS = [
  'Electrical',
  'Plumbing',
  'HVAC',
  'Civil',
  'IT Support',
  'Cleaning',
  'Security and Safety',
  'General Maintenance'
];

const AVAILABILITY_OPTIONS = ['AVAILABLE', 'BUSY', 'UNAVAILABLE'];

const EMPTY_FORM = {
  name: '',
  roleTitle: '',
  email: '',
  phone: '',
  specialization: '',
  skills: '',
  experienceYears: 0,
  availability: 'AVAILABLE',
  initialPassword: ''
};

function formatDate(date) {
  if (!date) return 'Not available';
  const parsed = new Date(date);
  return Number.isNaN(parsed.getTime()) ? 'Not available' : parsed.toLocaleString();
}

function Technicians() {
  const [technicians, setTechnicians] = useState([]);
  const [loading, setLoading] = useState(true);

  const [showForm, setShowForm] = useState(false);
  const [editingId, setEditingId] = useState(null);
  const [selectedTechnician, setSelectedTechnician] = useState(null);

  const [searchTerm, setSearchTerm] = useState('');
  const [specializationFilter, setSpecializationFilter] = useState('ALL');
  const [availabilityFilter, setAvailabilityFilter] = useState('ALL');

  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [updatingId, setUpdatingId] = useState(null);

  const [loginTarget, setLoginTarget] = useState(null);
  const [loginPassword, setLoginPassword] = useState('');
  const [creatingLogin, setCreatingLogin] = useState(false);

  const [formData, setFormData] = useState(EMPTY_FORM);

  const fetchTechnicians = async () => {
    try {
      setLoading(true);
      const data = await techniciansApi.getAll();
      setTechnicians(data);
      setError('');
    } catch (err) {
      setError(err.message || 'Unable to load technicians. Check your backend.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    let active = true;

    const loadTechnicians = async () => {
      try {
        const data = await techniciansApi.getAll();
        if (active) {
          setTechnicians(data);
          setError('');
        }
      } catch (err) {
        if (active) {
          setError(err.message || 'Unable to load technicians. Check your backend.');
        }
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    };

    loadTechnicians();
    return () => {
      active = false;
    };
  }, []);

  const handleChange = (e) => {
    const value =
      e.target.name === 'experienceYears'
        ? Math.max(0, Math.min(60, Number(e.target.value) || 0))
        : e.target.value;
    setFormData((prev) => ({
      ...prev,
      [e.target.name]: value
    }));
  };

  const openAddForm = () => {
    setEditingId(null);
    setFormData(EMPTY_FORM);
    setShowForm(true);
    setMessage('');
    setError('');
  };

  const closeForm = () => {
    setShowForm(false);
    setEditingId(null);
  };

  const handleEdit = (technician) => {
    setEditingId(technician.id);
    setSelectedTechnician(null);
    setFormData({
      name: technician.name || '',
      roleTitle: technician.roleTitle || '',
      email: technician.email || '',
      phone: technician.phone || '',
      specialization: technician.specialization || '',
      skills: technician.skills || '',
      experienceYears: technician.experienceYears ?? 0,
      availability: technician.availability || 'AVAILABLE',
      initialPassword: ''
    });
    setShowForm(true);
    setMessage('');
    setError('');
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    setMessage('');
    setError('');

    try {
      const payload = {
        name: formData.name,
        roleTitle: formData.roleTitle,
        email: formData.email,
        phone: formData.phone,
        specialization: formData.specialization,
        skills: formData.skills,
        experienceYears: Number(formData.experienceYears) || 0,
        availability: formData.availability,
        ...(editingId ? {} : { initialPassword: formData.initialPassword })
      };

      if (editingId) {
        await techniciansApi.update(editingId, payload);
      } else {
        await techniciansApi.create(payload);
      }

      setMessage(
        editingId
          ? 'Technician updated successfully!'
          : 'Technician and login account created successfully!'
      );
      closeForm();
      await fetchTechnicians();
    } catch (err) {
      setError(err.message || 'Something went wrong.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleAvailabilityChange = async (technician, nextAvailability) => {
    setUpdatingId(technician.id);
    setMessage('');
    setError('');
    try {
      const updated = await techniciansApi.updateAvailability(
        technician.id,
        nextAvailability
      );
      setTechnicians((prev) =>
        prev.map((t) => (t.id === updated.id ? updated : t))
      );
      if (selectedTechnician?.id === updated.id) {
        setSelectedTechnician(updated);
      }
      setMessage(`${updated.name}'s availability updated to ${updated.availability}.`);
    } catch (err) {
      setError(err.message || 'Unable to update availability.');
    } finally {
      setUpdatingId(null);
    }
  };

  const handleToggleAccountStatus = async (technician) => {
    const nextEnabled = !technician.accountEnabled;
    setUpdatingId(technician.id);
    setMessage('');
    setError('');
    try {
      const updated = await techniciansApi.updateAccountStatus(
        technician.id,
        nextEnabled
      );
      setTechnicians((prev) =>
        prev.map((t) => (t.id === updated.id ? updated : t))
      );
      if (selectedTechnician?.id === updated.id) {
        setSelectedTechnician(updated);
      }
      setMessage(
        `${updated.name}'s login account has been ${nextEnabled ? 'activated' : 'deactivated'}.`
      );
    } catch (err) {
      setError(err.message || 'Unable to update account status.');
    } finally {
      setUpdatingId(null);
    }
  };

  const handleDelete = async (id) => {
    const confirmed = window.confirm(
      'Are you sure you want to delete this technician?'
    );
    if (!confirmed) return;

    try {
      await techniciansApi.remove(id);
      setTechnicians((prev) => prev.filter((t) => t.id !== id));
      if (selectedTechnician?.id === id) {
        setSelectedTechnician(null);
      }
      setMessage('Technician deleted successfully!');
      setError('');
    } catch (err) {
      setError(err.message || 'Unable to delete technician.');
    }
  };

  const openCreateLogin = (technician) => {
    setLoginTarget(technician);
    setLoginPassword('');
    setMessage('');
    setError('');
  };

  const handleCreateLogin = async (e) => {
    e.preventDefault();
    if (!loginTarget) return;
    setCreatingLogin(true);
    setMessage('');
    setError('');
    try {
      await techniciansApi.createLogin(loginTarget.id, loginPassword);
      setMessage(
        `Login account created for ${loginTarget.email}! They can now sign in at /login.`
      );
      setLoginTarget(null);
      setLoginPassword('');
      await fetchTechnicians();
    } catch (err) {
      setError(err.message || 'Unable to create technician login account.');
    } finally {
      setCreatingLogin(false);
    }
  };

  const availableSpecializations = Array.from(
    new Set([
      ...SPECIALIZATIONS,
      ...technicians.map((t) => t.specialization).filter(Boolean)
    ])
  );

  const filteredTechnicians = technicians.filter((technician) => {
    const search = searchTerm.toLowerCase().trim();
    const matchesSearch =
      !search ||
      (technician.name || '').toLowerCase().includes(search) ||
      (technician.email || '').toLowerCase().includes(search) ||
      (technician.roleTitle || '').toLowerCase().includes(search) ||
      (technician.skills || '').toLowerCase().includes(search) ||
      (technician.specialization || '').toLowerCase().includes(search);

    const matchesSpec =
      specializationFilter === 'ALL' ||
      (technician.specialization || '').toLowerCase() ===
        specializationFilter.toLowerCase();

    const matchesAvail =
      availabilityFilter === 'ALL' ||
      (technician.availability || '').toUpperCase() === availabilityFilter;

    return matchesSearch && matchesSpec && matchesAvail;
  });

  const availableCount = technicians.filter((t) => t.availability === 'AVAILABLE').length;
  const busyCount = technicians.filter((t) => t.availability === 'BUSY').length;
  const unavailableCount = technicians.filter((t) => t.availability === 'UNAVAILABLE').length;

  return (
    <div className="technicians-page">
      <div className="technicians-header">
        <div>
          <h1>Technician Management</h1>
          <p>Manage maintenance specialists across all 8 service categories.</p>
        </div>
        <button className="tech-primary-btn" onClick={openAddForm}>
          + Add Technician
        </button>
      </div>

      {message && <div className="tech-success-message">{message}</div>}
      {error && <div className="tech-error-message">{error}</div>}

      <div className="tech-stats-grid tech-stats-grid-4">
        <div className="tech-stat-card">
          <p>Total Technicians</p>
          <h2>{technicians.length}</h2>
        </div>
        <div className="tech-stat-card">
          <p>Available</p>
          <h2>{availableCount}</h2>
        </div>
        <div className="tech-stat-card">
          <p>Busy</p>
          <h2>{busyCount}</h2>
        </div>
        <div className="tech-stat-card">
          <p>Unavailable</p>
          <h2>{unavailableCount}</h2>
        </div>
      </div>

      <section className="tech-table-section">
        <div className="tech-section-header">
          <div>
            <h2>Maintenance Team Directory</h2>
            <p>
              Showing {filteredTechnicians.length} of {technicians.length} technician(s).
            </p>
          </div>
        </div>

        <div className="tech-filter-bar">
          <input
            type="text"
            className="tech-search"
            placeholder="Search by name, role, skills, email, or specialization..."
            value={searchTerm}
            onChange={(e) => setSearchTerm(e.target.value)}
          />

          <select
            className="tech-filter-select"
            value={specializationFilter}
            onChange={(e) => setSpecializationFilter(e.target.value)}
          >
            <option value="ALL">All Specializations</option>
            {availableSpecializations.map((spec) => (
              <option key={spec} value={spec}>
                {spec}
              </option>
            ))}
          </select>

          <select
            className="tech-filter-select"
            value={availabilityFilter}
            onChange={(e) => setAvailabilityFilter(e.target.value)}
          >
            <option value="ALL">All Availability</option>
            {AVAILABILITY_OPTIONS.map((opt) => (
              <option key={opt} value={opt}>
                {opt}
              </option>
            ))}
          </select>
        </div>

        <div className="tech-table-container">
          {loading ? (
            <p className="tech-empty">Loading technicians...</p>
          ) : (
            <table className="tech-table">
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Technician</th>
                  <th>Specialization</th>
                  <th>Experience</th>
                  <th>Availability</th>
                  <th>Account</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {filteredTechnicians.length > 0 ? (
                  filteredTechnicians.map((technician) => {
                    const hasLogin = Boolean(technician.userId);
                    const isEnabled = Boolean(technician.accountEnabled);
                    return (
                      <tr key={technician.id}>
                        <td>#{technician.id}</td>
                        <td>
                          <strong>{technician.name}</strong>
                          <div className="tech-subtext">
                            {technician.roleTitle || technician.specialization}
                          </div>
                          <div className="tech-subtext">{technician.email}</div>
                        </td>
                        <td>
                          <span className="tech-spec-pill">
                            {technician.specialization}
                          </span>
                        </td>
                        <td>
                          {technician.experienceYears ?? 0}{' '}
                          {(technician.experienceYears ?? 0) === 1 ? 'yr' : 'yrs'}
                        </td>
                        <td>
                          <select
                            className={`tech-avail-select ${(technician.availability || '').toLowerCase()}`}
                            value={technician.availability || 'AVAILABLE'}
                            disabled={updatingId === technician.id}
                            onChange={(e) =>
                              handleAvailabilityChange(technician, e.target.value)
                            }
                          >
                            {AVAILABILITY_OPTIONS.map((opt) => (
                              <option key={opt} value={opt}>
                                {opt}
                              </option>
                            ))}
                          </select>
                        </td>
                        <td>
                          <span
                            className={`tech-availability ${
                              !hasLogin
                                ? 'unavailable'
                                : isEnabled
                                ? 'available'
                                : 'busy'
                            }`}
                          >
                            {!hasLogin
                              ? 'NO LOGIN'
                              : isEnabled
                              ? 'ACTIVE'
                              : 'DISABLED'}
                          </span>
                        </td>
                        <td className="tech-actions">
                          <button
                            className="tech-view-btn"
                            onClick={() => setSelectedTechnician(technician)}
                          >
                            View
                          </button>

                          {!hasLogin ? (
                            <button
                              className="tech-primary-btn tech-btn-sm"
                              onClick={() => openCreateLogin(technician)}
                            >
                              Create Login
                            </button>
                          ) : (
                            <button
                              className={
                                isEnabled ? 'tech-deactivate-btn' : 'tech-activate-btn'
                              }
                              disabled={updatingId === technician.id}
                              onClick={() => handleToggleAccountStatus(technician)}
                            >
                              {isEnabled ? 'Deactivate' : 'Activate'}
                            </button>
                          )}

                          <button
                            className="tech-edit-btn"
                            onClick={() => handleEdit(technician)}
                          >
                            Edit
                          </button>

                          <button
                            className="tech-delete-btn"
                            onClick={() => handleDelete(technician.id)}
                          >
                            Delete
                          </button>
                        </td>
                      </tr>
                    );
                  })
                ) : (
                  <tr>
                    <td colSpan="7" className="tech-empty">
                      {technicians.length === 0
                        ? 'No technicians registered yet.'
                        : 'No matching technicians found.'}
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          )}
        </div>
      </section>

      {/* View Details Modal */}
      {selectedTechnician && (
        <div
          className="tech-modal-overlay"
          onClick={() => setSelectedTechnician(null)}
        >
          <div className="tech-modal" onClick={(e) => e.stopPropagation()}>
            <div className="tech-modal-header">
              <div>
                <h2>{selectedTechnician.name}</h2>
                <p className="tech-subtext">
                  {selectedTechnician.roleTitle || selectedTechnician.specialization} • #{selectedTechnician.id}
                </p>
              </div>
              <button
                className="tech-close-btn"
                onClick={() => setSelectedTechnician(null)}
              >
                ×
              </button>
            </div>

            <div className="tech-detail-grid">
              <div className="tech-detail-item">
                <label>Specialization</label>
                <span className="tech-spec-pill">{selectedTechnician.specialization}</span>
              </div>
              <div className="tech-detail-item">
                <label>Availability</label>
                <span
                  className={`tech-availability ${(selectedTechnician.availability || '').toLowerCase()}`}
                >
                  {selectedTechnician.availability}
                </span>
              </div>
              <div className="tech-detail-item">
                <label>Experience</label>
                <p>{selectedTechnician.experienceYears ?? 0} year(s)</p>
              </div>
              <div className="tech-detail-item">
                <label>Account Status</label>
                <span
                  className={`tech-availability ${
                    !selectedTechnician.userId
                      ? 'unavailable'
                      : selectedTechnician.accountEnabled
                      ? 'available'
                      : 'busy'
                  }`}
                >
                  {!selectedTechnician.userId
                    ? 'NO LOGIN'
                    : selectedTechnician.accountEnabled
                    ? 'ACTIVE'
                    : 'DISABLED'}
                </span>
              </div>
              <div className="tech-detail-item tech-detail-full">
                <label>Email</label>
                <p>{selectedTechnician.email}</p>
              </div>
              <div className="tech-detail-item tech-detail-full">
                <label>Phone</label>
                <p>{selectedTechnician.phone}</p>
              </div>
              <div className="tech-detail-item tech-detail-full">
                <label>Skills / Service Description</label>
                <p>{selectedTechnician.skills || 'No service description provided.'}</p>
              </div>
              <div className="tech-detail-item tech-detail-full">
                <label>Joined</label>
                <p>{formatDate(selectedTechnician.createdAt)}</p>
              </div>
            </div>

            <div className="tech-form-actions">
              <button
                type="button"
                className="tech-cancel-btn"
                onClick={() => setSelectedTechnician(null)}
              >
                Close
              </button>
              <button
                type="button"
                className="tech-primary-btn"
                onClick={() => handleEdit(selectedTechnician)}
              >
                Edit Profile
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Add / Edit Technician Modal */}
      {showForm && (
        <div className="tech-modal-overlay" onClick={closeForm}>
          <div className="tech-modal" onClick={(e) => e.stopPropagation()}>
            <div className="tech-modal-header">
              <h2>{editingId ? 'Edit Technician' : 'Add Technician'}</h2>
              <button className="tech-close-btn" onClick={closeForm}>
                ×
              </button>
            </div>

            <form onSubmit={handleSubmit}>
              <label>Technician Name</label>
              <input
                type="text"
                name="name"
                value={formData.name}
                onChange={handleChange}
                placeholder="Enter full name"
                required
              />

              <label>Role Title</label>
              <input
                type="text"
                name="roleTitle"
                value={formData.roleTitle}
                onChange={handleChange}
                placeholder="e.g. Electrician, Network Technician, CCTV Technician"
              />

              <label>Email Address</label>
              <input
                type="email"
                name="email"
                value={formData.email}
                onChange={handleChange}
                placeholder="Enter unique email address"
                required
              />

              <label>Phone Number</label>
              <input
                type="tel"
                name="phone"
                value={formData.phone}
                onChange={handleChange}
                placeholder="Enter phone number"
                required
              />

              <label>Specialization</label>
              <select
                name="specialization"
                value={formData.specialization}
                onChange={handleChange}
                required
              >
                <option value="">Select specialization</option>
                {SPECIALIZATIONS.map((spec) => (
                  <option key={spec} value={spec}>
                    {spec}
                  </option>
                ))}
              </select>

              <label>Skills / Service Description</label>
              <textarea
                name="skills"
                value={formData.skills}
                onChange={handleChange}
                placeholder="Describe key repairs, systems, and services handled..."
                rows={3}
                maxLength={500}
              />

              <label>Experience (years)</label>
              <input
                type="number"
                name="experienceYears"
                min="0"
                max="60"
                value={formData.experienceYears}
                onChange={handleChange}
              />

              <label>Availability</label>
              <select
                name="availability"
                value={formData.availability}
                onChange={handleChange}
              >
                {AVAILABILITY_OPTIONS.map((opt) => (
                  <option key={opt} value={opt}>
                    {opt}
                  </option>
                ))}
              </select>

              {!editingId && (
                <>
                  <label>Initial Login Password</label>
                  <input
                    type="password"
                    name="initialPassword"
                    value={formData.initialPassword}
                    onChange={handleChange}
                    placeholder="At least 8 characters"
                    minLength={8}
                    maxLength={72}
                    autoComplete="new-password"
                    required
                  />
                  <small className="tech-form-hint">
                    Creates a linked TECHNICIAN login account (password is BCrypt hashed).
                  </small>
                </>
              )}

              <div className="tech-form-actions">
                <button
                  type="button"
                  className="tech-cancel-btn"
                  onClick={closeForm}
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="tech-primary-btn"
                  disabled={submitting}
                >
                  {submitting
                    ? 'Saving...'
                    : editingId
                    ? 'Update Technician'
                    : 'Add Technician'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Create Login Modal for Existing Technician */}
      {loginTarget && (
        <div className="tech-modal-overlay" onClick={() => setLoginTarget(null)}>
          <div className="tech-modal" onClick={(e) => e.stopPropagation()}>
            <div className="tech-modal-header">
              <h2>Create Technician Login</h2>
              <button
                className="tech-close-btn"
                onClick={() => setLoginTarget(null)}
              >
                ×
              </button>
            </div>
            <form onSubmit={handleCreateLogin}>
              <label>Technician</label>
              <input type="text" value={loginTarget.name} readOnly disabled />

              <label>Login Email</label>
              <input type="email" value={loginTarget.email} readOnly disabled />

              <label>Initial Password</label>
              <input
                type="password"
                value={loginPassword}
                onChange={(e) => setLoginPassword(e.target.value)}
                placeholder="At least 8 characters"
                minLength={8}
                maxLength={72}
                autoComplete="new-password"
                required
              />
              <small className="tech-form-hint">
                Assigns the TECHNICIAN role automatically (BCrypt hashed).
              </small>

              <div className="tech-form-actions">
                <button
                  type="button"
                  className="tech-cancel-btn"
                  onClick={() => setLoginTarget(null)}
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="tech-primary-btn"
                  disabled={creatingLogin}
                >
                  {creatingLogin ? 'Creating...' : 'Create Login'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}

export default Technicians;
