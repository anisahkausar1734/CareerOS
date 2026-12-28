/** Curated familiar names only, not an exhaustive/current directory or hiring data.
 * Custom organization names remain valid and no external lookup is performed. */
export const REFINEMENT_ORGANIZATION_NAMES=Object.freeze([
 "Accenture","Adobe","Amazon","Apple","AMD","Atlassian","Google","Microsoft","IBM","Intel","NVIDIA","Oracle","SAP","Qualcomm","Cisco","Salesforce","ServiceNow","Samsung","Dell Technologies","HP","Hewlett Packard Enterprise","Arm","Red Hat","GitHub","GitLab","MongoDB","Databricks","Snowflake","Elastic","Cloudflare","MathWorks","Dassault Systèmes","Synopsys","Cadence","Texas Instruments","Broadcom","Micron Technology","NXP Semiconductors","STMicroelectronics",
 "Tata Consultancy Services (TCS)","Infosys","Wipro","HCLTech","Tech Mahindra","Cognizant","Capgemini","Zoho","Freshworks","Razorpay","PhonePe","Paytm","Flipkart","Swiggy","Zomato","MakeMyTrip","Dream11","Postman","BrowserStack","InMobi","Meesho","Ola Electric","Ather Energy","Tata Elxsi","Persistent Systems","Mphasis","L&T Technology Services","Birlasoft",
 "Larsen & Toubro (L&T)","Siemens","Bosch","ABB","Schneider Electric","Honeywell","GE Aerospace","Caterpillar","Cummins","Tata Motors","Mahindra & Mahindra","Maruti Suzuki","Toyota","Hyundai","Honda","Bajaj Auto","TVS Motor Company","Hero MotoCorp","Tata Steel","JSW Steel","Reliance Industries","Adani Group","Vedanta","Hindalco","Ultratech Cement","Bharat Heavy Electricals Limited (BHEL)","NTPC","Power Grid Corporation of India","Oil and Natural Gas Corporation (ONGC)","Indian Oil Corporation","Bharat Petroleum","Hindustan Petroleum","Indian Railways","Hindustan Unilever","ITC","Nestlé","Procter & Gamble","Dr. Reddy’s Laboratories","Cipla","Sun Pharma","Biocon","Lupin","Bharat Biotech","Serum Institute of India",
 "JPMorgan Chase","Goldman Sachs","Morgan Stanley","Bank of America","HSBC","Deutsche Bank","Barclays","Visa","Mastercard","HDFC Bank","ICICI Bank","State Bank of India","Axis Bank","Deloitte","EY","KPMG","PwC","McKinsey & Company","Boston Consulting Group",
 "Andhra University","Indian Institute of Science (IISc)","IIT Bombay","IIT Delhi","IIT Madras","IIT Kanpur","IIT Kharagpur","IIT Roorkee","IIT Hyderabad","IIT Guwahati","IIT Bhubaneswar","IIT Tirupati","IIT Gandhinagar","IIIT Hyderabad","IIIT Delhi","IIIT Allahabad","NIT Trichy","NIT Warangal","NIT Surathkal","NIT Rourkela","BITS Pilani","VIT","University of Hyderabad","Jawaharlal Nehru Technological University (JNTU)","Delhi University","Anna University","Indian Statistical Institute (ISI)","Tata Institute of Fundamental Research (TIFR)","Indian Institute of Science Education and Research (IISER)","International Centre for Theoretical Sciences (ICTS)","Indian Space Research Organisation (ISRO)","Council of Scientific and Industrial Research (CSIR)","CSIR-Centre for Cellular and Molecular Biology (CCMB)","CSIR-National Chemical Laboratory (NCL)","CSIR-National Physical Laboratory (NPL)","Indian Council of Medical Research (ICMR)","Indian Council of Agricultural Research (ICAR)","Bhabha Atomic Research Centre (BARC)","Centre for Development of Advanced Computing (C-DAC)","National Informatics Centre (NIC)","National Institute of Ocean Technology (NIOT)","Indian National Centre for Ocean Information Services (INCOIS)","CERN","NASA","European Space Agency (ESA)","MIT","Stanford University","Harvard University","University of Cambridge","University of Oxford","ETH Zurich","National University of Singapore (NUS)","Nanyang Technological University (NTU)"
]);
const key=value=>typeof value==="string"?value.trim().toLocaleLowerCase("en").replace(/\s+/g," "):"";
export function suggestRefinementOrganizations(query,limit=10){
 const q=key(query);
 if(!q||!Number.isInteger(limit)||limit<=0)return [];
 const starts=[],word=[],contains=[];
 for(const title of REFINEMENT_ORGANIZATION_NAMES){
  const candidate=key(title);
  if(candidate.startsWith(q))starts.push(title);
  else if(candidate.split(/[\s/()&.-]+/).some(token=>token.startsWith(q)))word.push(title);
  else if(q.length>=3&&candidate.includes(q))contains.push(title);
 }
 return [...starts,...word,...contains].slice(0,Math.min(12,limit));
}
