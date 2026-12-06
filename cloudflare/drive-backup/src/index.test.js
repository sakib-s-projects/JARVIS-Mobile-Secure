import {test} from "node:test";
import assert from "node:assert/strict";
import worker from "./index.js";

const request=(path,method="GET",headers={},body)=>new Request("https://drive-backup.test"+path,{method,headers,body});
const claims=(overrides={})=>({
  aud:"jarvis-test-client.apps.googleusercontent.com",
  sub:"google-user-123",
  email:"user@example.com",
  email_verified:"true",
  iss:"https://accounts.google.com",
  iat:String(Math.floor(Date.now()/1000)-30),
  exp:String(Math.floor(Date.now()/1000)+3600),
  ...overrides
});
function mockEnv(tokenClaims) {
  const stored=[];
  const db={prepare(sql){return {bind(...args){return {
    async run(){return {success:true};},
    async first(){return {encrypted_refresh_token:null,last_sync_at:null,last_drive_backup_at:null};},
    async all(){return {results:[]};}
  };}};}};
  return {
    env:{GOOGLE_CLIENT_ID:"jarvis-test-client.apps.googleusercontent.com",DB:db,
      BACKUPS:{async put(key,value,options){stored.push({key,bytes:value,options});},async get(){return null;}}},
    stored,
    installFetch(){const original=globalThis.fetch;globalThis.fetch=async url=>{
      if(String(url).startsWith("https://oauth2.googleapis.com/tokeninfo")) return new Response(JSON.stringify(tokenClaims),{status:200});
      throw new Error("Unexpected external request in unit test");
    };return ()=>{globalThis.fetch=original;};}
  };
}
const validEnvelope=()=>JSON.stringify({
  format:"jarvis-encrypted-backup",version:1,algorithm:"AES-256-GCM",
  kdf:"PBKDF2-HMAC-SHA256",iterations:310000,
  salt:"MDEyMzQ1Njc4OWFiY2RlZg",iv:"MDEyMzQ1Njc4OWFi",ciphertext:"MDEyMzQ1Njc4OWFiY2RlZg"
});

test("health is public, staging-labelled and non-cacheable",async()=>{
 const r=await worker.fetch(request("/health"),{});
 assert.equal(r.status,200);
 assert.deepEqual(await r.json(),{status:"ok",service:"jarvis-drive-backup",stage:"staging"});
 assert.equal(r.headers.get("cache-control"),"no-store");
});
test("rejects API calls without Google identity",async()=>{
 const r=await worker.fetch(request("/v1/drive/status"),{});
 assert.equal(r.status,401); assert.equal((await r.json()).error,"GOOGLE_IDENTITY_REQUIRED");
});
test("rejects an ID token with an untrusted issuer",async()=>{
 const m=mockEnv(claims({iss:"attacker.example"})), restore=m.installFetch();
 try {
  const r=await worker.fetch(request("/v1/drive/status","GET",{authorization:"Bearer fake"}),m.env);
  assert.equal(r.status,401);
 } finally {restore();}
});
test("rejects expired Google ID tokens",async()=>{
 const m=mockEnv(claims({exp:String(Math.floor(Date.now()/1000)-1)})), restore=m.installFetch();
 try {
  const r=await worker.fetch(request("/v1/drive/status","GET",{authorization:"Bearer fake"}),m.env);
  assert.equal(r.status,401);
 } finally {restore();}
});
test("rejects plaintext or legacy unencrypted backup payloads",async()=>{
 const m=mockEnv(claims()), restore=m.installFetch();
 try {
  const r=await worker.fetch(request("/v1/backup","PUT",{authorization:"Bearer fake","content-type":"application/json"},JSON.stringify({format:"jarvis-assistant-backup",data:{}})),m.env);
  assert.equal(r.status,400);
  assert.equal((await r.json()).error,"BACKUP_MUST_BE_CLIENT_ENCRYPTED");
  assert.equal(m.stored.length,0);
 } finally {restore();}
});
test("accepts only a structurally valid client-encrypted envelope",async()=>{
 const m=mockEnv(claims()), restore=m.installFetch();
 try {
  const r=await worker.fetch(request("/v1/backup","PUT",{authorization:"Bearer fake","content-type":"application/json"},validEnvelope()),m.env);
  assert.equal(r.status,200);
  assert.equal((await r.json()).status,"synced_encrypted_blob");
  assert.equal(m.stored.length,1);
  assert.equal(m.stored[0].key,"pending/google-user-123");
  assert.equal(m.stored[0].options.customMetadata.googleSub,"google-user-123");
 } finally {restore();}
});

test("rejects an envelope with a weaker or unknown KDF configuration",async()=>{
 const m=mockEnv(claims()), restore=m.installFetch();
 try {
  const bad=JSON.parse(validEnvelope()); bad.iterations=1000;
  const r=await worker.fetch(request("/v1/backup","PUT",{authorization:"Bearer fake","content-type":"application/json"},JSON.stringify(bad)),m.env);
  assert.equal(r.status,400);
  assert.equal((await r.json()).error,"BACKUP_MUST_BE_CLIENT_ENCRYPTED");
  assert.equal(m.stored.length,0);
 } finally {restore();}
});
test("rejects malformed IV, salt and ciphertext encodings",async()=>{
 const m=mockEnv(claims()), restore=m.installFetch();
 try {
  const bad=JSON.parse(validEnvelope()); bad.iv="not base64!";
  const r=await worker.fetch(request("/v1/backup","PUT",{authorization:"Bearer fake","content-type":"application/json"},JSON.stringify(bad)),m.env);
  assert.equal(r.status,400);
  assert.equal((await r.json()).error,"BACKUP_ENVELOPE_INVALID");
  assert.equal(m.stored.length,0);
 } finally {restore();}
});
test("rejects oversized declared request bodies before reading them",async()=>{
 const m=mockEnv(claims()), restore=m.installFetch();
 try {
  const r=await worker.fetch(request("/v1/backup","PUT",{authorization:"Bearer fake","content-length":String(26*1024*1024)},validEnvelope()),m.env);
  assert.equal(r.status,413);
  assert.equal(m.stored.length,0);
 } finally {restore();}
});
test("scheduled backup cron is declared for Bangladesh 02:00",async()=>{
 const fs=await import("node:fs/promises");
 const config=await fs.readFile(new URL("../wrangler.toml",import.meta.url),"utf8");
 assert.match(config,/crons\s*=\s*\["0 20 \* \* \*"\]/);
});

test("scheduled Drive upload uses valid multipart CRLF framing and encrypted refresh token",async()=>{
 const keyBytes=crypto.getRandomValues(new Uint8Array(32));
 const key=await crypto.subtle.importKey("raw",keyBytes,"AES-GCM",false,["encrypt"]);
 const iv=crypto.getRandomValues(new Uint8Array(12));
 const encrypted=await crypto.subtle.encrypt({name:"AES-GCM",iv},key,new TextEncoder().encode("refresh-token"));
 const encode=b=>Buffer.from(b).toString("base64url");
 const tokenCipher=encode(iv)+"."+encode(encrypted);
 const tokenEncryptionKey=encode(keyBytes);
 const backup=new TextEncoder().encode(validEnvelope());
 const db={prepare(sql){return {
   async all(){return {results:[{google_sub:"google-user-123"}]};},
   bind(){return {
     async first(){return {encrypted_refresh_token:tokenCipher};},
     async run(){return {success:true};}
   };}
 };}};
 const env={DB:db,BACKUPS:{async get(){return {async arrayBuffer(){return backup.buffer.slice(backup.byteOffset,backup.byteOffset+backup.byteLength);}};}},
   GOOGLE_CLIENT_ID:"jarvis-test-client.apps.googleusercontent.com",
   GOOGLE_CLIENT_SECRET:"test-secret",TOKEN_ENCRYPTION_KEY:tokenEncryptionKey};
 const original=globalThis.fetch; let multipart="";
 globalThis.fetch=async(url,options={})=>{
   const target=String(url);
   if(target==="https://oauth2.googleapis.com/token") return new Response(JSON.stringify({access_token:"access-token"}),{status:200});
   if(target.startsWith("https://www.googleapis.com/drive/v3/files?q=")) return new Response(JSON.stringify({files:[]}),{status:200});
   if(target.startsWith("https://www.googleapis.com/upload/drive/v3/files?")) {
     multipart=new TextDecoder().decode(options.body);
   assert.ok(multipart.includes("\r\nContent-Type: application/json"));
   assert.ok(multipart.includes("\r\nContent-Type: application/octet-stream"));
   assert.ok(!multipart.includes("\\r\\n"));
   assert.ok(multipart.includes("jarvisBackup"));
     return new Response(JSON.stringify({id:"drive-file-1"}),{status:200});
   }
   throw new Error("Unexpected request in cron test: "+target);
 };
 try {
   await worker.scheduled({},env);
 } finally {globalThis.fetch=original;}
});


test("exchanges a verified Google ID token for a hashed 30-day JARVIS session",async()=>{
 const m=mockEnv(claims()), restore=m.installFetch();
 const inserts=[];
 m.env.DB={prepare(sql){return {bind(...args){return {
   async run(){if(sql.includes("INSERT INTO drive_sessions")) inserts.push(args);return {success:true};},
   async first(){return null;},
   async all(){return {results:[]};}
 };}};}};
 try {
   const r=await worker.fetch(request("/v1/session","POST",{authorization:"Bearer fake"}),m.env);
   assert.equal(r.status,201);
   const body=await r.json();
   assert.match(body.sessionToken,/^[A-Za-z0-9_-]{43}$/);
   assert.ok(body.expiresAt>Date.now()+29*24*60*60*1000);
   assert.equal(inserts.length,1);
   assert.notEqual(inserts[0][0],body.sessionToken);
   assert.equal(inserts[0][1],"google-user-123");
 } finally {restore();}
});
