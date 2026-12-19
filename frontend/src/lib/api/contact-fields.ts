"use client";
import { apiResult } from "./client";
import { apiMutation } from "./mutation";
export type FieldType = "text" | "number" | "date" | "dropdown";
export interface ContactField {
  id: string;
  name: string;
  key: string;
  type: FieldType;
  description: string | null;
  options: string[];
  createdAt: string;
}
export interface ContactVariable {
  key: string;
  label: string;
  group: string;
  type: string;
}
export interface ContactRecord {
  id: string;
  phone: string;
  firstName: string;
  lastName: string;
  fullName: string;
  email: string;
  country: string;
  values: Record<string, string>;
}
export const builtinFields = [
  {
    key: "first_name",
    name: "First name",
    description:
      "Their first name. Initially based on their WhatsApp display name.",
  },
  {
    key: "last_name",
    name: "Last name",
    description: "Their last name. You can correct it in Subscribers.",
  },
  {
    key: "full_name",
    name: "Full name",
    description:
      "Their first and last name together, with display name as fallback.",
  },
  {
    key: "email",
    name: "Email",
    description: "An email address entered for this contact.",
  },
  {
    key: "phone",
    name: "Phone number",
    description: "Their WhatsApp number, including country code.",
  },
  {
    key: "country",
    name: "Country",
    description:
      "Their country, when provided. Not inferred from their phone number.",
  },
];
export const loadFields = () =>
  apiResult<{ fields: ContactField[]; canManage: boolean }>(
    "/api/workspace/contact-fields",
  );
export const createField = (field: Omit<ContactField, "id" | "createdAt">) =>
  apiMutation<ContactField>("/api/workspace/contact-fields", "POST", field);
export const loadVariables = () =>
  apiResult<{ variables: ContactVariable[] }>("/api/workspace/variables");
export const loadContacts = (q = "") =>
  apiResult<{ contacts: ContactRecord[] }>(
    `/api/workspace/contacts?q=${encodeURIComponent(q)}`,
  );
export const saveContact = (
  contact: Omit<ContactRecord, "id" | "fullName">,
  id?: string,
) =>
  apiMutation<ContactRecord>(
    `/api/workspace/contacts${id ? `/${encodeURIComponent(id)}` : ""}`,
    id ? "PUT" : "POST",
    contact,
  );
