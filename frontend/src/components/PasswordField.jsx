import { Eye, EyeOff } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import "../styles/passwordField.css";

export default function PasswordField({ passwordLabel = "password", ...inputProps }) {
  const [visible, setVisible] = useState(false);
  const inputRef = useRef(null);

  // Re-mask on every submit attempt, including client-side validation failures.
  useEffect(() => {
    const form = inputRef.current?.form;
    const hide = () => setVisible(false);
    form?.addEventListener("submit", hide);
    form?.addEventListener("reset", hide);
    return () => {
      form?.removeEventListener("submit", hide);
      form?.removeEventListener("reset", hide);
    };
  }, []);

  const action = `${visible ? "Hide" : "Show"} ${passwordLabel}`;
  return (
    <span className="password-field">
      <input {...inputProps} ref={inputRef} type={visible ? "text" : "password"} spellCheck={false} autoCapitalize="none" />
      <button
        className="password-field-toggle"
        type="button"
        aria-label={action}
        aria-pressed={visible}
        aria-controls={inputProps.id}
        title={action}
        disabled={inputProps.disabled}
        onClick={() => setVisible(current => !current)}
      >
        {visible ? <EyeOff size={20} aria-hidden="true" /> : <Eye size={20} aria-hidden="true" />}
      </button>
    </span>
  );
}
