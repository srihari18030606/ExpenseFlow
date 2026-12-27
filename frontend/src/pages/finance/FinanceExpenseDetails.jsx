
import { useEffect, useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import {
  ArrowLeft, FileText, Download, CheckCircle,
  XCircle, CreditCard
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

  const loadDetails = async () => {
    try {

           setError("");
      const [expenseResponse, historyResponse] = await Promise.all([
        api.get(`/finance/expenses/${expenseId}`),
        api.get(`/finance/expenses/${expenseId}/history`)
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

  useEffect(() => {
    loadDetails();
  }, [expenseId]);

  const handleVerify = async () => {
    try {
      setProcessing(true);
      setError("");

      await api.post(`/finance/expenses/${expenseId}/verify`, {
        comments: comments.trim() || "Expense verified by Finance Admin."
      });

      setError("");
      setMessage("Expense verified successfully!");
      await loadDetails();
    } catch (err) {
      setError(
        err.response?.data?.message || "Verification failed."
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

      await api.post(`/finance/expenses/${expenseId}/reject`, {
        reason
      });

      setMessage("Expense rejected successfully!");
      await loadDetails();
    } catch (err) {
      setError(
        err.response?.data?.message || "Rejection failed."
      );
    } finally {
      setProcessing(false);
    }
  };

  const handlePay = async () => {
    if (!paymentReference.trim()) {
      setError("Please enter a payment reference.");
      return;
    }

    if (!window.confirm("Confirm that this reimbursement has been paid?")) {
      return;
    }

    try {
      setProcessing(true);
      setError("");

      await api.post(`/finance/expenses/${expenseId}/pay`, {
        paymentReference
      });

      setMessage("Reimbursement marked as PAID successfully!");
      await loadDetails();
    } catch (err) {
      setError(
        err.response?.data?.message || "Payment processing failed."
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

  if (!details) {
    return <div className="form-page">
      <p className="form-error">{error || "Expense not found."}</p>
      <button className="back-button" onClick={() => navigate("/finance")}>
        Back to Finance Dashboard
      </button>
    </div>;
  }

  const expense = details.expense;

  return (
    <div className="form-page">

      <div className="form-header">
        <button
          className="back-button"
          onClick={() => navigate("/finance")}
        >
          <ArrowLeft size={18} /> Back to Finance Dashboard
        </button>

        <h1>Finance Expense Review</h1>
        <p>Review, verify and process employee reimbursement.</p>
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

          <div className="detail-full">
            <label>Description</label>
            <p>{expense.description}</p>
          </div>
        </div>

        <div className="receipt-section">
          <h3>Supporting Receipts</h3>

          {details.receipts.length === 0 ? (
            <p className="message">No receipts uploaded.</p>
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
            <p className="message">No approval history found.</p>
          ) : (
            history.map(item => (
              <div className="history-item" key={item.approvalId}>
                <CheckCircle size={19} />

                <div>
                  <strong>{item.stage} – {item.decision}</strong>
                  <p>{item.reviewerName}</p>
                  <small>{item.comments || "No comments"}</small>
                </div>
              </div>
            ))
          )}
        </div>

        {expense.status === "MANAGER_APPROVED" && (
          <div className="manager-decision">
            <h3>Finance Verification</h3>

            <label>Verification comments</label>
            <textarea
              rows="3"
              value={comments}
              onChange={e => setComments(e.target.value)}
              placeholder="Enter verification comments..."
            />

            <label style={{ marginTop: "18px" }}>
              Rejection reason (required only for rejection)
            </label>

            <textarea
              rows="3"
              value={reason}
              onChange={e => setReason(e.target.value)}
              placeholder="Enter rejection reason..."
            />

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
                onClick={handleVerify}
              >
                <CheckCircle size={17} />
                Verify Expense
              </button>
            </div>
          </div>
        )}

        {expense.status === "FINANCE_VERIFIED" && (
          <div className="manager-decision">
            <h3>Process Reimbursement</h3>

            <p>
              Amount to reimburse: ₹
              {Number(expense.amount).toLocaleString("en-IN")}
            </p>

            <label>Payment Reference *</label>

            <input
              type="text"
              value={paymentReference}
              onChange={e => setPaymentReference(e.target.value)}
              placeholder="Enter bank transaction reference"
            />

            <button
              className="primary-button"
              style={{ marginTop: "20px" }}
              disabled={processing}
              onClick={handlePay}
            >
              <CreditCard size={17} />
              Process Payment
            </button>
          </div>
        )}

        {error && <div className="form-error">{error}</div>}
        {message && <div className="form-success">{message}</div>}

      </div>
    </div>
  );
}

export default FinanceExpenseDetails;
