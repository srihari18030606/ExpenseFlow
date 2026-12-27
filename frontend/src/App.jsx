
import { BrowserRouter, Routes, Route, Navigate } from "react-router-dom";
import Login from "./pages/Login";
import EmployeeDashboard from "./pages/employee/EmployeeDashboard";
import "./index.css";
import SubmitExpense from "./pages/employee/SubmitExpense";
import ManagerDashboard from "./pages/manager/ManagerDashboard";
import ManagerExpenseDetails from "./pages/manager/ManagerExpenseDetails";
import FinanceDashboard from "./pages/finance/FinanceDashboard";
import FinanceExpenseDetails from "./pages/finance/FinanceExpenseDetails";
import AuditLogs from "./pages/audit/AuditLogs";
import EmployeeExpenseDetails from "./pages/employee/EmployeeExpenseDetails";

function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<Login />} />

        <Route
          path="/employee"
          element={<EmployeeDashboard />}
        />

        <Route
  path="/manager"
  element={<ManagerDashboard />}
/>

        <Route
  path="/finance"
  element={<FinanceDashboard />}
/>

<Route
  path="/finance/expenses/:expenseId"
  element={<FinanceExpenseDetails />}
/>

        <Route path="*" element={<Navigate to="/" replace />} />
        <Route
  path="/employee/submit"
  element={<SubmitExpense />}
/>

<Route
  path="/manager/expenses/:expenseId"
  element={<ManagerExpenseDetails />}
/>

<Route
  path="/audit-logs"
  element={<AuditLogs />}
/>

<Route
  path="/employee/expenses/:expenseId"
  element={<EmployeeExpenseDetails />}
/>

      </Routes>
    </BrowserRouter>
  );
}

export default App;
