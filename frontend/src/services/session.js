import axios from "axios";
import { API_ORIGIN } from "../config/apiOrigin.js";

// Session authentication is an HttpOnly cookie managed by the browser, never localStorage.
let account = null;
let csrfPromise = null;
let generation=0;
const listeners = new Set();
const base = `${API_ORIGIN}/api`;
const authUrl = `${base}/auth`;
export const getAccount = () => account;
export const getIdentity = key => account?.[key] ?? null;
export const subscribeAccount = listener => { listeners.add(listener); return () => listeners.delete(listener); };
export function setAccount(value) { account = value; generation++; listeners.forEach(fn => fn()); }
export function invalidateCsrf() { csrfPromise = null; }
function isOwnApi(config) {
  try {
    const origin = new URL(API_ORIGIN || window.location.origin, window.location.origin).origin;
    const url = new URL(config.url?.startsWith('/') && config.baseURL ? `${config.baseURL.replace(/\/$/, '')}${config.url}` : config.url || '', window.location.origin);
    return url.origin === origin && url.pathname.startsWith('/api/');
  } catch { return false; }
}
async function csrf() {
  if(!csrfPromise){const pending=axios.get(`${authUrl}/csrf`,{withCredentials:true}).then(r=>r.data).catch(error=>{if(csrfPromise===pending)csrfPromise=null;throw error});csrfPromise=pending;}
  return csrfPromise;
}
export function configureClient(client) {
  client.interceptors.request.use(async config => {
    if (!isOwnApi(config)) return config;
    config.careerSessionGeneration=generation;
    config.withCredentials = true;
    const method=(config.method || 'get').toLowerCase();
    if (!['get','head','options'].includes(method)) {
      const t = await csrf();
      if(config.careerSessionGeneration!==generation)throw new axios.CanceledError("Account changed before request");
      config.headers.set(t.headerName,t.token);
    }
    return config;
  });
  client.interceptors.response.use(r=>r, error=> {
    if (isOwnApi(error.config || {}) && error.config?.careerSessionGeneration===generation) {
      const url=error.config?.url || '';
      if (error.response?.status===401 && !url.includes('/auth/login') && !url.includes('/auth/me')) {
        setAccount(null); invalidateCsrf();
      }
      if (error.response?.status===403) invalidateCsrf();
    }
    return Promise.reject(error);
  });
  return client;
}
configureClient(axios);
export async function bootstrapSession() {
  // Remove the obsolete insecure prototype identity values; do not clear other app storage.
  for (const key of ['email','fullName','role','token']) try { localStorage.removeItem(key); } catch { /* Browser storage may be disabled. */ }
  const started=generation;
  try { const r = await axios.get(`${authUrl}/me`); if(started===generation)setAccount(r.data); return true; }
  catch (e) { if(started===generation)setAccount(null); if (e.response?.status===401 || e.response?.status===403) return true; throw e; }
}
export async function logout() {
  try { await axios.post(`${authUrl}/logout`,{}); }
  catch(e) { if (e.response?.status!==401) throw e; }
  finally { invalidateCsrf(); }
  setAccount(null);
}
