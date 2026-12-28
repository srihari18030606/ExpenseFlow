
import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
  ArrowLeft,
  RefreshCw,
  Search,
  ClipboardList
} from "lucide-react";
import api from "../../services/api";

function AuditLogs() {
  const navigate = useNavigate();

  const [logs, setLogs] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [search, setSearch] = useState("");
  const [selectedAction, setSelectedAction] = useState("ALL");

  // Load audit logs
  const loadLogs = async () => {
    try {
      setLoading(true);
      setError("");

      const response = await api.get("/audit-logs");
      setLogs(response.data);
    } catch (err) {
      setError(
        err.response?.data?.message ||
        "Unable to load audit logs. Please check your access."
      );
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadLogs();
  }, []);

  // Get available actions
  const actions = [
    "ALL",
    ...new Set(logs.map((log) => log.action))
  ];

  // Filter audit logs
  const filteredLogs = logs.filter((log) => {
    const matchesAction =
      selectedAction === "ALL" ||
      log.action === selectedAction;

    const searchText = search.toLowerCase().trim();

    const matchesSearch =
      String(log.auditId).includes(searchText) ||
      String(log.userName || "").toLowerCase().includes(searchText) ||
      String(log.entityId || "").includes(searchText) ||
      log.action.toLowerCase().includes(searchText);

    return matchesAction && matchesSearch;
  });

  // Format date and time
  const formatDate = (date) => {
    return new Date(date).toLocaleString("en-IN");
  };

  return (
    <div className="form-page">

      {/* Page Header */}
      <div className="form-header">
        <div>
          <button
            className="back-button"
            onClick={() => navigate(-1)}
          >
            <ArrowLeft size={18} />
            Back
          </button>

          <h1>Audit Logs</h1>
          <p>
            Track and monitor all activities performed in ExpenseFlow.
          </p>
        </div>
      </div>

      {/* Activity History */}
      <div className="detail-card">

        <div className="detail-title">
          <div>
            <h2>
              <ClipboardList size={22} />
              Activity History
            </h2>
            <p>Total records: {logs.length}</p>
          </div>

          <button
            className="view-button"
            onClick={loadLogs}
            disabled={loading}
            title="Refresh audit logs"
          >
            <RefreshCw size={18} />
          </button>
        </div>

        {/* Search and Action Filters */}
        <div className="audit-filters">

          <div className="audit-search">
            <Search size={18} />

            <input
              type="text"
              placeholder="Search user, action or expense ID..."
              value={search}
              onChange={(e) => setSearch(e.target.value)}
            />
          </div>

          <select
            value={selectedAction}
            onChange={(e) => setSelectedAction(e.target.value)}
          >
            {actions.map((action) => (
              <option key={action} value={action}>
                {action === "ALL" ? "All Actions" : action}
              </option>
            ))}
          </select>

        </div>

        {/* Loading */}
        {loading && (
          <p className="message">Loading audit logs...</p>
        )}

        {/* Error */}
        {error && (
          <div className="form-error">{error}</div>
        )}

        {/* No Results */}
        {!loading && !error && filteredLogs.length === 0 && (
          <p className="message">
            No audit activities found.
          </p>
        )}

        {/* Audit Logs Table */}
        {!loading && !error && filteredLogs.length > 0 && (
          <div className="audit-table-wrapper">

            <table className="audit-table">
              <thead>
                <tr>
                  <th>Audit ID</th>
                  <th>User</th>
                  <th>Action</th>
                  <th>Expense ID</th>
                  <th>Date & Time</th>
                  <th>Details</th>
                </tr>
              </thead>

              <tbody>
                {filteredLogs.map((log) => (
                  <tr key={log.auditId}>
                    <td>#{log.auditId}</td>

                    <td>{log.userName || "System"}</td>

                    <td>
                      <span className="audit-action">
                        {log.action.replaceAll("_", " ")}
                      </span>
                    </td>

                    <td>{log.entityId ?? "-"}</td>

                    <td>{formatDate(log.createdAt)}</td>

                    <td>
                      <details>
                        <summary>View</summary>
                        <pre>
                          {JSON.stringify(log.details, null, 2)}
                        </pre>
                      </details>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>

          </div>
        )}

      </div>
    </div>
  );
}

export default AuditLogs;
