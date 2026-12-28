
import { useState } from "react";
import { useNavigate } from "react-router-dom";
import {
  Wallet,
  Mail,
  Lock,
  ArrowRight,
  Eye,
  EyeOff
} from "lucide-react";
import api from "../services/api";

function Login() {
  const navigate = useNavigate();

  const [form, setForm] = useState({
    email: "",
    password: "",
  });

  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);
  const [showPassword, setShowPassword] = useState(false);

  const handleChange = (e) => {
    setForm({
      ...form,
      [e.target.name]: e.target.value,
    });
  };

  const handleLogin = async (e) => {
    e.preventDefault();
    setError("");
    setLoading(true);

    try {
      const response = await api.post("/auth/login", form);
      const data = response.data;

      // Support common JWT response property names
      const token =
        data.token || data.accessToken || data.jwt;

      if (!token) {
        throw new Error("JWT token was not found in the login response.");
      }

      sessionStorage.setItem("token", token);

      // Use role from response, or decode it from the JWT
      let role = data.role || "";

      if (!role) {
        const payload = JSON.parse(
          atob(token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/"))
        );

        role =
          payload.role ||
          payload.roles?.[0] ||
          payload.authorities?.[0] ||
          "";
      }

      role = String(role).replace("ROLE_", "").toUpperCase();

      sessionStorage.setItem("role", role);

      if (role === "EMPLOYEE") {
        navigate("/employee");
      } else if (role === "MANAGER") {
        navigate("/manager");
      } else if (role === "FINANCE_ADMIN") {
        navigate("/finance");
      } else {
        setError("Your account role could not be identified.");
      }

    } catch (err) {
      setError(
        err.response?.data?.message ||
        err.response?.data?.error ||
        err.message ||
        "Login failed. Please check your credentials."
      );
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="login-page">
      <div className="login-card">

        {/* Brand */}
        <div className="brand">
          <div className="brand-icon">
            <Wallet size={28} />
          </div>
          <h1>ExpenseFlow</h1>
          <p>Smart Expense Management</p>
        </div>

        {/* Login Heading */}
        <div className="login-heading">
          <h2>Welcome back!</h2>
          <p>Sign in to continue to your account.</p>
        </div>

        <form onSubmit={handleLogin}>

          {/* Email */}
          <label>Email Address</label>
          <div className="input-box">
            <Mail size={19} />
            <input
              type="email"
              name="email"
              placeholder="Enter your email"
              value={form.email}
              onChange={handleChange}
              required
            />
          </div>

          {/* Password */}
          <label>Password</label>
          <div className="input-box password-field">
            <Lock size={19} />

            <input
              type={showPassword ? "text" : "password"}
              name="password"
              placeholder="Enter your password"
              value={form.password}
              onChange={handleChange}
              required
            />

            <button
              type="button"
              className="password-toggle"
              onClick={() => setShowPassword((prev) => !prev)}
              aria-label={showPassword ? "Hide password" : "Show password"}
              title={showPassword ? "Hide password" : "Show password"}
            >
              {showPassword ? <EyeOff size={19} /> : <Eye size={19} />}
            </button>
          </div>

          {/* Error */}
          {error && (
            <div className="error-message">{error}</div>
          )}

          {/* Submit */}
          <button type="submit" disabled={loading}>
            {loading ? "Signing in..." : "Sign In"}
            {!loading && <ArrowRight size={19} />}
          </button>

        </form>

        {/* Footer */}
        <div className="login-footer">
          <p>Secure Expense Management Platform</p>

          <p style={{ marginTop: "15px" }}>
            Don't have an account?{" "}
            <span
              onClick={() => navigate("/register")}
              style={{
                color: "#2563eb",
                fontWeight: "600",
                cursor: "pointer"
              }}
            >
              Register here
            </span>
          </p>
        </div>

      </div>
    </div>
  );
}

export default Login;
