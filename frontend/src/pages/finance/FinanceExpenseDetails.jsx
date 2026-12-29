
import { useCallback, useEffect, useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import {
  ArrowLeft,
  FileText,
  Download,
  Eye,
  CheckCircle,
  XCircle,
  Clock,
  CreditCard
} from "lucide-react";
import api from "../../services/api";

function FinanceExpenseDetails() {
  const { expenseId } = useParams();
  const navigate = useNavigate();

  const [details, setDetails] = useState(null);
  const [history, setHistory] = useState([]);
  const [reason, setReason] = useState("");
  const [paymentReference, setPaymentReference] = useState("");
  const [comments, setComments] = useState("");

  const [loading, setLoading] = useState(true);
  const [processing, setProcessing] = useState(false);
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");

  const loadDetails = useCallback(async (showLoader = false) => {
    try {
      if (showLoader) {
        setLoading(true);
      }

      setError("");

      const [expenseResponse, historyResponse] = await Promise.all([
        api.get(`/finance/expenses/${expenseId}`),
        api.get(`/finance/expenses/${expenseId}/history`)
      ]);

      setDetails(expenseResponse.data);

      setHistory(
        Array.isArray(historyResponse.data)
          ? historyResponse.data
          : []
      );
    } catch (err) {
      setError(
        err.response?.data?.message ||
        "Unable to load expense details."
      );
    } finally {
      if (showLoader) {
        setLoading(false);
      }
    }
  }, [expenseId]);

  useEffect(() => {
    loadDetails(true);
  }, [loadDetails]);

  const formatStatus = (status) => {
    if (!status) return "-";

    return status
      .replaceAll("_", " ")
      .toLowerCase()
      .replace(/\b\w/g, char => char.toUpperCase());
  };

  const formatAmount = (amount) => {
    const numericAmount = Number(amount);

    if (!Number.isFinite(numericAmount)) {
      return "₹-";
    }

    return `₹${numericAmount.toLocaleString("en-IN", {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2
    })}`;
  };

  const formatDate = (date) => {
    if (!date) return "-";

    const parsedDate = new Date(date);

    if (Number.isNaN(parsedDate.getTime())) {
      return date;
    }

    return parsedDate.toLocaleDateString("en-IN");
  };

  const formatDateTime = (date) => {
    if (!date) return "-";

    const parsedDate = new Date(date);

    if (Number.isNaN(parsedDate.getTime())) {
      return "-";
    }

    return parsedDate.toLocaleString("en-IN");
  };

  const handleVerify = async () => {
    if (processing) return;

    try {
      setProcessing(true);
      setError("");
      setMessage("");

      await api.post(`/finance/expenses/${expenseId}/verify`, {
        comments: comments.trim() ||
          "Expense verified by Finance Admin."
      });

      setMessage("Expense verified successfully!");

      await loadDetails();
    } catch (err) {
      setError(
        err.response?.data?.message ||
        "Verification failed."
      );
    } finally {
      setProcessing(false);
    }
  };

  const handleReject = async () => {
    if (processing) return;

    if (!reason.trim()) {
      setError("Please enter a rejection reason.");
      return;
    }

    try {
      setProcessing(true);
      setError("");
      setMessage("");

      await api.post(`/finance/expenses/${expenseId}/reject`, {
        reason: reason.trim()
      });

      setMessage("Expense rejected successfully!");

      await loadDetails();
    } catch (err) {
      setError(
        err.response?.data?.message ||
        "Rejection failed."
      );
    } finally {
      setProcessing(false);
    }
  };

  const handlePay = async () => {
    if (processing) return;

    if (!paymentReference.trim()) {
      setError("Please enter a payment reference.");
      return;
    }

    if (
      !window.confirm(
        "Confirm that this reimbursement has been paid?"
      )
    ) {
      return;
    }

    try {
      setProcessing(true);
      setError("");
      setMessage("");

      await api.post(`/finance/expenses/${expenseId}/pay`, {
        paymentReference: paymentReference.trim()
      });

      setMessage("Reimbursement marked as PAID successfully!");

      await loadDetails();
    } catch (err) {
      setError(
        err.response?.data?.message ||
        "Payment processing failed."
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
      link.download = receipt.fileName || "receipt";

      document.body.appendChild(link);
      link.click();
      link.remove();

      window.setTimeout(() => {
        window.URL.revokeObjectURL(url);
      }, 1000);
    } catch (err) {
      console.error("Receipt download failed:", err);
      setError("Unable to download receipt.");
    }
  };

  const previewReceipt = async (receipt) => {
    const previewWindow = window.open("", "_blank");

    if (!previewWindow) {
      setError("Please allow pop-ups to preview receipts.");
      return;
    }

    previewWindow.opener = null;
    previewWindow.document.title =
      receipt.fileName || "Receipt Preview";

    previewWindow.document.body.innerHTML =
      "<p style='font-family:Arial,sans-serif;padding:20px;'>Loading receipt preview...</p>";

    try {
      const response = await api.get(
        `/expenses/${expenseId}/receipts/${receipt.receiptId}/download`,
        { responseType: "blob" }
      );

      const blob = new Blob([response.data], {
        type:
          receipt.contentType ||
          response.data.type ||
          "application/octet-stream"
      });

      const url = window.URL.createObjectURL(blob);

      previewWindow.location.href = url;

      window.setTimeout(() => {
        window.URL.revokeObjectURL(url);
      }, 60000);
    } catch (err) {
      console.error("Receipt preview failed:", err);
      previewWindow.close();
      setError("Unable to preview receipt.");
    }
  };

  if (loading) {
    return (
      <div className="form-page">
        <p className="message">Loading expense details...</p>
      </div>
    );
  }

  if (!details || !details.expense) {
    return (
      <div className="form-page">
        <p className="form-error">
          {error || "Expense not found."}
        </p>

        <button
          className="back-button"
          onClick={() => navigate("/finance")}
        >
          <ArrowLeft size={18} />
          Back to Finance Dashboard
        </button>
      </div>
    );
  }

  const expense = details.expense;

  const receipts = Array.isArray(details.receipts)
    ? details.receipts
    : [];

  return (
    <div className="form-page">

      {/* Page Header */}
      <div className="form-header">
        <button
          className="back-button"
          onClick={() => navigate("/finance")}
        >
          <ArrowLeft size={18} />
          Back to Finance Dashboard
        </button>

        <h1>Finance Expense Review</h1>
        <p>
          Review, verify and process employee reimbursement.
        </p>
      </div>

      <div className="detail-card">

        {/* Expense Information */}
        <div className="detail-title">
          <div>
            <h2>Expense #{expense.expenseId}</h2>
            <p>Employee ID: {expense.employeeId ?? "-"}</p>
          </div>

          <span className={`status ${(expense.status || "").toLowerCase()}`}>
            {formatStatus(expense.status)}
          </span>
        </div>

        <div className="detail-grid">
          <div>
            <label>Category</label>
            <strong>{expense.categoryName || "-"}</strong>
          </div>

          <div>
            <label>Amount</label>
            <strong>{formatAmount(expense.amount)}</strong>
          </div>

          <div>
            <label>Expense Date</label>
            <strong>{formatDate(expense.expenseDate)}</strong>
          </div>

          <div>
            <label>Merchant</label>
            <strong>{expense.merchantName || "-"}</strong>
          </div>

          <div className="detail-full">
            <label>Description</label>
            <p>
              {expense.description || "No description provided."}
            </p>
          </div>
        </div>

        {/* Supporting Receipts */}
        <div className="receipt-section">
          <h3>Supporting Receipts</h3>

          {receipts.length === 0 ? (
            <p className="message">
              No receipts uploaded.
            </p>
          ) : (
            receipts.map(receipt => (
              <div
                className="receipt-item"
                key={receipt.receiptId}
              >
                <FileText size={22} />

                <div>
                  <strong>
                    {receipt.fileName || "Receipt"}
                  </strong>

                  <small>
                    {Number.isFinite(Number(receipt.fileSizeBytes))
                      ? `${(Number(receipt.fileSizeBytes) / 1024).toFixed(2)} KB`
                      : "Size unavailable"}
                  </small>

                  <small>
                    Uploaded: {formatDateTime(receipt.uploadedAt)}
                  </small>
                </div>

                <div className="receipt-actions">
                  <button
                    className="view-button"
                    onClick={() => previewReceipt(receipt)}
                    title="Preview receipt"
                  >
                    <Eye size={17} />
                  </button>

                  <button
                    className="view-button"
                    onClick={() => downloadReceipt(receipt)}
                    title="Download receipt"
                  >
                    <Download size={17} />
                  </button>
                </div>
              </div>
            ))
          )}
        </div>

        {/* Approval History */}
        <div className="history-section">
          <h3>Approval History</h3>

          {history.length === 0 ? (
            <p className="message">
              No approval history found.
            </p>
          ) : (
            history.map(item => {
              const isApproved = item.decision === "APPROVED";
              const isRejected = item.decision === "REJECTED";

              return (
                <div
                  className="history-item"
                  key={item.approvalId}
                >
                  {isApproved ? (
                    <CheckCircle size={19} color="green" />
                  ) : isRejected ? (
                    <XCircle size={19} color="red" />
                  ) : (
                    <Clock size={19} />
                  )}

                  <div>
                    <strong>
                      {formatStatus(item.stage)} –{" "}
                      {formatStatus(item.decision)}
                    </strong>

                    <p>
                      Reviewer: {item.reviewerName || "Reviewer"}
                    </p>

                    <small>
                      {item.comments || "No comments"}
                    </small>

                    <small>
                      {formatDateTime(item.reviewedAt)}
                    </small>
                  </div>
                </div>
              );
            })
          )}
        </div>

        {/* Finance Verification */}
        {expense.status === "MANAGER_APPROVED" && (
          <div className="manager-decision">
            <h3>Finance Verification</h3>

            <label>Verification comments</label>

            <textarea
              rows="3"
              value={comments}
              onChange={e => setComments(e.target.value)}
              placeholder="Enter verification comments..."
              disabled={processing}
            />

            <label style={{ marginTop: "18px" }}>
              Rejection reason (required only for rejection)
            </label>

            <textarea
              rows="3"
              value={reason}
              onChange={e => setReason(e.target.value)}
              placeholder="Enter rejection reason..."
              disabled={processing}
            />

            <div className="form-actions">
              <button
                className="reject-button"
                disabled={processing}
                onClick={handleReject}
              >
                <XCircle size={17} />
                {processing ? "Processing..." : "Reject"}
              </button>

              <button
                className="primary-button"
                disabled={processing}
                onClick={handleVerify}
              >
                <CheckCircle size={17} />
                {processing ? "Processing..." : "Verify Expense"}
              </button>
            </div>
          </div>
        )}

        {/* Reimbursement Payment */}
        {expense.status === "FINANCE_VERIFIED" && (
          <div className="manager-decision">
            <h3>Process Reimbursement</h3>

            <p>
              Amount to reimburse: {formatAmount(expense.amount)}
            </p>

            <label>Payment Reference *</label>

            <input
              type="text"
              value={paymentReference}
              onChange={e => {
                setPaymentReference(e.target.value);
                setError("");
              }}
              placeholder="Enter bank transaction reference"
              disabled={processing}
            />

            <button
              className="primary-button"
              style={{ marginTop: "20px" }}
              disabled={processing}
              onClick={handlePay}
            >
              <CreditCard size={17} />
              {processing ? "Processing..." : "Process Payment"}
            </button>
          </div>
        )}

        {/* Feedback Messages */}
        {error && (
          <div className="form-error">{error}</div>
        )}

        {message && (
          <div className="form-success">{message}</div>
        )}

      </div>
    </div>
  );
}

export default FinanceExpenseDetails;
