import {test} from "node:test";
import assert from "node:assert/strict";
import worker from "./index.js";

const request=(path,method="GET",headers={},body)=>new Request("https://drive-backup.test"+path,{method,headers,body});
const now=()=>Math.floor(Date.now()/1000);
const claims={aud:"jarvis-test-client.apps.googleusercontent.com",sub:"123456789012345",email:"user@example.com",email_verified:"true",iss:"https://accounts.google.com",iat:String(now()-30),exp:String(now()+3600)};
const TOKEN_KEY="AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA";
const REFRESH_ENCRYPTED=await (async()=>{const raw=Buffer.from(TOKEN_KEY,"base64url");const key=await crypto.subtle.importKey("raw",raw,"AES-GCM",false,["encrypt"]);const iv=new Uint8Array(12).fill(7);const cipher=await crypto.subtle.encrypt({name:"AES-GCM",iv},key,new TextEncoder().encode("refresh-token"));return Buffer.from(iv).toString("base64url")+"."+Buffer.from(cipher).toString("base64url");})();
const envelope=()=>JSON.stringify({format:"jarvis-encrypted-backup",version:1,algorithm:"AES-256-GCM",kdf:"PBKDF2-HMAC-SHA256",iterations:310000,salt:"MDEyMzQ1Njc4OWFiY2RlZg",iv:"MDEyMzQ1Njc4OWFi",ciphertext:"MDEyMzQ1Njc4OWFiY2RlZg"});
function setup({connected=true}={}) {
 const writes=[],uploads=[];
 const db={prepare(sql){return {bind(...args){return {
  async run(){writes.push({sql,args});return {success:true};},
  async first(){if(sql.includes("SELECT encrypted_refresh_token")) return connected?{encrypted_refresh_token:REFRESH_ENCRYPTED,last_sync_at:null,last_drive_backup_at:null}:null;
   if(sql.includes("FROM drive_sessions")) return {google_sub:claims.sub,expires_at:Date.now()+60000};return null;},
  async all(){return {results:[]};}
 };}};}};
 const old=globalThis.fetch;
 globalThis.fetch=async(url,opts={})=>{
  const u=String(url);
  if(u.startsWith("https://oauth2.googleapis.com/tokeninfo")) return new Response(JSON.stringify(claims),{status:200});
  if(u==="https://oauth2.googleapis.com/token") return new Response(JSON.stringify({access_token:"drive-access"}),{status:200});
  if(u.startsWith("https://www.googleapis.com/drive/v3/files?q=")) return new Response(JSON.stringify({files:u.includes("fields=files(id)")?[{id:"file-123"}]:[]}),{status:200});
  if(u.startsWith("https://www.googleapis.com/upload/drive/v3/files?")) {uploads.push({url:u,body:opts.body});return new Response(JSON.stringify({id:"file-123"}),{status:200});}
  if(u.startsWith("https://www.googleapis.com/drive/v3/files/") && u.includes("alt=media")) return new Response(envelope(),{status:200});
  if(u==="https://oauth2.googleapis.com/revoke") return new Response("",{status:200});
  throw new Error("Unexpected fetch "+u);
 };
 return {env:{DB:db,GOOGLE_CLIENT_ID:claims.aud,GOOGLE_CLIENT_SECRET:"secret",TOKEN_ENCRYPTION_KEY:TOKEN_KEY,GOOGLE_REDIRECT_URI:"https://drive-backup.test/oauth/google/callback"},writes,uploads,restore(){globalThis.fetch=old;}};
}
test("health is public and staging-labelled",async()=>{const r=await worker.fetch(request("/health"),{});assert.equal(r.status,200);assert.equal((await r.json()).stage,"staging");assert.equal(r.headers.get("cache-control"),"no-store");});
test("rejects unauthenticated API calls",async()=>{const r=await worker.fetch(request("/v1/drive/status"),{});assert.equal(r.status,401);});
test("encrypted backup is uploaded directly to Drive without R2",async()=>{
 const m=setup();try{const r=await worker.fetch(request("/v1/backup","PUT",{authorization:"Bearer header.payload.signature","content-type":"application/json"},envelope()),m.env);
 assert.equal(r.status,200);assert.equal((await r.json()).status,"backup_uploaded_to_google_drive");assert.equal(m.uploads.length,1);assert.ok(m.uploads[0].body instanceof Uint8Array);assert.ok(!("BACKUPS" in m.env));assert.ok(m.writes.some(x=>x.sql.includes("last_drive_backup_at")));}finally{m.restore();}
});
test("rejects plaintext backup before contacting Drive",async()=>{
 const m=setup();try{const r=await worker.fetch(request("/v1/backup","PUT",{authorization:"Bearer header.payload.signature"},JSON.stringify({data:"plaintext"})),m.env);assert.equal(r.status,400);assert.equal(m.uploads.length,0);}finally{m.restore();}
});
test("rejects malformed encrypted envelope",async()=>{
 const m=setup();try{const bad=JSON.parse(envelope());bad.iv="bad!";const r=await worker.fetch(request("/v1/backup","PUT",{authorization:"Bearer header.payload.signature"},JSON.stringify(bad)),m.env);assert.equal(r.status,400);}finally{m.restore();}
});
test("rejects upload when Drive is not connected",async()=>{
 const m=setup({connected:false});try{const r=await worker.fetch(request("/v1/backup","PUT",{authorization:"Bearer header.payload.signature"},envelope()),m.env);assert.equal(r.status,409);assert.equal(m.uploads.length,0);}finally{m.restore();}
});
test("downloads encrypted backup directly from Drive",async()=>{
 const m=setup();try{const r=await worker.fetch(request("/v1/backup","GET",{authorization:"Bearer header.payload.signature"}),m.env);assert.equal(r.status,200);assert.equal((await r.json()).format,"jarvis-encrypted-backup");}finally{m.restore();}
});
test("disconnect revokes Google grant and invalidates JARVIS sessions without R2",async()=>{
 const m=setup();try{const r=await worker.fetch(request("/v1/drive/disconnect","POST",{authorization:"Bearer "+"A".repeat(43)}),m.env);assert.equal(r.status,200);assert.equal((await r.json()).backupRetainedInGoogleDrive,true);assert.ok(m.writes.some(x=>x.sql.includes("encrypted_refresh_token=NULL")));assert.ok(m.writes.some(x=>x.sql.includes("DELETE FROM drive_sessions")));assert.ok(!("BACKUPS" in m.env));}finally{m.restore();}
});
test("staging config contains D1 but no R2 or cron",async()=>{
 const fs=await import("node:fs/promises");const config=await fs.readFile(new URL("../wrangler.toml",import.meta.url),"utf8");assert.match(config,/\[\[d1_databases\]\]/);assert.doesNotMatch(config,/r2_buckets|crons\s*=/i);assert.match(config,/63877697-f7b4-4c44-ab30-4e7e95df35d1/);
});
test("OAuth D1 schema stores PKCE verifier",async()=>{
 const fs=await import("node:fs/promises");const schema=await fs.readFile(new URL("../migrations/0001_init.sql",import.meta.url),"utf8");assert.match(schema,/code_verifier TEXT NOT NULL/);
});
