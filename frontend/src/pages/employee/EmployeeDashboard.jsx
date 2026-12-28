
import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
  LayoutDashboard,
  Receipt,
  PlusCircle,
  Clock,
  CheckCircle,
  XCircle,
  LogOut,
  Wallet,
  RefreshCw,
  Eye
} from "lucide-react";
import api from "../../services/api";

function EmployeeDashboard() {
  const navigate = useNavigate();

  const [expenses, setExpenses] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [selectedFilter, setSelectedFilter] = useState("ALL");
  const [searchTerm, setSearchTerm] = useState("");
  const [currentPage, setCurrentPage] = useState(1);

  const itemsPerPage = 5;

  // Load employee expenses
  const loadExpenses = async () => {
    try {
      setLoading(true);
      setError("");

      const response = await api.get("/expenses/my");
      setExpenses(response.data);
    } catch (err) {
      setError(
        err.response?.data?.message || "Unable to load expenses."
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
    sessionStorage.removeItem("token");
    sessionStorage.removeItem("role");
    navigate("/");
  };

  // Summary calculations
  const totalAmount = expenses.reduce(
    (sum, expense) => sum + Number(expense.amount || 0),
    0
  );

  const pendingCount = expenses.filter((expense) =>
    ["SUBMITTED", "MANAGER_APPROVED", "FINANCE_VERIFIED"].includes(
      expense.status
    )
  ).length;

  const approvedCount = expenses.filter(
    (expense) => expense.status === "PAID"
  ).length;

  const rejectedCount = expenses.filter((expense) =>
    ["MANAGER_REJECTED", "FINANCE_REJECTED"].includes(expense.status)
  ).length;

  // Format status
  const formatStatus = (status) =>
    status?.replaceAll("_", " ") || "-";

  // Expense status and search filtering
  const filteredExpenses = expenses.filter((expense) => {
    const status = expense.status || "";

    let matchesFilter = true;

    if (selectedFilter === "APPROVED") {
      matchesFilter = [
        "MANAGER_APPROVED",
        "FINANCE_VERIFIED"
      ].includes(status);
    } else if (selectedFilter === "REJECTED") {
      matchesFilter = [
        "MANAGER_REJECTED",
        "FINANCE_REJECTED"
      ].includes(status);
    } else if (selectedFilter !== "ALL") {
      matchesFilter = status === selectedFilter;
    }

    const search = searchTerm.toLowerCase().trim();

    const searchableFields = [
      expense.expenseId,
      expense.categoryName,
      expense.merchantName,
      expense.status,
      expense.description
    ];

    const matchesSearch = searchableFields.some((field) =>
      String(field ?? "").toLowerCase().includes(search)
    );

    return matchesFilter && matchesSearch;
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

  // Reset pagination when search or filter changes
  useEffect(() => {
    setCurrentPage(1);
  }, [searchTerm, selectedFilter]);

  // Keep current page valid after refreshing expenses
  useEffect(() => {
    if (totalPages > 0 && currentPage > totalPages) {
      setCurrentPage(totalPages);
    }
  }, [totalPages, currentPage]);

  // Expense filters
  const filters = [
    { label: "All", value: "ALL" },
    { label: "Submitted", value: "SUBMITTED" },
    { label: "Approved", value: "APPROVED" },
    { label: "Rejected", value: "REJECTED" },
    { label: "Paid", value: "PAID" }
  ];

  return (
    <div className="dashboard-container">

      {/* Sidebar */}
      <aside className="sidebar">

        <div className="sidebar-brand">
          <Wallet size={27} />
          <h2>ExpenseFlow</h2>
        </div>

        <p className="sidebar-label">MENU</p>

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
            <Receipt size={19} />
            My Expenses
          </div>

          <div
            className="nav-item"
            onClick={() => navigate("/employee/submit")}
          >
            <PlusCircle size={19} />
            Submit Expense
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
            <h1>Employee Dashboard</h1>
            <p>Manage and track your expense reimbursements.</p>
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
            <div className="summary-icon blue">
              <Wallet />
            </div>
            <p>Total Expenses</p>
            <h2>₹{totalAmount.toLocaleString("en-IN")}</h2>
          </div>

          <div className="summary-card">
            <div className="summary-icon orange">
              <Clock />
            </div>
            <p>Pending Review</p>
            <h2>{pendingCount}</h2>
          </div>

          <div className="summary-card">
            <div className="summary-icon green">
              <CheckCircle />
            </div>
            <p>Paid Expenses</p>
            <h2>{approvedCount}</h2>
          </div>

          <div className="summary-card">
            <div className="summary-icon red">
              <XCircle />
            </div>
            <p>Rejected Expenses</p>
            <h2>{rejectedCount}</h2>
          </div>

        </section>

        {/* Expenses Table */}
        <section className="expense-section" id="expenses-section">

          <div className="section-heading">
            <div>
              <h2>Recent Expenses</h2>
              <p>View your submitted expense records.</p>
            </div>

            <button
              className="primary-button"
              onClick={() => navigate("/employee/submit")}
            >
              <PlusCircle size={18} />
              New Expense
            </button>
          </div>

          {/* Search */}
          <div className="expense-search">
            <input
              type="text"
              placeholder="Search by Expense ID, category, merchant, status or description..."
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
            />
          </div>

          {/* Status Filters */}
          <div className="expense-filters">
            {filters.map((filter) => (
              <button
                key={filter.value}
                className={
                  selectedFilter === filter.value
                    ? "filter-btn active"
                    : "filter-btn"
                }
                onClick={() => setSelectedFilter(filter.value)}
              >
                {filter.label}
              </button>
            ))}
          </div>

          {/* Loading */}
          {loading && (
            <p className="message">Loading expenses...</p>
          )}

          {/* Error */}
          {error && (
            <p className="error-message">{error}</p>
          )}

          {/* No Expenses */}
          {!loading && !error && expenses.length === 0 && (
            <p className="message">
              No expenses found. Submit your first expense!
            </p>
          )}

          {/* Filtered Expenses */}
          {!loading && !error && expenses.length > 0 && (
            <>
              {filteredExpenses.length === 0 ? (
                <p className="message">
                  No expenses found for this search or status.
                </p>
              ) : (
                <>
                  <div className="table-wrapper">
                    <table>
                      <thead>
                        <tr>
                          <th>Expense ID</th>
                          <th>Category</th>
                          <th>Merchant</th>
                          <th>Date</th>
                          <th>Amount</th>
                          <th>Status</th>
                          <th>Action</th>
                        </tr>
                      </thead>

                      <tbody>
                        {paginatedExpenses.map((expense) => (
                          <tr key={expense.expenseId}>
                            <td>#{expense.expenseId}</td>
                            <td>{expense.categoryName}</td>
                            <td>{expense.merchantName || "-"}</td>
                            <td>{expense.expenseDate}</td>
                            <td>
                              ₹{Number(expense.amount || 0).toLocaleString("en-IN")}
                            </td>
                            <td>
                              <span
                                className={`status ${(expense.status || "").toLowerCase()}`}
                              >
                                {formatStatus(expense.status)}
                              </span>
                            </td>
                            <td>
                              <button
                                className="view-btn"
                                onClick={() =>
                                  navigate(
                                    `/employee/expenses/${expense.expenseId}`
                                  )
                                }
                              >
                                <Eye size={16} />
                                View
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
            </>
          )}

        </section>

      </main>
    </div>
  );
}

export default EmployeeDashboard;