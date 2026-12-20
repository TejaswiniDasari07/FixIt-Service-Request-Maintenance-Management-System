
import { useState, useEffect } from 'react';
import './Technicians.css';
import { techniciansApi } from './api/techniciansApi';

function Technicians() {
  const [technicians, setTechnicians] = useState([]);
  const [loading, setLoading] = useState(true);

  const [showForm, setShowForm] = useState(false);
  const [editingId, setEditingId] = useState(null);

  const [searchTerm, setSearchTerm] = useState('');
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const [loginTarget, setLoginTarget] = useState(null);
  const [loginPassword, setLoginPassword] = useState('');
  const [creatingLogin, setCreatingLogin] = useState(false);

  const [formData, setFormData] = useState({
    name: '',
    email: '',
    phone: '',
    specialization: '',
    availability: 'AVAILABLE',
    initialPassword: ''
  });

  // Fetch technicians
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

  // Handle input changes
  const handleChange = (e) => {
    setFormData({
      ...formData,
      [e.target.name]: e.target.value
    });
  };

  // Open add form
  const openAddForm = () => {
    setEditingId(null);

    setFormData({
      name: '',
      email: '',
      phone: '',
      specialization: '',
      availability: 'AVAILABLE',
      initialPassword: ''
    });

    setShowForm(true);
    setMessage('');
    setError('');
  };

  // Close form
  const closeForm = () => {
    setShowForm(false);
    setEditingId(null);
  };

  // Open edit form
  const handleEdit = (technician) => {
    setEditingId(technician.id);

    setFormData({
      name: technician.name || '',
      email: technician.email || '',
      phone: technician.phone || '',
      specialization: technician.specialization || '',
      availability: technician.availability || 'AVAILABLE',
      initialPassword: ''
    });

    setShowForm(true);
    setMessage('');
    setError('');
  };

  // Add or update technician
  const handleSubmit = async (e) => {
    e.preventDefault();

    setSubmitting(true);
    setMessage('');
    setError('');

    try {
      const payload = {
        name: formData.name,
        email: formData.email,
        phone: formData.phone,
        specialization: formData.specialization,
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

  // Delete technician
  const handleDelete = async (id) => {
    const confirmed = window.confirm(
      'Are you sure you want to delete this technician?'
    );

    if (!confirmed) return;

    try {
      await techniciansApi.remove(id);

      setTechnicians((previous) =>
        previous.filter((technician) => technician.id !== id)
      );

      setMessage('Technician deleted successfully!');
      setError('');
    } catch (err) {
      setError(err.message || 'Unable to delete technician.');
    }
  };

  // Create login account for an existing technician without one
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

  // Search technicians
  const filteredTechnicians = technicians.filter((technician) => {
    const search = searchTerm.toLowerCase();

    return (
      (technician.name || '').toLowerCase().includes(search) ||
      (technician.email || '').toLowerCase().includes(search) ||
      (technician.specialization || '').toLowerCase().includes(search)
    );
  });

  const availableCount = technicians.filter(
    (t) => t.availability === 'AVAILABLE'
  ).length;

  const busyCount = technicians.filter(
    (t) => t.availability === 'BUSY'
  ).length;

  return (
    <div className="technicians-page">

      {/* Page Header */}
      <div className="technicians-header">
        <div>
          <h1>Technician Management</h1>
          <p>Manage your maintenance team and technician details.</p>
        </div>

        <button className="tech-primary-btn" onClick={openAddForm}>
          + Add Technician
        </button>
      </div>

      {/* Messages */}
      {message && (
        <div className="tech-success-message">{message}</div>
      )}

      {error && (
        <div className="tech-error-message">{error}</div>
      )}

      {/* Statistics */}
      <div className="tech-stats-grid">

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

      </div>

      {/* Technician List */}
      <section className="tech-table-section">

        <div className="tech-section-header">
          <div>
            <h2>Our Technicians</h2>
            <p>View and manage registered technicians.</p>
          </div>
        </div>

        {/* Search */}
        <input
          type="text"
          className="tech-search"
          placeholder="Search by name, email or specialization..."
          value={searchTerm}
          onChange={(e) => setSearchTerm(e.target.value)}
        />

        <div className="tech-table-container">

          {loading ? (
            <p className="tech-empty">Loading technicians...</p>
          ) : (

            <table className="tech-table">

              <thead>
                <tr>
                  <th>ID</th>
                  <th>Technician</th>
                  <th>Email</th>
                  <th>Phone</th>
                  <th>Specialization</th>
                  <th>Availability</th>
                  <th>Login Account</th>
                  <th>Actions</th>
                </tr>
              </thead>

              <tbody>

                {filteredTechnicians.length > 0 ? (

                  filteredTechnicians.map((technician) => (

                    <tr key={technician.id}>

                      <td>#{technician.id}</td>

                      <td>
                        <strong>{technician.name}</strong>
                      </td>

                      <td>{technician.email}</td>

                      <td>{technician.phone}</td>

                      <td>{technician.specialization}</td>

                      <td>
                        <span
                          className={`tech-availability ${
                            technician.availability?.toLowerCase()
                          }`}
                        >
                          {technician.availability}
                        </span>
                      </td>

                      <td>
                        <span
                          className={`tech-availability ${
                            technician.userId ? 'available' : 'busy'
                          }`}
                        >
                          {technician.userId ? 'ACTIVE' : 'NO LOGIN'}
                        </span>
                      </td>

                      <td className="tech-actions">

                        {!technician.userId && (
                          <button
                            className="tech-primary-btn"
                            style={{ padding: '7px 10px', fontSize: 11, marginRight: 5 }}
                            onClick={() => openCreateLogin(technician)}
                          >
                            Create Login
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

                  ))

                ) : (

                  <tr>
                    <td colSpan="8" className="tech-empty">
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

      {/* Add / Edit Technician Modal */}
      {showForm && (

        <div
          className="tech-modal-overlay"
          onClick={closeForm}
        >

          <div
            className="tech-modal"
            onClick={(e) => e.stopPropagation()}
          >

            <div className="tech-modal-header">

              <h2>
                {editingId ? 'Edit Technician' : 'Add Technician'}
              </h2>

              <button
                className="tech-close-btn"
                onClick={closeForm}
              >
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
                placeholder="Enter technician name"
                required
              />

              <label>Email Address</label>

              <input
                type="email"
                name="email"
                value={formData.email}
                onChange={handleChange}
                placeholder="Enter email address"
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
                <option value="Electrical">Electrical</option>
                <option value="Plumbing">Plumbing</option>
                <option value="Air Conditioning">Air Conditioning</option>
                <option value="Carpentry">Carpentry</option>
                <option value="General Maintenance">General Maintenance</option>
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
                  <small style={{ color: '#647187', marginTop: '-12px', marginBottom: '16px' }}>
                    Creates a linked TECHNICIAN login account (password is BCrypt hashed).
                  </small>
                </>
              )}

              <label>Availability</label>

              <input
                type="text"
                value={editingId ? formData.availability : 'AVAILABLE'}
                readOnly
                disabled
              />
              <small style={{ color: '#647187', marginTop: '-12px', marginBottom: '16px' }}>
                Availability is automatically calculated from active assigned requests.
              </small>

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
              <small style={{ color: '#647187', marginTop: '-12px', marginBottom: '16px' }}>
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
