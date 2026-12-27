
import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
  Wallet, LayoutDashboard, Clock, CheckCircle,
  XCircle, LogOut, RefreshCw, Eye, Check, X,
  ClipboardList
} from "lucide-react";
import api from "../../services/api";

function ManagerDashboard() {
  const navigate = useNavigate();

  const [expenses, setExpenses] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [selectedExpense, setSelectedExpense] = useState(null);
  const [reason, setReason] = useState("");
  const [processing, setProcessing] = useState(false);
  const [message, setMessage] = useState("");

  const loadExpenses = async () => {
    try {
      setLoading(true);
      setError("");
      const response = await api.get("/manager/expenses/pending");
      setExpenses(response.data);
    } catch (err) {
      setError(
        err.response?.data?.message || "Unable to load pending expenses."
      );
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadExpenses();
  }, []);

  const handleApprove = async (expenseId) => {
    if (!window.confirm("Are you sure you want to approve this expense?")) {
      return;
    }

    try {
      setProcessing(true);
      await api.post(`/manager/expenses/${expenseId}/approve`, {
        comments: "Expense verified. Approved for finance review."
      });
      setMessage(`Expense #${expenseId} approved successfully.`);
      await loadExpenses();
    } catch (err) {
      setError(
        err.response?.data?.message || "Unable to approve expense."
      );
    } finally {
      setProcessing(false);
    }
  };

  const handleReject = async () => {
    if (!reason.trim()) {
      setError("Please provide a rejection reason.");
      return;
    }

    try {
      setProcessing(true);
      await api.post(
        `/manager/expenses/${selectedExpense.expenseId}/reject`,
        { reason }
      );

      setMessage(`Expense #${selectedExpense.expenseId} rejected.`);
      setSelectedExpense(null);
      setReason("");
      await loadExpenses();
    } catch (err) {
      setError(
        err.response?.data?.message || "Unable to reject expense."
      );
    } finally {
      setProcessing(false);
    }
  };

  const logout = () => {
    sessionStorage.clear();
    navigate("/");
  };

  const totalAmount = expenses.reduce(
    (sum, item) => sum + Number(item.amount || 0), 0
  );

  return (
    <div className="dashboard-container">

      <aside className="sidebar">
        <div className="sidebar-brand">
          <Wallet size={27} />
          <h2>ExpenseFlow</h2>
        </div>

        <p className="sidebar-label">MANAGER MENU</p>

        <nav>
  <div className="nav-item active">
    <LayoutDashboard size={19} />
    Dashboard
  </div>

  <div className="nav-item">
    <Clock size={19} />
    Pending Approvals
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
            <h1>Manager Dashboard</h1>
            <p>Review employee expenses and manage approvals.</p>
          </div>

          <button className="refresh-button" onClick={loadExpenses}>
            <RefreshCw size={17} /> Refresh
          </button>
        </header>

        {message && <div className="form-success">{message}</div>}
        {error && <div className="form-error">{error}</div>}

        <section className="summary-grid">

          <div className="summary-card">
            <div className="summary-icon orange">
              <Clock />
            </div>
            <p>Pending Approvals</p>
            <h2>{expenses.length}</h2>
          </div>

          <div className="summary-card">
            <div className="summary-icon blue">
              <Wallet />
            </div>
            <p>Pending Amount</p>
            <h2>₹{totalAmount.toLocaleString("en-IN")}</h2>
          </div>

        </section>

        <section className="expense-section">

          <div className="section-heading">
            <div>
              <h2>Expenses Awaiting Approval</h2>
              <p>Review the expenses submitted by your team.</p>
            </div>
          </div>

          {loading && <p className="message">Loading expenses...</p>}

          {!loading && expenses.length === 0 && (
            <p className="message">No pending expenses available.</p>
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
                    <th>Actions</th>
                  </tr>
                </thead>

                <tbody>
                  {expenses.map(expense => (
                    <tr key={expense.expenseId}>
                      <td>#{expense.expenseId}</td>
                      <td>{expense.categoryName}</td>
                      <td>₹{Number(expense.amount).toLocaleString("en-IN")}</td>
                      <td>{expense.expenseDate}</td>
                      <td>{expense.description}</td>
                      <td>
                        <div className="action-buttons">

                          <button
                            className="view-button"
                            title="View expense"
                            onClick={() =>
                              navigate(`/manager/expenses/${expense.expenseId}`)
                            }
                          >
                            <Eye size={16} />
                          </button>

                          <button
                            className="approve-button"
                            disabled={processing}
                            title="Approve"
                            onClick={() => handleApprove(expense.expenseId)}
                          >
                            <Check size={16} />
                          </button>

                          <button
                            className="reject-button"
                            disabled={processing}
                            title="Reject"
                            onClick={() => {
                              setSelectedExpense(expense);
                              setReason("");
                              setError("");
                            }}
                          >
                            <X size={16} />
                          </button>

                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

        </section>

      </main>

      {selectedExpense && (
        <div className="modal-overlay">
          <div className="reject-modal">
            <h2>Reject Expense #{selectedExpense.expenseId}</h2>
            <p>Please provide a reason for rejecting this expense.</p>

            <textarea
              rows="4"
              value={reason}
              onChange={e => setReason(e.target.value)}
              placeholder="Enter rejection reason..."
            />

            <div className="form-actions">
              <button
                className="cancel-button"
                onClick={() => setSelectedExpense(null)}
              >
                Cancel
              </button>

              <button
                className="reject-button"
                disabled={processing}
                onClick={handleReject}
              >
                {processing ? "Processing..." : "Confirm Rejection"}
              </button>
            </div>
          </div>
        </div>
      )}

    </div>
  );
}

export default ManagerDashboard;
