import { useState, useEffect } from 'react';
import '../Technicians.css';
import './Auth.css';
import { usersApi } from '../api/usersApi';
import { useAuth } from '../context/AuthContext';

export default function UsersPage() {
  const { user: currentUser } = useAuth();
  const [users, setUsers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [showForm, setShowForm] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const [searchTerm, setSearchTerm] = useState('');

  const [formData, setFormData] = useState({
    fullName: '',
    email: '',
    phone: '',
    password: '',
    role: 'TECHNICIAN',
    enabled: true
  });

  const fetchUsers = async () => {
    try {
      setLoading(true);
      const data = await usersApi.getAll();
      setUsers(data);
      setError('');
    } catch (err) {
      setError(err.message || 'Unable to load users.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    let active = true;

    const load = async () => {
      try {
        const data = await usersApi.getAll();
        if (active) {
          setUsers(data);
          setError('');
        }
      } catch (err) {
        if (active) {
          setError(err.message || 'Unable to load users.');
        }
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    };

    load();
    return () => {
      active = false;
    };
  }, []);

  const handleChange = (e) => {
    const value = e.target.type === 'checkbox' ? e.target.checked : e.target.value;
    setFormData({ ...formData, [e.target.name]: value });
  };

  const handleCreate = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    setMessage('');
    setError('');

    try {
      await usersApi.create(formData);
      setMessage('User account created successfully!');
      setShowForm(false);
      setFormData({
        fullName: '',
        email: '',
        phone: '',
        password: '',
        role: 'TECHNICIAN',
        enabled: true
      });
      await fetchUsers();
    } catch (err) {
      setError(err.message || 'Unable to create user.');
    } finally {
      setSubmitting(false);
    }
  };

  const toggleEnabled = async (targetUser) => {
    setMessage('');
    setError('');
    try {
      await usersApi.update(targetUser.id, { enabled: !targetUser.enabled });
      setMessage(
        `${targetUser.fullName} has been ${targetUser.enabled ? 'disabled' : 'enabled'}.`
      );
      await fetchUsers();
    } catch (err) {
      setError(err.message || 'Unable to update user status.');
    }
  };

  const changeRole = async (targetUser, newRole) => {
    setMessage('');
    setError('');
    try {
      await usersApi.update(targetUser.id, { role: newRole });
      setMessage(`Updated ${targetUser.fullName}'s role to ${newRole}.`);
      await fetchUsers();
    } catch (err) {
      setError(err.message || 'Unable to update user role.');
    }
  };

  const filteredUsers = users.filter((u) => {
    const q = searchTerm.toLowerCase().trim();
    return (
      !q ||
      (u.fullName || '').toLowerCase().includes(q) ||
      (u.email || '').toLowerCase().includes(q) ||
      (u.role || '').toLowerCase().includes(q)
    );
  });

  return (
    <div className="technicians-page">
      <div className="technicians-header">
        <div>
          <h1>User Management</h1>
          <p>Manage platform accounts, roles, and access status.</p>
        </div>
        <button className="tech-primary-btn" onClick={() => setShowForm(true)}>
          + Add User
        </button>
      </div>

      {message && <div className="tech-success-message">{message}</div>}
      {error && <div className="tech-error-message">{error}</div>}

      <div className="tech-stats-grid">
        <div className="tech-stat-card">
          <p>Total Users</p>
          <h2>{users.length}</h2>
        </div>
        <div className="tech-stat-card">
          <p>Technicians</p>
          <h2>{users.filter((u) => u.role === 'TECHNICIAN').length}</h2>
        </div>
        <div className="tech-stat-card">
          <p>Active Accounts</p>
          <h2>{users.filter((u) => u.enabled).length}</h2>
        </div>
      </div>

      <section className="tech-table-section">
        <div className="tech-section-header">
          <h2>Registered Users</h2>
          <p>Technician accounts matching an existing technician email link automatically.</p>
        </div>

        <input
          type="text"
          className="tech-search"
          placeholder="Search by name, email, or role..."
          value={searchTerm}
          onChange={(e) => setSearchTerm(e.target.value)}
        />

        <div className="tech-table-container">
          {loading ? (
            <p className="tech-empty">Loading users...</p>
          ) : (
            <table className="tech-table">
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Name</th>
                  <th>Email</th>
                  <th>Phone</th>
                  <th>Role</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {filteredUsers.map((u) => {
                  const isSelf = u.email === currentUser?.email;
                  return (
                    <tr key={u.id}>
                      <td>#{u.id}</td>
                      <td>
                        <strong>{u.fullName}</strong>
                        {isSelf && <small style={{ color: '#647187', marginLeft: 6 }}>(You)</small>}
                      </td>
                      <td>{u.email}</td>
                      <td>{u.phone || '—'}</td>
                      <td>
                        <select
                          value={u.role}
                          disabled={isSelf}
                          onChange={(e) => changeRole(u, e.target.value)}
                          style={{ padding: '6px 8px', borderRadius: 6, border: '1px solid #dce2eb' }}
                        >
                          <option value="ADMIN">ADMIN</option>
                          <option value="TECHNICIAN">TECHNICIAN</option>
                          <option value="USER">USER</option>
                        </select>
                      </td>
                      <td>
                        <span className={`tech-availability ${u.enabled ? 'available' : 'busy'}`}>
                          {u.enabled ? 'ACTIVE' : 'DISABLED'}
                        </span>
                      </td>
                      <td className="tech-actions">
                        <button
                          className={u.enabled ? 'tech-delete-btn' : 'tech-edit-btn'}
                          disabled={isSelf}
                          onClick={() => toggleEnabled(u)}
                        >
                          {u.enabled ? 'Disable' : 'Enable'}
                        </button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          )}
        </div>
      </section>

      {showForm && (
        <div className="tech-modal-overlay" onClick={() => setShowForm(false)}>
          <div className="tech-modal" onClick={(e) => e.stopPropagation()}>
            <div className="tech-modal-header">
              <h2>Add User Account</h2>
              <button className="tech-close-btn" onClick={() => setShowForm(false)}>
                ×
              </button>
            </div>
            <form onSubmit={handleCreate}>
              <label>Full Name</label>
              <input
                type="text"
                name="fullName"
                value={formData.fullName}
                onChange={handleChange}
                placeholder="Enter full name"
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
                placeholder="Optional phone number"
              />

              <label>Temporary Password</label>
              <input
                type="password"
                name="password"
                value={formData.password}
                onChange={handleChange}
                placeholder="At least 8 characters"
                minLength={8}
                required
              />

              <label>Role</label>
              <select name="role" value={formData.role} onChange={handleChange}>
                <option value="TECHNICIAN">TECHNICIAN</option>
                <option value="USER">USER</option>
                <option value="ADMIN">ADMIN</option>
              </select>

              <div className="tech-form-actions">
                <button
                  type="button"
                  className="tech-cancel-btn"
                  onClick={() => setShowForm(false)}
                >
                  Cancel
                </button>
                <button type="submit" className="tech-primary-btn" disabled={submitting}>
                  {submitting ? 'Creating...' : 'Create User'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
