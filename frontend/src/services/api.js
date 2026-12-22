import { API_ORIGIN } from "../config/apiOrigin.js";
import axios from "axios";
import { configureClient } from "./session.js";
export default configureClient(axios.create({baseURL:`${API_ORIGIN}/api`,headers:{"Content-Type":"application/json"}}));
