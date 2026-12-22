// Browser-visible connection setting, never put secrets here.
// The API path (/api/...) is supplied by callers.
export const normalizeApiOrigin = (value) =>
  (value?.trim() || "http://localhost:8080").replace(/\/+$/, "");

export const API_ORIGIN = normalizeApiOrigin(import.meta.env?.VITE_API_ORIGIN);
