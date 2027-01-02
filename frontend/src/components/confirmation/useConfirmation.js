import {useCallback,useEffect,useRef} from "react";
import {useLocation} from "react-router-dom";
import {openCareerDialog} from "./openCareerDialog.js";

/** Route- and component-owned confirmations resolve false if the original action is stale. */
export function useConfirmation(){
 const location=useLocation();
 const operation=useRef(null),mounted=useRef(true);
 useEffect(()=>{
  mounted.current=true;
  return()=>{mounted.current=false;operation.current?.abort();operation.current=null;};
 },[location.key]);
 return useCallback(async input=>{
  if(!mounted.current||operation.current)return false;
  const ctrl=new AbortController();operation.current=ctrl;
  try{
   const result=await openCareerDialog(input,{signal:ctrl.signal});
   return result&&mounted.current&&!ctrl.signal.aborted;
  }finally{
   if(operation.current===ctrl)operation.current=null;
  }
 },[]);
}
export default useConfirmation;
