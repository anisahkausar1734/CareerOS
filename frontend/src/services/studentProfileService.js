import { API_ORIGIN } from "../config/apiOrigin.js";
import axios from "axios";

const API_URL = `${API_ORIGIN}/api/student-profile`;

export const saveStudentProfile = async (profile) => {

    const response = await axios.post(

        API_URL,

        profile

    );

    return response.data;

};

export const getStudentProfile = async (email) => {

    const response = await axios.get(

        `${API_ORIGIN}/api/student-profile/${email}`

    );

    return response.data;

};