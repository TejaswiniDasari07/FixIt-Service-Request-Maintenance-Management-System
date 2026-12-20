import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { getDashboardPath } from '../utils/roleRoutes';
import './Auth.css';

export default function UnauthorizedPage() {
  const { user } = useAuth();
  const homePath = user ? getDashboardPath(user.role) : '/login';

  return (
    <div className="auth-page">
      <div className="auth-card" style={{ textAlign: 'center' }}>
        <div className="auth-brand" style={{ justifyContent: 'center' }}>
          <span>🔒</span> Access Denied
        </div>
        <h1>403 — Unauthorized</h1>
        <p className="auth-subtitle">
          Your account role does not have permission to view this page.
        </p>
        <Link to={homePath} className="auth-submit-btn" style={{ display: 'inline-block', textDecoration: 'none' }}>
          Return to Dashboard
        </Link>
      </div>
    </div>
  );
}
