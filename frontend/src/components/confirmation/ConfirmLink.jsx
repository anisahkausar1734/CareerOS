import {Link,useNavigate} from "react-router-dom";
import {useConfirmation} from "./useConfirmation.js";

/** Prevent Router's synchronous navigation before waiting for consent. */
export default function ConfirmLink({confirmation,onClick,to,state,replace,relative,preventScrollReset,viewTransition,...rest}){
 const ask=useConfirmation(),navigate=useNavigate();
 async function click(event){
  onClick?.(event);
  if(event.defaultPrevented||!confirmation)return;
  // Opening a separate tab leaves the current draft untouched.
  if(event.button!==0||event.ctrlKey||event.metaKey||event.shiftKey||event.altKey||rest.target&&rest.target!=="_self")return;
  event.preventDefault();
  if(await ask(confirmation))navigate(to,{state,replace,relative,preventScrollReset,viewTransition});
 }
 return <Link {...rest} to={to} state={state} replace={replace} relative={relative} preventScrollReset={preventScrollReset} viewTransition={viewTransition} onClick={click}/>;
}
