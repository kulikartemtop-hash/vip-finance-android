import test from "node:test";
import assert from "node:assert/strict";
import { register } from "./handler.ts";

const cfg = { baseUrl: "https://example.invalid", publicKeys: ["sb_publishable_fake", "anon-legacy"], adminKey: "server-only-placeholder-for-testing" };
const input = { registrationToken: "a1234567-1234-4234-8abc-123456789012", password: "A unique test phrase!" };
function req(body: unknown = input, headers: HeadersInit = {}): Request {
  return new Request("https://example.invalid/functions/v1/vip-register", {
    method: "POST",
    body: JSON.stringify(body),
    headers: { "content-type": "application/json", apikey: cfg.publicKeys[0], ...headers },
  });
}
function json(value: unknown, status=200) { return Response.json(value, { status }); }

function mock() {
  let alias = "";
  let password = "";
  let createdId = "";
  let calls: {path:string; key:string|null; body:unknown}[] = [];
  let allowed: unknown = true;
  let mode = "normal";
  const transport: typeof fetch = async (target, init) => {
    const url = new URL(target instanceof Request ? target.url : target.toString());
    const headers = new Headers(init?.headers);
    const payload = JSON.parse(String(init?.body)) as Record<string,unknown>;
    calls.push({path:url.pathname + url.search, key:headers.get("apikey"), body:payload});
    if (url.pathname === "/rest/v1/rpc/vip_identity_registration_limit") {
      assert.equal(headers.get("apikey"), cfg.adminKey);
      assert.match(String(payload.p_client_hash), /^[a-f0-9]{64}$/);
      return mode === "limit-failure" ? json({},500) : json(allowed);
    }
    if (url.pathname === "/auth/v1/admin/users") {
      assert.equal(headers.get("apikey"),cfg.adminKey);
      assert.equal(payload.email_confirm,true);
      assert.equal(Object.keys(payload).sort().join(","),"app_metadata,email,email_confirm,password");
      if (mode === "admin-failure") return json({message:"never disclose provider details"},500);
      if (alias) return json({error_code:"email_exists"},422);
      alias=String(payload.email);
      createdId=alias.split("@")[0];
      password=String(payload.password);
      assert.equal((payload.app_metadata as Record<string,unknown>).vip_account_id,createdId);
      return json({id:"auth-id",email:alias},201);
    }
    if (url.pathname === "/auth/v1/token") {
      assert.equal(headers.get("apikey"),cfg.publicKeys[0]);
      if (payload.email === alias && payload.password === password) return json({
        access_token:"temporary-token",
        refresh_token:"temporary-refresh",
        user:{email:alias,app_metadata:{vip_account_id:mode === "wrong-metadata" ? "wrong" : createdId}},
      });
      return json({error:"invalid_grant"},400);
    }
    if (url.pathname === "/auth/v1/logout") {
      assert.equal(headers.get("authorization"),"Bearer temporary-token");
      assert.equal(url.searchParams.get("scope"),"local");
      return new Response(null,{status:204});
    }
    throw new Error("unexpected request");
  };
  return {transport,calls,setAllowed(v:unknown){allowed=v;},setMode(v:string){mode=v;}};
}

test("creates confirmed alias, returns only opaque ID, and supports same request retry", async()=>{
  const m=mock();
  const first=await register(req(),cfg,m.transport);
  assert.equal(first.status,201);
  assert.equal(first.headers.get("cache-control"),"no-store");
  const one=await first.json();
  assert.match(one.accountId,/^[a-f0-9]{32}$/);
  assert.deepEqual(Object.keys(one),["accountId"]);
  const again=await register(req(),cfg,m.transport);
  assert.equal(again.status,201);
  assert.deepEqual(await again.json(),one);
  assert.equal(m.calls.at(-1)?.path,"/auth/v1/logout?scope=local");
});

test("different UUID creates independent ID even for same password",async()=>{
  const a=await register(req(),cfg,mock().transport);
  const b=await register(req({...input,registrationToken:"b1234567-1234-4234-8abc-123456789012"}),cfg,mock().transport);
  assert.notEqual((await a.json()).accountId,(await b.json()).accountId);
});
test("duplicate without correct password or app metadata must fail",async()=>{
  const m=mock();
  assert.equal((await register(req(),cfg,m.transport)).status,201);
  const wrong=await register(req({...input,password:"Wrong test password!"}),cfg,m.transport);
  assert.equal(wrong.status,503);
  assert.deepEqual(await wrong.json(),{error:"registration_unavailable"});
  m.setMode("wrong-metadata");
  assert.equal((await register(req(),cfg,m.transport)).status,503);
});
test("validations do not call upstream services", async()=>{
  const m=mock();
  for(const body of [null,[],{}, {...input, password:"short"}, {...input,password:"abcdefghijk"}, {...input,password:"🥲".repeat(19)}, {...input,password:"A long control\u0000pass"}, {...input,registrationToken:"not-a-uuid"},{...input,email:"real@example.com"}]){
    assert.equal((await register(req(body),cfg,m.transport)).status,400);
  }
  assert.equal((await register(req(input,{apikey:"incorrect"}),cfg,m.transport)).status,401);
  assert.equal((await register(req(input,{"content-type":"text/plain"}),cfg,m.transport)).status,400);
  assert.equal((await register(new Request("https://example.invalid/"),cfg,m.transport)).status,405);
  const huge= new Request("https://example.invalid/",{
    method:"POST", headers:{apikey:cfg.publicKeys[0],"content-type":"application/json"},
    body:JSON.stringify({...input,password:"a".repeat(4096)}),
  });
  assert.equal((await register(huge,cfg,m.transport)).status,400);
  assert.deepEqual(m.calls,[]);
});
test("quota and network failures are fail-closed and sanitized",async()=>{
  const m=mock();
  m.setAllowed(false);
  const limited=await register(req(),cfg,m.transport);
  assert.equal(limited.status,429);
  assert.equal(limited.headers.get("retry-after"),"3600");
  assert.deepEqual(await limited.json(),{error:"rate_limited"});
  assert.equal(m.calls.length,1);
  m.setAllowed("true");
  assert.equal((await register(req(),cfg,m.transport)).status,503);
  assert.equal(m.calls.length,2);
  m.setAllowed(true); m.setMode("limit-failure");
  assert.equal((await register(req(),cfg,m.transport)).status,503);
  assert.equal(m.calls.length,3);
  m.setMode("admin-failure");
  const unavailable=await register(req(),cfg,m.transport);
  assert.deepEqual(await unavailable.json(),{error:"registration_unavailable"});
  const thrown=await register(req(),cfg,async()=>{throw new Error("secret upstream error")});
  assert.deepEqual(await thrown.json(),{error:"registration_unavailable"});
});
