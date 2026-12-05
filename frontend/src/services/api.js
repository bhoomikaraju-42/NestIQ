// Central place for the backend base URL.
// Default: the relative path "/api". In development Vite proxies it to
// http://localhost:8080 (vite.config.js); in production nginx / a Vercel
// rewrite (vercel.json) forwards it to the backend.
// If frontend and backend live on different domains WITHOUT such a proxy, set
// VITE_API_URL (e.g. https://my-backend.onrender.com/api) at build time.
const configured = import.meta.env.VITE_API_URL;
export const API_BASE = (configured ? configured : "/api").replace(/\/+$/, "");

/**
 * Thin wrapper around fetch() that:
 *  - always sends JSON
 *  - attaches the JWT (if present) as a Bearer token
 *  - throws a readable Error with the backend's message on failure
 */
export async function apiRequest(path, { method = "GET", body, auth = false } = {}) {
    const headers = { "Content-Type": "application/json" };

    if (auth) {
        const token = localStorage.getItem("token");
        if (token) headers["Authorization"] = `Bearer ${token}`;
    }

    let response;
    try {
        response = await fetch(`${API_BASE}${path}`, {
            method,
            headers,
            body: body !== undefined ? JSON.stringify(body) : undefined,
        });
    } catch (networkError) {
        throw new Error(
            "Could not reach the server. Please check that the backend is running and try again."
        );
    }

    // No content
    if (response.status === 204) return null;

    let data = null;
    const text = await response.text();
    if (text) {
        try {
            data = JSON.parse(text);
        } catch {
            data = text;
        }
    }

    // Expired / invalid token on a protected call: drop the stale session and let
    // the app send the user to the login page (see SessionWatcher in App.jsx).
    // Login/register calls (auth=false) are excluded so a wrong password is not
    // mistaken for an expired session.
    if (response.status === 401 && auth && localStorage.getItem("token")) {
        localStorage.removeItem("token");
        localStorage.removeItem("refreshToken");
        localStorage.removeItem("user");
        window.dispatchEvent(new Event("auth:expired"));
        throw new Error("Your session has expired. Please sign in again.");
    }

    if (!response.ok) {
        const message =
            (data && (data.message || data.error)) ||
            (typeof data === "string" && data) ||
            `Request failed (${response.status})`;
        throw new Error(message);
    }

    return data;
}
