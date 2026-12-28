
import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
  Wallet,
  LayoutDashboard,
  Clock,
  LogOut,
  RefreshCw,
  Eye,
  ClipboardList
} from "lucide-react";
import api from "../../services/api";

function FinanceDashboard() {
  const navigate = useNavigate();

  const [expenses, setExpenses] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [searchTerm, setSearchTerm] = useState("");
  const [currentPage, setCurrentPage] = useState(1);

  const itemsPerPage = 5;

  // Load pending finance expenses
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

  // Search finance expenses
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

        <p className="sidebar-label">FINANCE MENU</p>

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

      {/* Main Content */}
      <main className="dashboard-main">

        <header className="dashboard-header">
          <div>
            <h1>Finance Dashboard</h1>
            <p>Verify expenses and manage employee reimbursements.</p>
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

        {/* Summary Cards */}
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

        {/* Finance Expenses */}
        <section className="expense-section" id="expenses-section">

          <div className="section-heading">
            <div>
              <h2>Expenses Awaiting Finance Review</h2>
              <p>
                Manager-approved expenses waiting for finance verification.
              </p>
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

          {/* Error */}
          {error && (
            <div className="form-error">{error}</div>
          )}

          {/* No Pending Expenses */}
          {!loading && !error && expenses.length === 0 && (
            <p className="message">
              No expenses awaiting finance verification.
            </p>
          )}

          {/* No Search Results */}
          {!loading &&
            !error &&
            expenses.length > 0 &&
            filteredExpenses.length === 0 && (
              <p className="message">
                No expenses match your search.
              </p>
            )}

          {/* Expense Table and Pagination */}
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
                        <th>Action</th>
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
    </div>
  );
}

export default FinanceDashboard;