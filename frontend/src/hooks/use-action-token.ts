"use client";
import {useSyncExternalStore} from "react";
const subscribe=(change:()=>void)=>{window.addEventListener("hashchange",change);return()=>window.removeEventListener("hashchange",change);};
// Fragments are not sent to Next/Java access logs or in HTTP requests.
export function useActionToken(){return useSyncExternalStore(subscribe,()=>new URLSearchParams(window.location.hash.slice(1)).get("token")??"",()=>"");}
