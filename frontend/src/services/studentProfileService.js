import { API_ORIGIN } from "../config/apiOrigin.js";
import axios from "axios";
import {getAccount} from "./session.js";
import {recordProfileDisplayName} from "./profileDisplayName.js";

const API_URL = `${API_ORIGIN}/api/student-profile`;

export const saveStudentProfile = async (profile) => {

    const response = await axios.post(

        API_URL,

        profile

    );

    return response.data;

};

export const getStudentProfile = async (email) => {
    const account=getAccount();

    const response = await axios.get(

        `${API_ORIGIN}/api/student-profile/${encodeURIComponent(email)}`

    );

    recordProfileDisplayName(account,response.data);
    return response.data;

};