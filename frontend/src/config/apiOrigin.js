// Browser-visible development setting; never place credentials here.
// Production Vite assets are packaged with the Spring Boot API on the SAME origin.
export const normalizeApiOrigin = (value, production = false) =>
  production ? "" : (value?.trim() || "http://localhost:8080").replace(/\/+$/, "");

export const API_ORIGIN = normalizeApiOrigin(import.meta.env?.VITE_API_ORIGIN, Boolean(import.meta.env?.PROD));
export const IS_HOSTED_BUILD = Boolean(import.meta.env?.PROD);
