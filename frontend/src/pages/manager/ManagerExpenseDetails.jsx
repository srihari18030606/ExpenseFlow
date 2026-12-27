
import { useEffect, useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import {
  ArrowLeft, Download, FileText, CheckCircle,
  XCircle, Clock
} from "lucide-react";
import api from "../../services/api";

function ManagerExpenseDetails() {
  const { expenseId } = useParams();
  const navigate = useNavigate();

  const [details, setDetails] = useState(null);
  const [history, setHistory] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [reason, setReason] = useState("");
  const [processing, setProcessing] = useState(false);
  const [message, setMessage] = useState("");

  useEffect(() => {
    const loadDetails = async () => {
      try {
        const [expenseResponse, historyResponse] = await Promise.all([
          api.get(`/manager/expenses/${expenseId}`),
          api.get(`/manager/expenses/${expenseId}/approvals`)
        ]);

        setDetails(expenseResponse.data);
        setHistory(historyResponse.data);
      } catch (err) {
        setError(
          err.response?.data?.message ||
          "Unable to load expense details."
        );
      } finally {
        setLoading(false);
      }
    };

    loadDetails();
  }, [expenseId]);

  const handleApprove = async () => {
    try {
      setProcessing(true);
      setError("");

      await api.post(`/manager/expenses/${expenseId}/approve`, {
        comments: "Expense verified. Approved for finance review."
      });

      setMessage("Expense approved successfully!");
      setTimeout(() => navigate("/manager"), 1000);
    } catch (err) {
      setError(
        err.response?.data?.message || "Approval failed."
      );
    } finally {
      setProcessing(false);
    }
  };

  const handleReject = async () => {
    if (!reason.trim()) {
      setError("Please enter a rejection reason.");
      return;
    }

    try {
      setProcessing(true);
      setError("");

      await api.post(`/manager/expenses/${expenseId}/reject`, {
        reason
      });

      setMessage("Expense rejected successfully!");
      setTimeout(() => navigate("/manager"), 1000);
    } catch (err) {
      setError(
        err.response?.data?.message || "Rejection failed."
      );
    } finally {
      setProcessing(false);
    }
  };

  const downloadReceipt = async (receipt) => {
    try {
      const response = await api.get(
        `/expenses/${expenseId}/receipts/${receipt.receiptId}/download`,
        { responseType: "blob" }
      );

      const url = window.URL.createObjectURL(response.data);
      const link = document.createElement("a");

      link.href = url;
      link.download = receipt.fileName;
      link.click();

      window.URL.revokeObjectURL(url);
    } catch {
      setError("Unable to download receipt.");
    }
  };

  if (loading) {
    return <p className="message">Loading expense details...</p>;
  }

  if (error && !details) {
    return <p className="form-error">{error}</p>;
  }

  if (!details) return null;

  const expense = details.expense;

  return (
    <div className="form-page">

      <div className="form-header">
        <button
          className="back-button"
          onClick={() => navigate("/manager")}
        >
          <ArrowLeft size={18} /> Back to Manager Dashboard
        </button>

        <h1>Expense Details</h1>
        <p>Review the expense information and supporting receipts.</p>
      </div>

      <div className="detail-card">

        <div className="detail-title">
          <div>
            <h2>Expense #{expense.expenseId}</h2>
            <p>Employee ID: {expense.employeeId}</p>
          </div>

          <span className={`status ${expense.status.toLowerCase()}`}>
            {expense.status.replaceAll("_", " ")}
          </span>
        </div>

        <div className="detail-grid">
          <div>
            <label>Category</label>
            <strong>{expense.categoryName}</strong>
          </div>

          <div>
            <label>Amount</label>
            <strong>₹{Number(expense.amount).toLocaleString("en-IN")}</strong>
          </div>

          <div>
            <label>Expense Date</label>
            <strong>{expense.expenseDate}</strong>
          </div>

          <div>
            <label>Merchant</label>
            <strong>{expense.merchantName || "-"}</strong>
          </div>

          <div>
            <label>Submission Version</label>
            <strong>{expense.submissionVersion}</strong>
          </div>

          <div>
            <label>Submitted At</label>
            <strong>
              {expense.submittedAt
                ? new Date(expense.submittedAt).toLocaleString()
                : "-"}
            </strong>
          </div>

          <div className="detail-full">
            <label>Description</label>
            <p>{expense.description}</p>
          </div>
        </div>

        <div className="receipt-section">
          <h3>Uploaded Receipts</h3>

          {details.receipts.length === 0 ? (
            <p className="message">No receipts uploaded for this expense.</p>
          ) : (
            details.receipts.map(receipt => (
              <div className="receipt-item" key={receipt.receiptId}>
                <FileText size={22} />

                <div>
                  <strong>{receipt.fileName}</strong>
                  <small>
                    {(receipt.fileSizeBytes / 1024).toFixed(1)} KB
                  </small>
                </div>

                <button
                  className="view-button"
                  onClick={() => downloadReceipt(receipt)}
                  title="Download receipt"
                >
                  <Download size={17} />
                </button>
              </div>
            ))
          )}
        </div>

        <div className="history-section">
          <h3>Approval History</h3>

          {history.length === 0 ? (
            <p className="message">No approval records yet.</p>
          ) : (
            history.map(item => (
              <div className="history-item" key={item.approvalId}>
                <Clock size={19} />

                <div>
                  <strong>
                    {item.stage} – {item.decision}
                  </strong>
                  <p>{item.reviewerName}</p>
                  <small>{item.comments || "No comments"}</small>
                </div>
              </div>
            ))
          )}
        </div>

        {expense.status === "SUBMITTED" && (
          <div className="manager-decision">
            <h3>Manager Decision</h3>

            <label>Rejection reason (required only for rejection)</label>

            <textarea
              rows="3"
              placeholder="Enter rejection reason..."
              value={reason}
              onChange={e => setReason(e.target.value)}
            />

            {error && <div className="form-error">{error}</div>}
            {message && <div className="form-success">{message}</div>}

            <div className="form-actions">
              <button
                className="reject-button"
                disabled={processing}
                onClick={handleReject}
              >
                <XCircle size={17} />
                Reject
              </button>

              <button
                className="primary-button"
                disabled={processing}
                onClick={handleApprove}
              >
                <CheckCircle size={17} />
                Approve
              </button>
            </div>
          </div>
        )}

        {message && <div className="form-success">{message}</div>}

      </div>
    </div>
  );
}

export default ManagerExpenseDetails;
