
import { BrowserRouter, Routes, Route, Navigate } from "react-router-dom";
import Login from "./pages/Login";
import Register from "./pages/Register";

import EmployeeDashboard from "./pages/employee/EmployeeDashboard";
import SubmitExpense from "./pages/employee/SubmitExpense";
import EmployeeExpenseDetails from "./pages/employee/EmployeeExpenseDetails";

import ManagerDashboard from "./pages/manager/ManagerDashboard";
import ManagerExpenseDetails from "./pages/manager/ManagerExpenseDetails";

import FinanceDashboard from "./pages/finance/FinanceDashboard";
import FinanceExpenseDetails from "./pages/finance/FinanceExpenseDetails";

import AuditLogs from "./pages/audit/AuditLogs";

import GlobalThemeToggle from "./components/GlobalThemeToggle";
import "./index.css";

function App() {
  return (
    <BrowserRouter>
      <GlobalThemeToggle />

      <Routes>
        <Route path="/" element={<Login />} />
        <Route path="/register" element={<Register />} />

        <Route path="/employee" element={<EmployeeDashboard />} />
        <Route path="/employee/submit" element={<SubmitExpense />} />
        <Route
          path="/employee/expenses/:expenseId"
          element={<EmployeeExpenseDetails />}
        />

        <Route path="/manager" element={<ManagerDashboard />} />
        <Route
          path="/manager/expenses/:expenseId"
          element={<ManagerExpenseDetails />}
        />

        <Route path="/finance" element={<FinanceDashboard />} />
        <Route
          path="/finance/expenses/:expenseId"
          element={<FinanceExpenseDetails />}
        />

        <Route path="/audit-logs" element={<AuditLogs />} />

        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </BrowserRouter>
  );
}

export default App;
