export function getDashboardPath(role) {
  switch ((role || '').toUpperCase()) {
    case 'ADMIN':
      return '/admin/dashboard';
    case 'TECHNICIAN':
      return '/technician/dashboard';
    case 'USER':
      return '/user/dashboard';
    default:
      return '/login';
  }
}
