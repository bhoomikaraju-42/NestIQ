import { Navigate, useLocation } from "react-router-dom";
import { isLoggedIn, getCurrentUser } from "../services/authService";

/**
 * Redirects to /login when not signed in.
 * Optional `roles` (e.g. ["ADMIN"]) also hides pages from other roles.
 *
 * NOTE: this only improves the UI. The real access control is enforced by the
 * backend (SecurityConfig + @PreAuthorize); never rely on this check for security.
 */
const ProtectedRoute = ({ children, roles }) => {
    const location = useLocation();

    if (!isLoggedIn()) {
        return <Navigate to="/login" state={{ from: location.pathname }} replace />;
    }

    if (roles && roles.length > 0) {
        const user = getCurrentUser();
        if (!user || !roles.includes(user.role)) {
            return <Navigate to="/" replace />;
        }
    }

    return children;
};

export default ProtectedRoute;
