
import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
  Wallet,
  LayoutDashboard,
  Clock,
  LogOut,
  RefreshCw,
  Eye,
  Check,
  X,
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
  const [searchTerm, setSearchTerm] = useState("");
  const [currentPage, setCurrentPage] = useState(1);

  const itemsPerPage = 5;

  // Load pending expenses
  const loadExpenses = async () => {
    try {
      setLoading(true);
      setError("");

      const response = await api.get("/manager/expenses/pending");
      setExpenses(response.data);
    } catch (err) {
      setError(
        err.response?.data?.message ||
        "Unable to load pending expenses."
      );
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadExpenses();
  }, []);

  // Approve expense
  const handleApprove = async (expenseId) => {
    if (!window.confirm("Are you sure you want to approve this expense?")) {
      return;
    }

    try {
      setProcessing(true);
      setError("");
      setMessage("");

      await api.post(`/manager/expenses/${expenseId}/approve`, {
        comments: "Expense verified. Approved for finance review."
      });

      setMessage(`Expense #${expenseId} approved successfully.`);
      await loadExpenses();

    } catch (err) {
      setError(
        err.response?.data?.message ||
        "Unable to approve expense."
      );
    } finally {
      setProcessing(false);
    }
  };

  // Reject expense
  const handleReject = async () => {
    if (!reason.trim()) {
      setError("Please provide a rejection reason.");
      return;
    }

    try {
      setProcessing(true);
      setError("");
      setMessage("");

      await api.post(
        `/manager/expenses/${selectedExpense.expenseId}/reject`,
        { reason: reason.trim() }
      );

      setMessage(
        `Expense #${selectedExpense.expenseId} rejected.`
      );

      setSelectedExpense(null);
      setReason("");

      await loadExpenses();

    } catch (err) {
      setError(
        err.response?.data?.message ||
        "Unable to reject expense."
      );
    } finally {
      setProcessing(false);
    }
  };

  // Logout
  const logout = () => {
    sessionStorage.clear();
    navigate("/");
  };

  // Summary calculations
  const totalAmount = expenses.reduce(
    (sum, item) => sum + Number(item.amount || 0),
    0
  );

  // Search pending expenses
  const filteredExpenses = expenses.filter((expense) => {
    const search = searchTerm.toLowerCase().trim();

    const searchableFields = [
      expense.expenseId,
      expense.employeeName,
      expense.categoryName,
      expense.merchantName,
      expense.description
    ];

    return searchableFields.some((field) =>
      String(field ?? "").toLowerCase().includes(search)
    );
  });

  // Pagination
  const totalPages = Math.ceil(
    filteredExpenses.length / itemsPerPage
  );

  const startIndex = (currentPage - 1) * itemsPerPage;

  const paginatedExpenses = filteredExpenses.slice(
    startIndex,
    startIndex + itemsPerPage
  );

  // Reset page when search changes
  useEffect(() => {
    setCurrentPage(1);
  }, [searchTerm]);

  // Keep current page valid after filtering or refreshing
  useEffect(() => {
    if (totalPages > 0 && currentPage > totalPages) {
      setCurrentPage(totalPages);
    }
  }, [totalPages, currentPage]);

  return (
    <div className="dashboard-container">

      {/* Sidebar */}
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

          <div
            className="nav-item"
            onClick={() =>
              document.getElementById("expenses-section")?.scrollIntoView({
                behavior: "smooth"
              })
            }
            style={{ cursor: "pointer" }}
          >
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

      {/* Main Content */}
      <main className="dashboard-main">

        <header className="dashboard-header">
          <div>
            <h1>Manager Dashboard</h1>
            <p>Review employee expenses and manage approvals.</p>
          </div>

          <button
            className="refresh-button"
            onClick={loadExpenses}
            disabled={loading}
          >
            <RefreshCw size={17} />
            Refresh
          </button>
        </header>

        {/* Success and Error Messages */}
        {message && (
          <div className="form-success">{message}</div>
        )}

        {error && (
          <div className="form-error">{error}</div>
        )}

        {/* Summary Cards */}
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

        {/* Pending Expenses */}
        <section className="expense-section" id="expenses-section">

          <div className="section-heading">
            <div>
              <h2>Expenses Awaiting Approval</h2>
              <p>Review the expenses submitted by your team.</p>
            </div>
          </div>

          {/* Search */}
          <div className="expense-search">
            <input
              type="text"
              placeholder="Search by Expense ID, employee, category, merchant or description..."
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
            />
          </div>

          {/* Loading */}
          {loading && (
            <p className="message">Loading expenses...</p>
          )}

          {/* Empty State */}
          {!loading && !error && expenses.length === 0 && (
            <p className="message">
              No pending expenses available.
            </p>
          )}

          {/* No Search Results */}
          {!loading &&
            !error &&
            expenses.length > 0 &&
            filteredExpenses.length === 0 && (
              <p className="message">
                No pending expenses match your search.
              </p>
            )}

          {/* Expense Table */}
          {!loading &&
            !error &&
            filteredExpenses.length > 0 && (
              <>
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
                      {paginatedExpenses.map((expense) => (
                        <tr key={expense.expenseId}>
                          <td>#{expense.expenseId}</td>
                          <td>{expense.categoryName || "-"}</td>
                          <td>
                            ₹{Number(expense.amount || 0).toLocaleString("en-IN")}
                          </td>
                          <td>{expense.expenseDate || "-"}</td>
                          <td>{expense.description || "-"}</td>

                          <td>
                            <div className="action-buttons">

                              <button
                                className="view-button"
                                title="View expense"
                                onClick={() =>
                                  navigate(
                                    `/manager/expenses/${expense.expenseId}`
                                  )
                                }
                              >
                                <Eye size={16} />
                              </button>

                              <button
                                className="approve-button"
                                disabled={processing}
                                title="Approve"
                                onClick={() =>
                                  handleApprove(expense.expenseId)
                                }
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
                                  setMessage("");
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

                {/* Pagination */}
                <div className="pagination-container">

                  <p className="pagination-info">
                    Showing {startIndex + 1}–
                    {Math.min(
                      startIndex + itemsPerPage,
                      filteredExpenses.length
                    )} of {filteredExpenses.length} expenses
                  </p>

                  <div className="pagination-buttons">
                    <button
                      className="pagination-btn"
                      disabled={currentPage === 1}
                      onClick={() =>
                        setCurrentPage((prev) => prev - 1)
                      }
                    >
                      Previous
                    </button>

                    <span className="page-number">
                      Page {currentPage} of {totalPages}
                    </span>

                    <button
                      className="pagination-btn"
                      disabled={currentPage === totalPages}
                      onClick={() =>
                        setCurrentPage((prev) => prev + 1)
                      }
                    >
                      Next
                    </button>
                  </div>

                </div>
              </>
            )}

        </section>

      </main>

      {/* Rejection Modal */}
      {selectedExpense && (
        <div className="modal-overlay">
          <div className="reject-modal">

            <h2>
              Reject Expense #{selectedExpense.expenseId}
            </h2>

            <p>
              Please provide a reason for rejecting this expense.
            </p>

            <textarea
              rows="4"
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              placeholder="Enter rejection reason..."
            />

            <div className="form-actions">
              <button
                className="cancel-button"
                disabled={processing}
                onClick={() => {
                  setSelectedExpense(null);
                  setReason("");
                  setError("");
                }}
              >
                Cancel
              </button>

              <button
                className="reject-button"
                disabled={processing || !reason.trim()}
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