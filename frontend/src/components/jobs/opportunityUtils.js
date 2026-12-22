export function opportunityError(error) {
  const status = error?.response?.status;
  if (status === 401 || status === 403) return "Your session or security token needs attention. Sign in again.";
  if (status === 400 || status === 429 || status === 502 || status === 503) {
    const message = error.response?.data?.message;
    if (typeof message === "string" && message.length < 300) return message;
  }
  return "Live search is unavailable. Try again later.";
}
export function opportunityTime(value) {
  if (!value) return "Unknown";
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? "Unknown" : date.toLocaleString();
}
export function safeApplyUrl(value) {
  try {
    const url = new URL(value);
    const host=url.hostname.toLowerCase();
    return url.protocol === "https:" && !url.username && !url.password && host.includes(".") && !/^[0-9.]+$/.test(host) && !host.includes(":") && !/\.(local|localhost|internal)$/.test(host) && value.length <= 3500 ? url.href : null;
  } catch { return null; }
}
