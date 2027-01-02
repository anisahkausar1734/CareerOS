import {useConfirmation} from "../components/confirmation/useConfirmation.js";
import { getIdentity } from "../services/session.js";
import { API_ORIGIN } from "../config/apiOrigin.js";
import { useState, useEffect } from "react";
import axios from "axios";
import Sidebar from "../components/Sidebar";
import Topbar from "../components/Topbar";

function ResumeAnalyzer() {
 const confirmAction=useConfirmation();

  const email =
    getIdentity("email");

  const [file, setFile] =
    useState(null);

  const [resume, setResume] =
    useState(null);

  useEffect(() => {
    let active=true;
    axios.get(`${API_ORIGIN}/api/resumes/${encodeURIComponent(email)}`)
      .then(({data})=>{if(active)setResume(data)})
      .catch(()=>{if(active)setResume(null)});
    return ()=>{active=false};
  }, [email]);

  const uploadResume = async () => {

    if (!file) {

      (await confirmAction({title:"CareerOS",message:"Please select a file",notice:true}));

      return;
    }

    try {

      const formData =
        new FormData();

      formData.append(
        "email",
        email
      );

      formData.append(
        "file",
        file
      );

      const response =
        await axios.post(
          `${API_ORIGIN}/api/resumes/upload`,
          formData,
          {
            headers: {
              "Content-Type":
                "multipart/form-data"
            }
          }
        );

      setResume(
        response.data
      );

      (await confirmAction({title:"CareerOS",message:"Resume Uploaded Successfully",notice:true}));

    } catch {

      (await confirmAction({title:"CareerOS",message:"Upload Failed",notice:true}));
    }
  };

  return (
    <>
  <Sidebar />

  <div
    className="
      ml-72
      min-h-screen
      bg-[#F5F3F8]
    "
  >

    <Topbar />

    <div className="p-8">

      {/* Header */}

      <div
        className="
          bg-white
          rounded-3xl
          border
          border-[#E8E6EF]
          p-8
          mb-8
        "
      >

        <p
          className="
            uppercase
            tracking-wider
            text-[#7367F0]
            text-sm
            mb-2
          "
        >
          Resume Management
        </p>

        <h1
          className="
            text-4xl
            font-bold
            text-[#4A4A4A]
          "
        >
          Resume Center
        </h1>

        <p
          className="
            text-gray-500
            mt-2
          "
        >
          Upload your resume to unlock
          AI-powered analysis,
          ATS optimization and
          personalized recommendations.
        </p>

      </div>

      {/* Upload Card */}

      <div
        className="
          bg-white
          rounded-3xl
          border
          border-[#E8E6EF]
          p-8
          mb-8
        "
      >

        <h2
          className="
            text-2xl
            font-semibold
            mb-6
          "
        >
          Upload Resume
        </h2>

        <input
          type="file"
          accept="application/pdf,.pdf"
          onChange={(e) =>
            setFile(
              e.target.files[0]
            )
          }
          className="
            w-full
            p-4
            border
            border-[#E8E6EF]
            rounded-xl
            mb-6
          "
        />

        <button
          onClick={uploadResume}
          className="
            bg-[#7367F0]
            hover:bg-[#6355e8]
            text-white
            px-8
            py-3
            rounded-xl
            transition
          "
        >
          Upload Resume
        </button>

      </div>

      {/* Resume Info */}

      {resume && (

        <div
          className="
            bg-white
            rounded-3xl
            border
            border-[#E8E6EF]
            p-8
          "
        >

          <h2
            className="
              text-2xl
              font-semibold
              mb-6
            "
          >
            Uploaded Resume
          </h2>

          <div
            className="
              grid
              md:grid-cols-2
              gap-6
            "
          >

            <div>

              <p className="text-gray-500">
                File Name
              </p>

              <h3
                className="
                  font-semibold
                  text-lg
                "
              >
                {resume.resumeFileName}
              </h3>

            </div>

            <div>

              <p className="text-gray-500">
                Uploaded At
              </p>

              <h3
                className="
                  font-semibold
                  text-lg
                "
              >
                {resume.uploadedAt}
              </h3>

            </div>

          </div>

          <a
            href={`${API_ORIGIN}${resume.resumeUrl}`}
            target="_blank"
            rel="noreferrer"
            className="
              inline-block
              mt-6
              bg-[#F5F3F8]
              px-6
              py-3
              rounded-xl
              hover:bg-[#ECEAF5]
            "
          >
            View Resume
          </a>

        </div>

      )}

    </div>

  </div>
</>
  );
}

export default ResumeAnalyzer;
