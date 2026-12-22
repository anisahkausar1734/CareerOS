import { Navigate } from "react-router-dom";
import StudentWorkspace from "./StudentWorkspace";
import { useSyncExternalStore } from "react";
import { getAccount, subscribeAccount } from "../services/session.js";
function ProtectedRoute({ children, standalone = false }) {
  const account = useSyncExternalStore(subscribeAccount, getAccount, getAccount);
  return account ? (standalone ? children : <StudentWorkspace>{children}</StudentWorkspace>) : <Navigate to="/" replace />;
}
export default ProtectedRoute;
