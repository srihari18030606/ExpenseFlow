
import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { Wallet, Mail, Lock, ArrowRight } from "lucide-react";
import api from "../services/api";

function Login() {
  const navigate = useNavigate();

  const [form, setForm] = useState({
    email: "",
    password: "",
  });

  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);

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

        <div className="brand">
          <div className="brand-icon">
            <Wallet size={28} />
          </div>
          <h1>ExpenseFlow</h1>
          <p>Smart Expense Management</p>
        </div>

        <div className="login-heading">
          <h2>Welcome back!</h2>
          <p>Sign in to continue to your account.</p>
        </div>

        <form onSubmit={handleLogin}>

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

          <label>Password</label>
          <div className="input-box">
            <Lock size={19} />
            <input
              type="password"
              name="password"
              placeholder="Enter your password"
              value={form.password}
              onChange={handleChange}
              required
            />
          </div>

          {error && <div className="error-message">{error}</div>}

          <button type="submit" disabled={loading}>
            {loading ? "Signing in..." : "Sign In"}
            {!loading && <ArrowRight size={19} />}
          </button>

        </form>

        <div className="login-footer">
          Secure Expense Management Platform
        </div>

      </div>
    </div>
  );
}

export default Login;