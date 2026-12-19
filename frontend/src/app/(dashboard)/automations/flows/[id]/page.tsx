"use client";
import { useParams } from "next/navigation";
import { FlowEditor } from "@/components/automation/flow-editor";

export default function FlowPage(){const {id}=useParams<{id:string}>();return <FlowEditor key={id} id={id}/>;}
