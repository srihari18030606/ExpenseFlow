
import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { ArrowLeft, Upload, Send, X } from "lucide-react";
import api from "../../services/api";

function SubmitExpense() {
  const navigate = useNavigate();

  const [form, setForm] = useState({
    categoryId: "1",
    amount: "",
    expenseDate: "",
    merchantName: "",
    description: "",
  });

  const [receipt, setReceipt] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");

  // Retain the ID if expense creation succeeds but receipt upload fails.
  const [createdExpenseId, setCreatedExpenseId] = useState(null);

  const allowedTypes = [
    "application/pdf",
    "image/jpeg",
    "image/png",
  ];

  const maxFileSize = 5 * 1024 * 1024;

  // Generate today's date using local time.
  const today = (() => {
    const date = new Date();
    const year = date.getFullYear();
    const month = String(date.getMonth() + 1).padStart(2, "0");
    const day = String(date.getDate()).padStart(2, "0");

    return `${year}-${month}-${day}`;
  })();

  const handleChange = (e) => {
    const { name, value } = e.target;

    setForm((prev) => ({
      ...prev,
      [name]: value,
    }));

    setError("");
    setSuccess("");
  };

  const handleReceiptChange = (e) => {
    const file = e.target.files?.[0];

    setError("");
    setSuccess("");

    if (!file) {
      setReceipt(null);
      return;
    }

    if (!allowedTypes.includes(file.type)) {
      setError("Only PDF, JPG, JPEG and PNG files are allowed.");
      e.target.value = "";
      setReceipt(null);
      return;
    }

    if (file.size > maxFileSize) {
      setError("Receipt must be 5 MB or smaller.");
      e.target.value = "";
      setReceipt(null);
      return;
    }

    setReceipt(file);
  };

  const handleRemoveReceipt = () => {
    setReceipt(null);
    setError("");
    setSuccess("");

    const fileInput = document.getElementById("receipt-upload");

    if (fileInput) {
      fileInput.value = "";
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();

    if (loading) return;

    setError("");
    setSuccess("");

    // Validate amount.
    const amount = Number(form.amount);

    if (!Number.isFinite(amount) || amount <= 0) {
      setError("Please enter a valid amount greater than zero.");
      return;
    }

    // Validate date.
    if (!form.expenseDate) {
      setError("Please select the expense date.");
      return;
    }

    if (form.expenseDate > today) {
      setError("Expense date cannot be in the future.");
      return;
    }

    if (!form.description.trim()) {
      setError("Please enter the expense description.");
      return;
    }

    setLoading(true);

    try {
      let expenseId = createdExpenseId;

      // Step 1: Create expense only if it has not already been created.
      if (!expenseId) {
        const response = await api.post("/expenses", {
          ...form,
          categoryId: Number(form.categoryId),
          amount,
          merchantName: form.merchantName.trim(),
          description: form.description.trim(),
        });

        expenseId = response.data.expenseId;

        if (!expenseId) {
          throw new Error(
            "Expense was submitted, but the server did not return an expense ID."
          );
        }

        setCreatedExpenseId(expenseId);
      }

      // Step 2: Upload receipt if selected.
      if (receipt) {
        const formData = new FormData();
        formData.append("file", receipt);

        await api.post(
          `/expenses/${expenseId}/receipts`,
          formData
        );
      }

      setSuccess(
        receipt
          ? `Expense #${expenseId} and receipt submitted successfully!`
          : `Expense #${expenseId} submitted successfully!`
      );

      // Prevent duplicate submission after successful creation.
      setCreatedExpenseId(null);

      setTimeout(() => {
        navigate("/employee");
      }, 1500);

    } catch (err) {
      if (createdExpenseId) {
        setError(
          `Expense #${createdExpenseId} was already created, but receipt upload failed. Your expense will not be created again. Please retry the receipt upload.`
        );
      } else {
        setError(
          err.response?.data?.message ||
          err.response?.data?.error ||
          err.message ||
          "Unable to submit expense. Please try again."
        );
      }
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="form-page">

      <div className="form-header">
        <button
          type="button"
          className="back-button"
          onClick={() => navigate("/employee")}
          disabled={loading}
        >
          <ArrowLeft size={18} />
          Back to Dashboard
        </button>

        <h1>Submit New Expense</h1>
        <p>Enter your expense details and upload the receipt.</p>
      </div>

      <form className="expense-form" onSubmit={handleSubmit}>

        <div className="form-grid">

          <div className="form-group">
            <label htmlFor="categoryId">Category ID *</label>

            <input
              id="categoryId"
              type="number"
              name="categoryId"
              min="1"
              value={form.categoryId}
              onChange={handleChange}
              required
              disabled={loading || !!createdExpenseId}
            />

            <small>
              Currently, category ID 1 represents TRAVEL.
            </small>
          </div>

          <div className="form-group">
            <label htmlFor="amount">Amount (INR) *</label>

            <input
              id="amount"
              type="number"
              name="amount"
              placeholder="Enter amount"
              min="0.01"
              step="0.01"
              value={form.amount}
              onChange={handleChange}
              required
              disabled={loading || !!createdExpenseId}
            />
          </div>

          <div className="form-group">
            <label htmlFor="expenseDate">Expense Date *</label>

            <input
              id="expenseDate"
              type="date"
              name="expenseDate"
              value={form.expenseDate}
              onChange={handleChange}
              max={today}
              required
              disabled={loading || !!createdExpenseId}
            />
          </div>

          <div className="form-group">
            <label htmlFor="merchantName">Merchant Name</label>

            <input
              id="merchantName"
              type="text"
              name="merchantName"
              placeholder="e.g. Uber, Amazon"
              maxLength="150"
              value={form.merchantName}
              onChange={handleChange}
              disabled={loading || !!createdExpenseId}
            />
          </div>

          <div className="form-group full-width">
            <label htmlFor="description">Description *</label>

            <textarea
              id="description"
              name="description"
              placeholder="Explain the purpose of this expense"
              value={form.description}
              onChange={handleChange}
              required
              rows="4"
              disabled={loading || !!createdExpenseId}
            />
          </div>

          <div className="form-group full-width">
            <label>Upload Receipt</label>

            <label className="upload-box" htmlFor="receipt-upload">
              <Upload size={27} />

              <strong>
                {receipt ? receipt.name : "Choose receipt file"}
              </strong>

              <span>
                PDF, JPG, JPEG or PNG (Maximum 5 MB)
              </span>

              <input
                id="receipt-upload"
                type="file"
                accept=".pdf,.jpg,.jpeg,.png,application/pdf,image/jpeg,image/png"
                onChange={handleReceiptChange}
                disabled={loading}
                hidden
              />
            </label>

            {receipt && (
              <button
                type="button"
                className="remove-file"
                onClick={handleRemoveReceipt}
                disabled={loading}
              >
                <X size={15} />
                Remove receipt
              </button>
            )}
          </div>

        </div>

        {error && (
          <div className="form-error" role="alert">
            {error}
          </div>
        )}

        {success && (
          <div className="form-success" role="status">
            {success}
          </div>
        )}

        <div className="form-actions">

          <button
            type="button"
            className="cancel-button"
            onClick={() => navigate("/employee")}
            disabled={loading}
          >
            Cancel
          </button>

          <button
            type="submit"
            className="primary-button"
            disabled={loading}
          >
            <Send size={17} />

            {loading
              ? "Submitting..."
              : createdExpenseId
                ? "Retry Receipt Upload"
                : "Submit Expense"}
          </button>

        </div>

      </form>
    </div>
  );
}

export default SubmitExpense;
