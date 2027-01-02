import {CatalogPicker} from "./OpportunityInputControls.jsx";
import {MANUAL_TITLE_CHOICES,MANUAL_ORGANIZATION_CHOICES,manualLocationChoices,manualLabelSuggestions,manualLocationSuggestions,hasCustomOpportunityDetails} from "../../utils/opportunityManualQuality.js";

export function ManualOpportunityPicker({kind,label,value,onChange,issue}){
 const location=kind==="location";
 const choices=location?manualLocationChoices:kind==="company"?MANUAL_ORGANIZATION_CHOICES:MANUAL_TITLE_CHOICES;
 return <CatalogPicker label={label} value={value} onChange={onChange} choices={choices} suggestions={location?manualLocationSuggestions:manualLabelSuggestions} placeholder={location?"Select or type a location":kind==="company"?"Select or type a company":"Select or type a role"} issue={issue} displayOption={location?name=>name==="India"?"Anywhere in India":name:undefined} maxLength={150}/>;
}
export function ManualOpportunityConfirmation({values,onChange,error}){
 if(!hasCustomOpportunityDetails(values))return null;
 return <div className="rounded-xl border p-3 space-y-1"><label className="flex gap-2 items-start text-sm"><input type="checkbox" checked={values.manualMetadataConfirmed===true} onChange={e=>onChange("manualMetadataConfirmed",e.target.checked)}/><span>I confirm the custom title, company or location matches the actual opportunity.</span></label>{error&&<p role="alert" className="text-sm text-red-700">{error}</p>}</div>;
}
