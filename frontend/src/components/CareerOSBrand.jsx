import "../styles/careerBrand.css";

/** Exact approved PNGs. The CSS viewports display the symbol and wordmark
 * from their original artwork, keeping each crop's native aspect ratio. */
export default function CareerOSBrand({className="",symbolOnly=false}){
 return <span role="img" aria-label="CareerOS" className={"careeros-brand"+(symbolOnly?" careeros-brand-symbol-only":"")+(className?" "+className:"")}>
  <span className="careeros-brand-symbol" aria-hidden="true"/>
  {!symbolOnly&&<span className="careeros-brand-wordmark" aria-hidden="true"/>}
 </span>;
}

/** Readable text, separate from the logo's accessible image name. */
export function CareerOSTagline(){
 return <p className="careeros-auth-tagline">{"Built for What's Next."}</p>;
}
