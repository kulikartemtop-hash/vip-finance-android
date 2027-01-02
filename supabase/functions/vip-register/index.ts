import { register } from "./handler.ts";

function dictionary(name: string): Record<string,string> {
  try {
    const value = JSON.parse(Deno.env.get(name) ?? "{}");
    return Object.fromEntries(Object.entries(value).filter((entry): entry is [string, string] => typeof entry[1] === "string"));
  } catch { return {}; }
}
const publicKeys = [Deno.env.get("SUPABASE_ANON_KEY"), ...Object.values(dictionary("SUPABASE_PUBLISHABLE_KEYS"))]
  .filter((key): key is string => typeof key === "string" && key.length > 0);
const config = {
  baseUrl: Deno.env.get("SUPABASE_URL") ?? "",
  // Prefer the legacy service JWT when present for Auth Admin compatibility.
  adminKey: Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? dictionary("SUPABASE_SECRET_KEYS").default ?? "",
  publicKeys,
};

Deno.serve((request: Request) => register(request, config));
