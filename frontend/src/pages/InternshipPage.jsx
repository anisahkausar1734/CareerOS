import { getIdentity } from "../services/session.js";
import { API_ORIGIN } from "../config/apiOrigin.js";
import { useEffect, useState } from "react";
import axios from "axios";
import Navbar from "../components/Navbar";

function InternshipPage() {
  const [data, setData] = useState(null);
  const [failed,setFailed]=useState(false);

  useEffect(() => {
    let active=true;
    const email=getIdentity("email");
    axios.get(`${API_ORIGIN}/api/internship/${encodeURIComponent(email)}`).then(({data})=>{if(active)setData(data)}).catch(()=>{if(active)setFailed(true)});
    return ()=>{active=false};
  }, []);

  if(failed)return <><Navbar/><p role="alert" className="p-6">Internship information is unavailable. Return to your plan and try again.</p></>;

  if (!data) {
    return (
      <>
        <Navbar />
        <h2 className="p-6">Loading...</h2>
      </>
    );
  }

  return (
    <>
      <Navbar />

      <div className="p-6 max-w-5xl mx-auto">

        <h1 className="text-3xl font-bold mb-6">
          Internship Readiness
        </h1>

        <div className="bg-green-100 p-5 rounded-lg shadow mb-6">
          <h2 className="text-xl font-semibold">
            Readiness Score
          </h2>

          <p className="text-5xl font-bold mt-3">
            {data.readinessScore}/100
          </p>
        </div>

        <div className="bg-white shadow rounded-lg p-5 mb-6">
          <h2 className="text-xl font-semibold">
            Status
          </h2>

          <p className="mt-2">
            {data.status}
          </p>
        </div>

        <div className="bg-white shadow rounded-lg p-5 mb-6">
          <h2 className="text-xl font-semibold mb-3">
            Strengths
          </h2>

          <ul className="list-disc ml-6">
            {data.strengths?.map((item, index) => (
              <li key={index}>{item}</li>
            ))}
          </ul>
        </div>

        <div className="bg-white shadow rounded-lg p-5">
          <h2 className="text-xl font-semibold mb-3">
            Weaknesses
          </h2>

          <ul className="list-disc ml-6">
            {data.weaknesses?.map((item, index) => (
              <li key={index}>{item}</li>
            ))}
          </ul>
        </div>

      </div>
    </>
  );
}

export default InternshipPage;
