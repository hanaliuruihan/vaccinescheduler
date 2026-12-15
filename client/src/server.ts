export type Role = "patient" | "caregiver";
export type User = { role: Role; username: string };
export type Vaccine = { name: string; doses: number };
export type Appointment = { id: number; date: string; vaccine: string; contact: string };

export class ApiError extends Error {
  constructor(public status: number, message: string) { super(message); }
}

export async function api<T = void>(path: string, body?: object): Promise<T> {
  const response = await fetch("/api/" + path, body ? {
    method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(body)
  } : { cache: "no-store" });
  const text = await response.text();
  if (!response.ok) {
    throw new ApiError(response.status, response.headers.get("content-type")?.includes("text/plain") && text
      ? text : "Request failed. Check your input and the local server.");
  }
  return text ? JSON.parse(text) : (null as T);
}

