
import { useEffect, useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import {
  ArrowLeft,
  CheckCircle,
  XCircle,
  Download,
  Eye,
  FileText,
} from "lucide-react";
import api from "../../services/api";

function EmployeeExpenseDetails() {
  const { expenseId } = useParams();
  const navigate = useNavigate();

  const [expense, setExpense] = useState(null);
  const [history, setHistory] = useState([]);
  const [receipts, setReceipts] = useState([]);
  const [reimbursement, setReimbursement] = useState(null);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [receiptAction, setReceiptAction] = useState("");
  const [receiptError, setReceiptError] = useState("");

  // Load expense information and related details.
  useEffect(() => {
    let isMounted = true;

    const loadDetails = async () => {
      setLoading(true);
      setError("");
      setReceiptError("");

      try {
        const [
          expenseResponse,
          historyResponse,
          receiptResponse,
        ] = await Promise.all([
          api.get(`/expenses/my/${expenseId}`),
          api.get(`/expenses/my/${expenseId}/history`),
          api.get(`/expenses/${expenseId}/receipts`),
        ]);

        if (!isMounted) return;

        setExpense(expenseResponse.data);

        setHistory(
          Array.isArray(historyResponse.data)
            ? historyResponse.data
            : []
        );

        setReceipts(
          Array.isArray(receiptResponse.data)
            ? receiptResponse.data
            : []
        );

        // Reimbursement is optional until payment is processed.
        try {
          const reimbursementResponse = await api.get(
            `/expenses/my/${expenseId}/reimbursement`
          );

          if (isMounted) {
            setReimbursement(reimbursementResponse.data);
          }
        } catch (reimbursementError) {
          if (isMounted) {
            setReimbursement(null);
          }

          if (reimbursementError.response?.status !== 404) {
            console.error(
              "Unable to load reimbursement:",
              reimbursementError
            );
          }
        }
      } catch (err) {
        if (isMounted) {
          setError(
            err.response?.data?.message ||
            err.response?.data?.error ||
            "Unable to load expense details. Please try again."
          );
        }
      } finally {
        if (isMounted) {
          setLoading(false);
        }
      }
    };

    loadDetails();

    return () => {
      isMounted = false;
    };
  }, [expenseId]);

  // Format status values.
  const formatStatus = (status) => {
    if (!status) return "-";

    return String(status)
      .replaceAll("_", " ")
      .toLowerCase()
      .replace(/\b\w/g, (char) => char.toUpperCase());
  };

  // Format currency.
  const formatAmount = (amount, currency = "INR") => {
    const numericAmount = Number(amount);

    if (!Number.isFinite(numericAmount)) {
      return `${currency} -`;
    }

    return `${currency} ${numericAmount.toLocaleString("en-IN", {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    })}`;
  };

  // Format date.
  const formatDate = (date) => {
    if (!date) return "-";

    const parsedDate = new Date(date);

    if (Number.isNaN(parsedDate.getTime())) {
      return date;
    }

    return parsedDate.toLocaleDateString("en-IN");
  };

  // Format date and time.
  const formatDateTime = (date) => {
    if (!date) return "-";

    const parsedDate = new Date(date);

    if (Number.isNaN(parsedDate.getTime())) {
      return "-";
    }

    return parsedDate.toLocaleString("en-IN");
  };

  // Format receipt file size.
  const formatFileSize = (size) => {
    const bytes = Number(size);

    if (!Number.isFinite(bytes) || bytes < 0) {
      return "Size unavailable";
    }

    if (bytes < 1024) {
      return `${bytes} Bytes`;
    }

    if (bytes < 1024 * 1024) {
      return `${(bytes / 1024).toFixed(2)} KB`;
    }

    return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
  };

  // Download receipt.
  const handleDownload = async (receipt) => {
    if (receiptAction) return;

    setReceiptAction(`download-${receipt.receiptId}`);
    setReceiptError("");

    let objectUrl;

    try {
      const response = await api.get(
        `/expenses/${expenseId}/receipts/${receipt.receiptId}/download`,
        { responseType: "blob" }
      );

      objectUrl = window.URL.createObjectURL(response.data);

      const link = document.createElement("a");

      link.href = objectUrl;
      link.download = receipt.fileName || "receipt";

      document.body.appendChild(link);
      link.click();
      link.remove();
    } catch (err) {
      console.error("Receipt download failed:", err);

      setReceiptError(
        err.response?.data?.message ||
        "Unable to download receipt. Please try again."
      );
    } finally {
      if (objectUrl) {
        window.setTimeout(() => {
          window.URL.revokeObjectURL(objectUrl);
        }, 60000);
      }

      setReceiptAction("");
    }
  };

  // Preview receipt.
  const handlePreview = async (receipt) => {
    if (receiptAction) return;

    const previewWindow = window.open("", "_blank");

    if (!previewWindow) {
      setReceiptError(
        "Please allow pop-ups in your browser to preview receipts."
      );
      return;
    }

    previewWindow.opener = null;
    previewWindow.document.title =
      receipt.fileName || "Receipt Preview";

    previewWindow.document.body.textContent =
      "Loading receipt preview...";

    setReceiptAction(`preview-${receipt.receiptId}`);
    setReceiptError("");

    try {
      const response = await api.get(
        `/expenses/${expenseId}/receipts/${receipt.receiptId}/download`,
        { responseType: "blob" }
      );

      const blob = new Blob([response.data], {
        type:
          receipt.contentType ||
          response.data.type ||
          "application/octet-stream",
      });

      const objectUrl = window.URL.createObjectURL(blob);

      previewWindow.location.href = objectUrl;

      // Keep the preview URL available while the document loads.
      window.setTimeout(() => {
        window.URL.revokeObjectURL(objectUrl);
      }, 300000);
    } catch (err) {
      console.error("Receipt preview failed:", err);

      previewWindow.close();

      setReceiptError(
        err.response?.data?.message ||
        "Unable to preview receipt. Please try downloading it instead."
      );
    } finally {
      setReceiptAction("");
    }
  };

  // Loading screen.
  if (loading) {
    return (
      <div className="dashboard-container">
        <main className="dashboard-main">
          <p className="message">
            Loading expense details...
          </p>
        </main>
      </div>
    );
  }

  // Error screen.
  if (error) {
    return (
      <div className="dashboard-container">
        <main className="dashboard-main">

          <div className="dashboard-header">
            <div>
              <h1>Expense Details</h1>
              <p>Unable to retrieve expense information.</p>
            </div>

            <button
              type="button"
              className="secondary-button"
              onClick={() => navigate("/employee")}
            >
              <ArrowLeft size={17} />
              Back to Dashboard
            </button>
          </div>

          <p className="error-message" role="alert">
            {error}
          </p>

        </main>
      </div>
    );
  }

  // Expense not found.
  if (!expense) {
    return (
      <div className="dashboard-container">
        <main className="dashboard-main">

          <p className="message">
            Expense not found.
          </p>

          <button
            type="button"
            className="secondary-button"
            onClick={() => navigate("/employee")}
          >
            <ArrowLeft size={17} />
            Back to Dashboard
          </button>

        </main>
      </div>
    );
  }

  return (
    <div className="dashboard-container">
      <main className="dashboard-main">

        {/* Page Header */}
        <header className="dashboard-header">
          <div>
            <h1>Expense Details</h1>
            <p>Expense #{expense.expenseId}</p>
          </div>

          <button
            type="button"
            className="secondary-button"
            onClick={() => navigate("/employee")}
          >
            <ArrowLeft size={17} />
            Back
          </button>
        </header>

        {/* Expense Information */}
        <section className="expense-section">
          <h2>Expense Information</h2>

          <div className="details-grid">

            <div>
              <p>Category</p>
              <strong>
                {expense.categoryName || "-"}
              </strong>
            </div>

            <div>
              <p>Merchant</p>
              <strong>
                {expense.merchantName || "-"}
              </strong>
            </div>

            <div>
              <p>Amount</p>
              <strong>
                {formatAmount(
                  expense.amount,
                  expense.currency || "INR"
                )}
              </strong>
            </div>

            <div>
              <p>Expense Date</p>
              <strong>
                {formatDate(expense.expenseDate)}
              </strong>
            </div>

            <div>
              <p>Status</p>
              <strong>
                {formatStatus(expense.status)}
              </strong>
            </div>

            <div>
              <p>Submission Version</p>
              <strong>
                {expense.submissionVersion ?? "-"}
              </strong>
            </div>

          </div>

          <div className="description-box">
            <p>Description</p>

            <strong>
              {expense.description || "No description provided."}
            </strong>
          </div>
        </section>

        {/* Approval History */}
        <section className="expense-section">
          <h2>Approval History</h2>

          {history.length === 0 ? (
            <p className="message">
              No approval actions have been recorded yet.
            </p>
          ) : (
            <div className="approval-history">

              {history.map((item, index) => {
                const isApproved = item.decision === "APPROVED";
                const isRejected = item.decision === "REJECTED";

                return (
                  <div
                    className="history-item"
                    key={item.approvalId ?? index}
                  >

                    <div className="history-icon">
                      {isApproved ? (
                        <CheckCircle color="green" />
                      ) : isRejected ? (
                        <XCircle color="red" />
                      ) : (
                        <FileText />
                      )}
                    </div>

                    <div className="history-content">

                      <h3>
                        {formatStatus(item.stage)}
                        {" - "}
                        {formatStatus(item.decision)}
                      </h3>

                      <p>
                        Reviewer: {item.reviewerName || "Reviewer"}
                      </p>

                      <p>
                        Comments:{" "}
                        {item.comments || "No comments provided."}
                      </p>

                      <small>
                        {formatDateTime(item.reviewedAt)}
                      </small>

                    </div>
                  </div>
                );
              })}

            </div>
          )}
        </section>

        {/* Uploaded Receipts */}
        <section className="expense-section">
          <h2>Uploaded Receipts</h2>

          {receipts.length === 0 ? (
            <p className="message">
              No receipts uploaded for this expense.
            </p>
          ) : (
            <div className="receipt-list">

              {receipts.map((receipt) => (
                <div
                  className="receipt-item"
                  key={receipt.receiptId}
                >

                  <div className="receipt-info">

                    <FileText size={25} />

                    <div>
                      <h3>
                        {receipt.fileName || "Receipt"}
                      </h3>

                      <p>
                        {formatFileSize(receipt.fileSizeBytes)}
                      </p>

                      <small>
                        Uploaded:{" "}
                        {formatDateTime(receipt.uploadedAt)}
                      </small>
                    </div>

                  </div>

                  <div className="receipt-actions">

                    <button
                      type="button"
                      className="view-btn"
                      onClick={() => handlePreview(receipt)}
                      disabled={!!receiptAction}
                    >
                      <Eye size={16} />

                      {receiptAction ===
                      `preview-${receipt.receiptId}`
                        ? "Opening..."
                        : "Preview"}
                    </button>

                    <button
                      type="button"
                      className="view-btn"
                      onClick={() => handleDownload(receipt)}
                      disabled={!!receiptAction}
                    >
                      <Download size={16} />

                      {receiptAction ===
                      `download-${receipt.receiptId}`
                        ? "Downloading..."
                        : "Download"}
                    </button>

                  </div>

                </div>
              ))}

            </div>
          )}

          {receiptError && (
            <p className="error-message" role="alert">
              {receiptError}
            </p>
          )}
        </section>

        {/* Reimbursement Details */}
        <section className="expense-section">
          <h2>Reimbursement Details</h2>

          {reimbursement ? (
            <div className="details-grid">

              <div>
                <p>Payment Status</p>
                <strong>
                  {formatStatus(reimbursement.status)}
                </strong>
              </div>

              <div>
                <p>Reimbursement Amount</p>
                <strong>
                  {formatAmount(reimbursement.amount, "INR")}
                </strong>
              </div>

              <div>
                <p>Payment Reference</p>
                <strong>
                  {reimbursement.paymentReference || "-"}
                </strong>
              </div>

              <div>
                <p>Payment Date</p>
                <strong>
                  {reimbursement.paidAt
                    ? formatDateTime(reimbursement.paidAt)
                    : "Not paid yet"}
                </strong>
              </div>

              <div>
                <p>Processed By</p>
                <strong>
                  {reimbursement.processedByName || "-"}
                </strong>
              </div>

            </div>
          ) : (
            <p className="message">
              Reimbursement has not been processed yet.
            </p>
          )}
        </section>

      </main>
    </div>
  );
}

export default EmployeeExpenseDetails;
