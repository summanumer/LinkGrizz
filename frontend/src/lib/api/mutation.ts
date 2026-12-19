"use client";
import { apiResult } from "./client";

/** Session-bound writes share Java CSRF preparation; credentials never leave this origin. */
export async function apiMutation<T>(path:string,method:"POST"|"PUT"|"PATCH",body:unknown) {
  const csrf=await apiResult<{token:string;headerName:string}>("/api/auth/csrf");
  if(csrf.error)return {data:null,error:csrf.error};
  if(!csrf.data?.token||!["X-XSRF-TOKEN","X-CSRF-TOKEN"].includes(csrf.data.headerName))
    return {data:null,error:{status:502,message:"Unable to prepare this request. Reload and try again."}};
  return apiResult<T>(path,{method,headers:{[csrf.data.headerName]:csrf.data.token},body:JSON.stringify(body)});
}
