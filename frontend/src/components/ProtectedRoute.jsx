import { Navigate } from "react-router-dom";
import { useSyncExternalStore } from "react";
import { getAccount, subscribeAccount } from "../services/session.js";
function ProtectedRoute({ children }) {
  const account = useSyncExternalStore(subscribeAccount, getAccount, getAccount);
  return account ? children : <Navigate to="/" replace />;
}
export default ProtectedRoute;
