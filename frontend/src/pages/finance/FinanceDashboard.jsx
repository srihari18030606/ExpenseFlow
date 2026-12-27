
import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
  Wallet, LayoutDashboard, Clock, CheckCircle,
  LogOut, RefreshCw, Eye, ClipboardList
} from "lucide-react";
import api from "../../services/api";

function FinanceDashboard() {
  const navigate = useNavigate();

  const [expenses, setExpenses] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const loadExpenses = async () => {
    try {
      setLoading(true);
      setError("");

      const response = await api.get("/finance/expenses/pending");
      setExpenses(response.data);
    } catch (err) {
      setError(
        err.response?.data?.message ||
        "Unable to load pending finance expenses."
      );
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadExpenses();
  }, []);

  const logout = () => {
    sessionStorage.clear();
    navigate("/");
  };

  const totalAmount = expenses.reduce(
    (sum, item) => sum + Number(item.amount || 0),
    0
  );

  return (
    <div className="dashboard-container">

      <aside className="sidebar">
        <div className="sidebar-brand">
          <Wallet size={27} />
          <h2>ExpenseFlow</h2>
        </div>

        <p className="sidebar-label">FINANCE MENU</p>

        <nav>
  <div className="nav-item active">
    <LayoutDashboard size={19} />
    Dashboard
  </div>

  <div className="nav-item">
    <Clock size={19} />
    Pending Verification
  </div>

  <div
    className="nav-item"
    onClick={() => navigate("/audit-logs")}
    style={{ cursor: "pointer" }}
  >
    <ClipboardList size={19} />
    Audit Logs
  </div>
</nav>

        <div className="sidebar-bottom">
          <div className="nav-item logout" onClick={logout}>
            <LogOut size={19} />
            Logout
          </div>
        </div>
      </aside>

      <main className="dashboard-main">

        <header className="dashboard-header">
          <div>
            <h1>Finance Dashboard</h1>
            <p>Verify expenses and manage employee reimbursements.</p>
          </div>

          <button className="refresh-button" onClick={loadExpenses}>
            <RefreshCw size={17} /> Refresh
          </button>
        </header>

        <section className="summary-grid">

          <div className="summary-card">
            <div className="summary-icon orange">
              <Clock />
            </div>
            <p>Pending Verification</p>
            <h2>{expenses.length}</h2>
          </div>

          <div className="summary-card">
            <div className="summary-icon blue">
              <Wallet />
            </div>
            <p>Total Pending Amount</p>
            <h2>₹{totalAmount.toLocaleString("en-IN")}</h2>
          </div>

        </section>

        <section className="expense-section">

          <div className="section-heading">
            <div>
              <h2>Expenses Awaiting Finance Review</h2>
              <p>Manager-approved expenses waiting for finance verification.</p>
            </div>
          </div>

          {loading && (
            <p className="message">Loading expenses...</p>
          )}

          {error && (
            <div className="form-error">{error}</div>
          )}

          {!loading && !error && expenses.length === 0 && (
            <p className="message">
              No expenses awaiting finance verification.
            </p>
          )}

          {!loading && expenses.length > 0 && (
            <div className="table-wrapper">
              <table>
                <thead>
                  <tr>
                    <th>Expense ID</th>
                    <th>Category</th>
                    <th>Amount</th>
                    <th>Date</th>
                    <th>Description</th>
                    <th>Action</th>
                  </tr>
                </thead>

                <tbody>
                  {expenses.map(expense => (
                    <tr key={expense.expenseId}>
                      <td>#{expense.expenseId}</td>
                      <td>{expense.categoryName}</td>
                      <td>
                        ₹{Number(expense.amount).toLocaleString("en-IN")}
                      </td>
                      <td>{expense.expenseDate}</td>
                      <td>{expense.description}</td>
                      <td>
                        <button
                          className="view-button"
                          title="Review expense"
                          onClick={() =>
                            navigate(
                              `/finance/expenses/${expense.expenseId}`
                            )
                          }
                        >
                          <Eye size={17} />
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

        </section>

      </main>
    </div>
  );
}

export default FinanceDashboard;
