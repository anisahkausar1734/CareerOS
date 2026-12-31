import { API_ORIGIN,isFullInvite } from "../config/apiOrigin.js";
import axios from "axios";
import { setAccount, invalidateCsrf } from "./session.js";
const API_URL = `${API_ORIGIN}/api/auth`;
export const registerUser = async (userData) => (await axios.post(isFullInvite()?`${API_ORIGIN}/api/beta/signup`:`${API_URL}/signup`, userData)).data;
export const loginUser = async (userData) => {
  const response = await axios.post(`${API_URL}/login`, userData);
  invalidateCsrf();
  setAccount(response.data);
  return response.data;
};
