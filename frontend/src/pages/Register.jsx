
import { useState } from "react";
import { useNavigate } from "react-router-dom";
import {
  Wallet,
  User,
  Mail,
  Lock,
  ArrowRight,
  ArrowLeft,
  Eye,
  EyeOff
} from "lucide-react";
import api from "../services/api";

function Register() {
  const navigate = useNavigate();

  const [form, setForm] = useState({
    fullName: "",
    email: "",
    password: "",
    confirmPassword: ""
  });

  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [loading, setLoading] = useState(false);

  const [showPassword, setShowPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);

  const handleChange = (e) => {
    setForm({
      ...form,
      [e.target.name]: e.target.value
    });
  };

  const handleRegister = async (e) => {
    e.preventDefault();
    setError("");
    setSuccess("");

    if (form.password !== form.confirmPassword) {
      setError("Passwords do not match.");
      return;
    }

    if (form.password.length < 8) {
      setError("Password must contain at least 8 characters.");
      return;
    }

    try {
      setLoading(true);

      const response = await api.post("/auth/register", {
        fullName: form.fullName.trim(),
        email: form.email.trim(),
        password: form.password
      });

      setSuccess(
        response.data?.message || "Registration successful!"
      );

      setTimeout(() => navigate("/"), 1500);

    } catch (err) {
      setError(
        err.response?.data?.message ||
        err.response?.data?.error ||
        "Registration failed. Please try again."
      );
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="login-page">
      <div className="login-card">

        {/* Back to Login */}
        <button
          type="button"
          className="back-button"
          onClick={() => navigate("/")}
        >
          <ArrowLeft size={17} />
          Back to Login
        </button>

        {/* Brand */}
        <div className="brand">
          <div className="brand-icon">
            <Wallet size={28} />
          </div>
          <h1>ExpenseFlow</h1>
          <p>Smart Expense Management</p>
        </div>

        {/* Registration Heading */}
        <div className="login-heading">
          <h2>Create Account</h2>
          <p>Register as a new employee.</p>
        </div>

        <form onSubmit={handleRegister}>

          {/* Full Name */}
          <label>Full Name</label>
          <div className="input-box">
            <User size={19} />
            <input
              type="text"
              name="fullName"
              placeholder="Enter your full name"
              value={form.fullName}
              onChange={handleChange}
              required
            />
          </div>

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
              placeholder="Create a password"
              value={form.password}
              onChange={handleChange}
              required
              minLength={8}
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

          {/* Confirm Password */}
          <label>Confirm Password</label>
          <div className="input-box password-field">
            <Lock size={19} />

            <input
              type={showConfirmPassword ? "text" : "password"}
              name="confirmPassword"
              placeholder="Confirm your password"
              value={form.confirmPassword}
              onChange={handleChange}
              required
            />

            <button
              type="button"
              className="password-toggle"
              onClick={() =>
                setShowConfirmPassword((prev) => !prev)
              }
              aria-label={
                showConfirmPassword
                  ? "Hide confirm password"
                  : "Show confirm password"
              }
              title={
                showConfirmPassword
                  ? "Hide confirm password"
                  : "Show confirm password"
              }
            >
              {showConfirmPassword
                ? <EyeOff size={19} />
                : <Eye size={19} />
              }
            </button>
          </div>

          {/* Error */}
          {error && (
            <div className="error-message">{error}</div>
          )}

          {/* Success */}
          {success && (
            <div className="form-success">{success}</div>
          )}

          {/* Submit */}
          <button type="submit" disabled={loading}>
            {loading ? "Creating Account..." : "Create Account"}
            {!loading && <ArrowRight size={19} />}
          </button>

        </form>

        {/* Footer */}
        <div className="login-footer">
          Secure Employee Registration
        </div>

      </div>
    </div>
  );
}

export default Register;
