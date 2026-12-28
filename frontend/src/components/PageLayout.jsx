import "../styles/featurePageLayout.css";

/** Presentation only. All navigation, authorization and actions remain owned by the feature. */
export function PageShell({children,className="",contentClassName=""}){
 return <main className={"career-workspace "+className}><div className={"career-content career-feature-content "+contentClassName}>{children}</div></main>;
}
export function PageActions({children,className=""}){
 return <div className={"career-page-actions "+className}>{children}</div>;
}
export function PageHeader({icon:Icon,title,description,actions,className="",headingId,headingTabIndex,headingRef}){
 return <header className={"career-feature-header "+className}>
  <div className="career-feature-heading">
   {Icon&&<span className="career-feature-icon" aria-hidden="true"><Icon size={24} strokeWidth={1.8}/></span>}
   <div className="career-feature-heading-copy"><h1 ref={headingRef} id={headingId} tabIndex={headingTabIndex}>{title}</h1>{description&&<p>{description}</p>}</div>
  </div>
  {actions&&<PageActions>{actions}</PageActions>}
 </header>;
}
/** Existing button/link handlers, role and keyboard semantics are passed through. */
export function FeatureTabs({as:Tag="nav",className="",children,...props}){
 return <Tag className={"career-feature-tabs "+className} {...props}>{children}</Tag>;
}
export function ContextBar({children,className="",...props}){
 return <section className={"career-feature-context "+className} {...props}>{children}</section>;
}
