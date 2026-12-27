
import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { ArrowLeft, Upload, Send } from "lucide-react";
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

  const handleChange = (e) => {
    setForm({ ...form, [e.target.name]: e.target.value });
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError("");
    setSuccess("");

    try {
      // 1. Create expense
      const response = await api.post("/expenses", {
        ...form,
        categoryId: Number(form.categoryId),
        amount: Number(form.amount),
      });

      const expenseId = response.data.expenseId;

      // 2. Upload receipt if selected
      if (receipt) {
        const formData = new FormData();
        formData.append("file", receipt);

        await api.post(
          `/expenses/${expenseId}/receipts`,
          formData
        );
      }

      setSuccess(`Expense #${expenseId} submitted successfully!`);

      setTimeout(() => {
        navigate("/employee");
      }, 1500);

    } catch (err) {
      setError(
        err.response?.data?.message ||
        err.response?.data?.error ||
        "Unable to submit expense. Please try again."
      );
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="form-page">

      <div className="form-header">
        <button
          className="back-button"
          onClick={() => navigate("/employee")}
        >
          <ArrowLeft size={18} /> Back to Dashboard
        </button>

        <h1>Submit New Expense</h1>
        <p>Enter your expense details and upload the receipt.</p>
      </div>

      <form className="expense-form" onSubmit={handleSubmit}>

        <div className="form-grid">

          <div className="form-group">
            <label>Category ID *</label>
            <input
              type="number"
              name="categoryId"
              min="1"
              value={form.categoryId}
              onChange={handleChange}
              required
            />
            <small>Currently, category ID 1 represents TRAVEL.</small>
          </div>

          <div className="form-group">
            <label>Amount (INR) *</label>
            <input
              type="number"
              name="amount"
              placeholder="Enter amount"
              min="0.01"
              step="0.01"
              value={form.amount}
              onChange={handleChange}
              required
            />
          </div>

          <div className="form-group">
            <label>Expense Date *</label>
            <input
              type="date"
              name="expenseDate"
              value={form.expenseDate}
              onChange={handleChange}
              max={new Date().toLocaleDateString("en-CA")}
              required
            />
          </div>

          <div className="form-group">
            <label>Merchant Name</label>
            <input
              type="text"
              name="merchantName"
              placeholder="e.g. Uber, Amazon"
              maxLength="150"
              value={form.merchantName}
              onChange={handleChange}
            />
          </div>

          <div className="form-group full-width">
            <label>Description *</label>
            <textarea
              name="description"
              placeholder="Explain the purpose of this expense"
              value={form.description}
              onChange={handleChange}
              required
              rows="4"
            />
          </div>

          <div className="form-group full-width">
            <label>Upload Receipt</label>

            <label className="upload-box">
              <Upload size={27} />
              <strong>
                {receipt ? receipt.name : "Choose receipt file"}
              </strong>
              <span>PDF, JPG, JPEG or PNG (Maximum 5 MB)</span>

              <input
                type="file"
                accept=".pdf,.jpg,.jpeg,.png"
                onChange={(e) => {
                  const file = e.target.files[0];

                  if (file && file.size > 5 * 1024 * 1024) {
                    setError("Receipt must be 5 MB or smaller.");
                    e.target.value = "";
                    setReceipt(null);
                    return;
                  }

                  setError("");
                  setReceipt(file || null);
                }}
                hidden
              />
            </label>

            {receipt && (
              <button
                type="button"
                className="remove-file"
                onClick={() => setReceipt(null)}
              >
                Remove receipt
              </button>
            )}
          </div>

        </div>

        {error && <div className="form-error">{error}</div>}
        {success && <div className="form-success">{success}</div>}

        <div className="form-actions">
          <button
            type="button"
            className="cancel-button"
            onClick={() => navigate("/employee")}
          >
            Cancel
          </button>

          <button
            type="submit"
            className="primary-button"
            disabled={loading}
          >
            <Send size={17} />
            {loading ? "Submitting..." : "Submit Expense"}
          </button>
        </div>

      </form>
    </div>
  );
}

export default SubmitExpense;
