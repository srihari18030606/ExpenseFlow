
import { useEffect, useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import {
  ArrowLeft,
  CheckCircle,
  XCircle,
  Download,
  Eye,
  FileText
} from "lucide-react";
import api from "../../services/api";

function EmployeeExpenseDetails() {
  const { expenseId } = useParams();
  const navigate = useNavigate();

  const [expense, setExpense] = useState(null);
  const [history, setHistory] = useState([]);
  const [receipts, setReceipts] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [reimbursement, setReimbursement] = useState(null);

  useEffect(() => {
    
const loadDetails = async () => {
  try {
    setLoading(true);
    setError("");

    // Load the three main expense resources
    const [expenseResponse, historyResponse, receiptResponse] =
      await Promise.all([
        api.get(`/expenses/my/${expenseId}`),
        api.get(`/expenses/my/${expenseId}/history`),
        api.get(`/expenses/${expenseId}/receipts`)
      ]);

    setExpense(expenseResponse.data);
    setHistory(historyResponse.data);
    setReceipts(receiptResponse.data);

    // Load reimbursement separately
    try {
      const reimbursementResponse = await api.get(
        `/expenses/my/${expenseId}/reimbursement`
      );

      setReimbursement(reimbursementResponse.data);

    } catch (reimbursementError) {
      if (reimbursementError.response?.status === 404) {
        setReimbursement(null);
      } else {
        console.error(
          "Unable to load reimbursement:",
          reimbursementError
        );
        setReimbursement(null);
      }
    }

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

  const formatStatus = (status) =>
    status?.replaceAll("_", " ") || "-";

  if (loading) {
    return <p className="message">Loading expense details...</p>;
  }

  if (error) {
    return (
      <div className="dashboard-main">
        <p className="error-message">{error}</p>
        <button className="secondary-button" onClick={() => navigate("/employee")}>
          Back to Dashboard
        </button>
      </div>
    );
  }

  if (!expense) {
    return <p className="message">Expense not found.</p>;
  }

  const handleDownload = async (receipt) => {
  try {
    const response = await api.get(
      `/expenses/${expenseId}/receipts/${receipt.receiptId}/download`,
      { responseType: "blob" }
    );

    const url = window.URL.createObjectURL(response.data);

    const link = document.createElement("a");
    link.href = url;
    link.download = receipt.fileName;
    document.body.appendChild(link);
    link.click();
    link.remove();

    window.URL.revokeObjectURL(url);
  } catch (err) {
    alert("Unable to download receipt.");
  }
};

const handlePreview = async (receipt) => {
  const previewWindow = window.open("", "_blank");

  try {
    const response = await api.get(
      `/expenses/${expenseId}/receipts/${receipt.receiptId}/download`,
      { responseType: "blob" }
    );

    const blob = new Blob([response.data], {
      type: receipt.contentType
    });

    const url = window.URL.createObjectURL(blob);

    if (previewWindow) {
      previewWindow.location.href = url;
    } else {
      window.URL.revokeObjectURL(url);
      alert("Please allow pop-ups to preview receipts.");
    }
  } catch (err) {
    previewWindow?.close();
    alert("Unable to preview receipt.");
  }
};

  return (
    <div className="dashboard-container">
      <main className="dashboard-main">

        <header className="dashboard-header">
          <div>
            <h1>Expense Details</h1>
            <p>Expense #{expense.expenseId}</p>
          </div>

          <button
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
              <strong>{expense.categoryName || "-"}</strong>
            </div>

            <div>
              <p>Merchant</p>
              <strong>{expense.merchantName || "-"}</strong>
            </div>

            <div>
              <p>Amount</p>
              <strong>
                {expense.currency || "INR"} {Number(expense.amount).toLocaleString("en-IN")}
              </strong>
            </div>

            <div>
              <p>Expense Date</p>
              <strong>{expense.expenseDate || "-"}</strong>
            </div>

            <div>
              <p>Status</p>
              <strong>{formatStatus(expense.status)}</strong>
            </div>

            <div>
              <p>Submission Version</p>
              <strong>{expense.submissionVersion ?? "-"}</strong>
            </div>
          </div>

          <div className="description-box">
            <p>Description</p>
            <strong>{expense.description || "No description provided."}</strong>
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
              {history.map((item) => (
                <div className="history-item" key={item.approvalId}>
                  <div className="history-icon">
                    {item.decision === "APPROVED" ? (
                      <CheckCircle color="green" />
                    ) : (
                      <XCircle color="red" />
                    )}
                  </div>

                  <div className="history-content">
                    <h3>{item.stage} - {item.decision}</h3>

                    <p>
                      Reviewer: {item.reviewerName || "Reviewer"}
                    </p>

                    <p>
                      Comments: {item.comments || "No comments provided."}
                    </p>

                    <small>
                      {item.reviewedAt
                        ? new Date(item.reviewedAt).toLocaleString()
                        : "-"}
                    </small>
                  </div>
                </div>
              ))}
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
        <div className="receipt-item" key={receipt.receiptId}>

          <div className="receipt-info">
            <FileText size={25} />

            <div>
              <h3>{receipt.fileName}</h3>

              <p>
                {(receipt.fileSizeBytes / 1024).toFixed(2)} KB
              </p>

              <small>
                Uploaded:{" "}
                {new Date(receipt.uploadedAt).toLocaleString()}
              </small>
            </div>
          </div>

          <div className="receipt-actions">
            <button
              className="view-btn"
              onClick={() => handlePreview(receipt)}
            >
              <Eye size={16} />
              Preview
            </button>

            <button
              className="view-btn"
              onClick={() => handleDownload(receipt)}
            >
              <Download size={16} />
              Download
            </button>
          </div>

        </div>
      ))}
    </div>
  )}
</section>

{/* Reimbursement Details */}
<section className="expense-section">
  <h2>Reimbursement Details</h2>

  {reimbursement ? (
    <div className="details-grid">

      <div>
        <p>Payment Status</p>
        <strong>{reimbursement.status}</strong>
      </div>

      <div>
        <p>Reimbursement Amount</p>
        <strong>
          ₹{Number(reimbursement.amount).toLocaleString("en-IN")}
        </strong>
      </div>

      <div>
        <p>Payment Reference</p>
        <strong>{reimbursement.paymentReference || "-"}</strong>
      </div>

      <div>
        <p>Payment Date</p>
        <strong>
          {reimbursement.paidAt
            ? new Date(reimbursement.paidAt).toLocaleString()
            : "Not paid yet"}
        </strong>
      </div>

      <div>
        <p>Processed By</p>
        <strong>{reimbursement.processedByName}</strong>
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
