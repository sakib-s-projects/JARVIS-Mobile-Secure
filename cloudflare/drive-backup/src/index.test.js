import {test} from "node:test";
import assert from "node:assert/strict";
import worker from "./index.js";

const request=(path,method="GET",headers={},body)=>new Request("https://drive-backup.test"+path,{method,headers,body});
const nowSeconds=()=>Math.floor(Date.now()/1000);
const claims=(overrides={})=>({
  aud:"jarvis-test-client.apps.googleusercontent.com",
  sub:"123456789012345",
  email:"user@example.com",
  email_verified:"true",
  iss:"https://accounts.google.com",
  iat:String(nowSeconds()-30),
  exp:String(nowSeconds()+3600),
  ...overrides
});
const b64url=bytes=>Buffer.from(bytes).toString("base64url");
const validEnvelope=()=>JSON.stringify({
  format:"jarvis-encrypted-backup",version:1,algorithm:"AES-256-GCM",
  kdf:"PBKDF2-HMAC-SHA256",iterations:310000,
  salt:"MDEyMzQ1Njc4OWFiY2RlZg",iv:"MDEyMzQ1Njc4OWFi",ciphertext:"MDEyMzQ1Njc4OWFiY2RlZg"
});
async function hashToken(token) {
  return b64url(await crypto.subtle.digest("SHA-256",new TextEncoder().encode(token)));
}
async function encryptedRefreshToken(value="refresh-token") {
  const keyBytes=crypto.getRandomValues(new Uint8Array(32));
  const key=await crypto.subtle.importKey("raw",keyBytes,"AES-GCM",false,["encrypt"]);
  const iv=crypto.getRandomValues(new Uint8Array(12));
  const cipher=await crypto.subtle.encrypt({name:"AES-GCM",iv},key,new TextEncoder().encode(value));
  return {key:b64url(keyBytes),cipher:b64url(iv)+"."+b64url(cipher)};
}
async function decryptFixture(keyText, encrypted) {
  const [ivText,cipherText]=encrypted.split(".");
  const key=await crypto.subtle.importKey("raw",Buffer.from(keyText,"base64url"),"AES-GCM",false,["decrypt"]);
  const plain=await crypto.subtle.decrypt({name:"AES-GCM",iv:Buffer.from(ivText,"base64url")},
    key,Buffer.from(cipherText,"base64url"));
  return new TextDecoder().decode(plain);
}
function mockEnv(tokenClaims=claims()) {
  const stored=[], deleted=[];
  const db={prepare(sql){return {bind(...args){return {
    async run(){return {success:true};},
    async first(){return {encrypted_refresh_token:"encrypted-refresh-token",disconnect_cleanup_pending:0,last_sync_at:null,last_drive_backup_at:null};},
    async all(){return {results:[]};}
  };}};}};
  return {
    env:{GOOGLE_CLIENT_ID:"jarvis-test-client.apps.googleusercontent.com",DB:db,
      BACKUPS:{
        async put(key,value,options){stored.push({key,bytes:value,options});},
        async get(){return null;},
        async delete(key){deleted.push(key);}
      }},
    stored,deleted,
    installFetch(){const original=globalThis.fetch;globalThis.fetch=async url=>{
      if(String(url).startsWith("https://oauth2.googleapis.com/tokeninfo"))
        return new Response(JSON.stringify(tokenClaims),{status:200});
      throw new Error("Unexpected external request in unit test");
    };return ()=>{globalThis.fetch=original;};}
  };
}

test("health is public, staging-labelled and non-cacheable",async()=>{
 const r=await worker.fetch(request("/health"),{});
 assert.equal(r.status,200);
 assert.deepEqual(await r.json(),{status:"ok",service:"jarvis-drive-backup",stage:"staging"});
 assert.equal(r.headers.get("cache-control"),"no-store");
});
test("rejects API calls without Google identity",async()=>{
 const r=await worker.fetch(request("/v1/drive/status"),{});
 assert.equal(r.status,401);
 assert.equal((await r.json()).error,"GOOGLE_IDENTITY_REQUIRED");
});
for (const [name,override] of [
 ["wrong issuer",{iss:"attacker.example"}],
 ["wrong audience",{aud:"attacker-client"}],
 ["unverified email",{email_verified:"false"}],
 ["expired ID token",{exp:String(nowSeconds()-1)}],
 ["future-issued ID token",{iat:String(nowSeconds()+120)}],
 ["stale ID token",{iat:String(nowSeconds()-7200)}],
 ["malformed Google subject",{sub:"not-a-google-sub"}]
]) {
 test("rejects Google identity with "+name,async()=>{
  const m=mockEnv(claims(override)),restore=m.installFetch();
  try {
   const r=await worker.fetch(request("/v1/drive/status","GET",{authorization:"Bearer header.payload.signature"}),m.env);
   assert.equal(r.status,401);
  } finally {restore();}
 });
}
test("rejects plaintext or legacy unencrypted backup payloads",async()=>{
 const m=mockEnv(),restore=m.installFetch();
 try {
  const r=await worker.fetch(request("/v1/backup","PUT",{authorization:"Bearer header.payload.signature","content-type":"application/json"},JSON.stringify({format:"jarvis-assistant-backup",data:{}})),m.env);
  assert.equal(r.status,400);
  assert.equal((await r.json()).error,"BACKUP_MUST_BE_CLIENT_ENCRYPTED");
  assert.equal(m.stored.length,0);
 } finally {restore();}
});
test("accepts only a structurally valid client-encrypted envelope and scopes its R2 key to the Google subject",async()=>{
 const m=mockEnv(),restore=m.installFetch();
 try {
  const r=await worker.fetch(request("/v1/backup","PUT",{authorization:"Bearer header.payload.signature","content-type":"application/json"},validEnvelope()),m.env);
  assert.equal(r.status,200);
  assert.equal((await r.json()).status,"synced_encrypted_blob");
  assert.equal(m.stored.length,1);
  assert.equal(m.stored[0].key,"pending/123456789012345");
  assert.equal(m.stored[0].options.customMetadata.googleSub,"123456789012345");
 } finally {restore();}
});
test("refuses new uploads after Drive has been disconnected",async()=>{
 const m=mockEnv(),restore=m.installFetch();
 m.env.DB={prepare(sql){return {bind(){return {
   async first(){if(sql.includes("SELECT encrypted_refresh_token,disconnect_cleanup_pending")) return {encrypted_refresh_token:null,disconnect_cleanup_pending:0};return null;},
   async run(){return {success:true};},async all(){return {results:[]};}
 };}};}};
 try {
  const r=await worker.fetch(request("/v1/backup","PUT",{authorization:"Bearer header.payload.signature"},validEnvelope()),m.env);
  assert.equal(r.status,409);
  assert.equal((await r.json()).error,"DRIVE_NOT_CONNECTED");
  assert.equal(m.stored.length,0);
 } finally {restore();}
});
test("rejects an envelope with a weaker or unknown KDF configuration",async()=>{
 const m=mockEnv(),restore=m.installFetch();
 try {
  const bad=JSON.parse(validEnvelope()); bad.iterations=1000;
  const r=await worker.fetch(request("/v1/backup","PUT",{authorization:"Bearer header.payload.signature"},JSON.stringify(bad)),m.env);
  assert.equal(r.status,400);
  assert.equal(m.stored.length,0);
 } finally {restore();}
});
test("rejects malformed IV, salt and ciphertext encodings",async()=>{
 const m=mockEnv(),restore=m.installFetch();
 try {
  for(const field of ["iv","salt","ciphertext"]) {
   const bad=JSON.parse(validEnvelope()); bad[field]="not base64!";
   const r=await worker.fetch(request("/v1/backup","PUT",{authorization:"Bearer header.payload.signature"},JSON.stringify(bad)),m.env);
   assert.equal(r.status,400,field);
  }
  assert.equal(m.stored.length,0);
 } finally {restore();}
});
test("rejects oversized declared request bodies before reading them",async()=>{
 const m=mockEnv(),restore=m.installFetch();
 try {
  const r=await worker.fetch(request("/v1/backup","PUT",{authorization:"Bearer header.payload.signature","content-length":String(26*1024*1024)},validEnvelope()),m.env);
  assert.equal(r.status,413);
  assert.equal(m.stored.length,0);
 } finally {restore();}
});
test("scheduled backup cron is declared for Bangladesh 02:00",async()=>{
 const fs=await import("node:fs/promises");
 const config=await fs.readFile(new URL("../wrangler.toml",import.meta.url),"utf8");
 assert.match(config,/crons\s*=\s*\["0 20 \* \* \*"\]/);
});
test("scheduled Drive upload uses valid multipart framing and encrypted refresh token",async()=>{
 const token=await encryptedRefreshToken();
 const backup=new TextEncoder().encode(validEnvelope());
 const updates=[];
 const db={prepare(sql){return {
   async all(){return sql.includes("disconnect_cleanup_pending=1") ? {results:[]} : {results:[{google_sub:"123456789012345"}]};},
   bind(...args){return {
     async first(){return {encrypted_refresh_token:token.cipher};},
     async run(){updates.push({sql,args});return {success:true};}
   };}
 };}};
 const env={DB:db,BACKUPS:{async get(){return {async arrayBuffer(){return backup.buffer.slice(backup.byteOffset,backup.byteOffset+backup.byteLength);}};}},
   GOOGLE_CLIENT_ID:"jarvis-test-client.apps.googleusercontent.com",
   GOOGLE_CLIENT_SECRET:"test-secret",TOKEN_ENCRYPTION_KEY:token.key};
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
   assert.equal(updates.length,1);
   assert.match(updates[0].sql,/last_drive_backup_at/);
 } finally {globalThis.fetch=original;}
});
test("Drive cron does not mark a backup complete when Google Drive upload fails",async()=>{
 const token=await encryptedRefreshToken(), backup=new TextEncoder().encode(validEnvelope());
 const updates=[];
 const db={prepare(sql){return {
   async all(){return sql.includes("disconnect_cleanup_pending=1") ? {results:[]} : {results:[{google_sub:"123456789012345"}]};},
   bind(){return {
     async first(){return {encrypted_refresh_token:token.cipher};},
     async run(){updates.push(sql);return {success:true};}
   };}
 };}};
 const env={DB:db,BACKUPS:{async get(){return {async arrayBuffer(){return backup.buffer.slice(backup.byteOffset,backup.byteOffset+backup.byteLength);}};}},
   GOOGLE_CLIENT_ID:"jarvis-test-client.apps.googleusercontent.com",GOOGLE_CLIENT_SECRET:"test-secret",TOKEN_ENCRYPTION_KEY:token.key};
 const original=globalThis.fetch;
 globalThis.fetch=async url=>{
   if(String(url)==="https://oauth2.googleapis.com/token") return new Response(JSON.stringify({access_token:"access-token"}),{status:200});
   if(String(url).startsWith("https://www.googleapis.com/drive/v3/files?q=")) return new Response("unavailable",{status:503});
   throw new Error("Unexpected request");
 };
 try {
   await worker.scheduled({},env);
   assert.equal(updates.length,0);
 } finally {globalThis.fetch=original;}
});
test("creates a random 30-day JARVIS session and stores only its SHA-256 hash",async()=>{
 const m=mockEnv(),restore=m.installFetch(),inserts=[];
 m.env.DB={prepare(sql){return {bind(...args){return {
   async run(){if(sql.includes("INSERT INTO drive_sessions")) inserts.push(args);return {success:true};},
   async first(){return null;},async all(){return {results:[]};}
 };}};}};
 try {
   const r=await worker.fetch(request("/v1/session","POST",{authorization:"Bearer header.payload.signature"}),m.env);
   assert.equal(r.status,201);
   const body=await r.json();
   assert.match(body.sessionToken,/^[A-Za-z0-9_-]{43}$/);
   assert.ok(body.expiresAt>Date.now()+29*24*60*60*1000);
   assert.equal(inserts.length,1);
   assert.equal(inserts[0][0],await hashToken(body.sessionToken));
   assert.notEqual(inserts[0][0],body.sessionToken);
   assert.equal(inserts[0][1],"123456789012345");
 } finally {restore();}
});
test("rejects an expired JARVIS session",async()=>{
 const token="A".repeat(43),hash=await hashToken(token);
 const m=mockEnv(),original=globalThis.fetch;
 m.env.DB={prepare(sql){return {bind(...args){return {
   async first(){if(sql.includes("FROM drive_sessions")) return {google_sub:"123456789012345",expires_at:Date.now()-1};return null;},
   async run(){return {success:true};},async all(){return {results:[]};}
 };}};}};
 globalThis.fetch=async()=>{throw new Error("Opaque JARVIS session tokens must never be sent to Google tokeninfo.");};
 try {
  const r=await worker.fetch(request("/v1/drive/status","GET",{authorization:"Bearer "+token}),m.env);
  assert.equal(r.status,401);
 } finally {globalThis.fetch=original;}
});
test("renews only a currently valid session",async()=>{
 const token="B".repeat(43),hash=await hashToken(token),updates=[];
 const m=mockEnv(),original=globalThis.fetch;
 m.env.DB={prepare(sql){return {bind(...args){return {
   async first(){if(sql.includes("FROM drive_sessions")) return {google_sub:"123456789012345",expires_at:Date.now()+100000};return null;},
   async run(){if(sql.includes("UPDATE drive_sessions")) updates.push({sql,args});return {success:true};},
   async all(){return {results:[]};}
 };}};}};
 globalThis.fetch=async()=>{throw new Error("Opaque JARVIS session tokens must never be sent to Google tokeninfo.");};
 try {
  const r=await worker.fetch(request("/v1/session/renew","POST",{authorization:"Bearer "+token}),m.env);
  assert.equal(r.status,200);
  assert.equal((await r.json()).status,"renewed");
  assert.equal(updates.length,1);
  assert.equal(updates[0].args[1],hash);
 } finally {globalThis.fetch=original;}
});
test("revokes only the presented JARVIS session",async()=>{
 const token="C".repeat(43),hash=await hashToken(token),deletes=[];
 const m=mockEnv(),original=globalThis.fetch;
 m.env.DB={prepare(sql){return {bind(...args){return {
   async first(){if(sql.includes("FROM drive_sessions")) return {google_sub:"123456789012345",expires_at:Date.now()+100000};return null;},
   async run(){if(sql.includes("DELETE FROM drive_sessions")) deletes.push({sql,args});return {success:true};},
   async all(){return {results:[]};}
 };}};}};
 globalThis.fetch=async()=>{throw new Error("Opaque JARVIS session tokens must never be sent to Google tokeninfo.");};
 try {
  const r=await worker.fetch(request("/v1/session","DELETE",{authorization:"Bearer "+token}),m.env);
  assert.equal(r.status,200);
  assert.equal((await r.json()).status,"revoked");
  assert.equal(deletes.length,1);
  assert.equal(deletes[0].args[0],hash);
 } finally {globalThis.fetch=original;}
});
test("OAuth start stores only a hashed single-use state and requests drive.file",async()=>{
 const m=mockEnv(),restore=m.installFetch(),inserts=[];
 const encryption=await encryptedRefreshToken("pkce-test");
 m.env.TOKEN_ENCRYPTION_KEY=encryption.key;
 m.env.GOOGLE_REDIRECT_URI="https://drive-backup.test/oauth/google/callback";
 m.env.DB={prepare(sql){return {bind(...args){return {
   async run(){if(sql.includes("INSERT INTO oauth_states")) inserts.push(args);return {success:true};},
   async first(){return null;},async all(){return {results:[]};}
 };}};}};
 try {
  const r=await worker.fetch(request("/oauth/google/start","GET",{authorization:"Bearer header.payload.signature"}),m.env);
  assert.equal(r.status,302);
  const target=new URL(r.headers.get("location"));
  assert.equal(target.hostname,"accounts.google.com");
  assert.equal(target.searchParams.get("scope"),"https://www.googleapis.com/auth/drive.file");
  assert.equal(target.searchParams.get("access_type"),"offline");
  assert.equal(target.searchParams.get("code_challenge_method"),"S256");
  assert.match(target.searchParams.get("code_challenge"),/^[A-Za-z0-9_-]{43}$/);
  assert.equal(inserts.length,1);
  assert.equal(inserts[0][0],await hashToken(target.searchParams.get("state")));
  assert.notEqual(inserts[0][0],target.searchParams.get("state"));
  assert.equal(inserts[0][1],"123456789012345");
  assert.notEqual(inserts[0][2],"pkce-test");
  const verifier=await decryptFixture(encryption.key,inserts[0][2]);
  const expectedChallenge=b64url(await crypto.subtle.digest("SHA-256",new TextEncoder().encode(verifier)));
  assert.equal(target.searchParams.get("code_challenge"),expectedChallenge);
  assert.equal(inserts[0][3] > Date.now(),true);
 } finally {restore();}
});

test("OAuth D1 schema stores the encrypted PKCE verifier",async()=>{
 const fs=await import("node:fs/promises");
 const schema=await fs.readFile(new URL("../migrations/0001_init.sql",import.meta.url),"utf8");
 assert.match(schema,/code_verifier TEXT NOT NULL/);
});
test("rejects expired OAuth state without exchanging the authorization code",async()=>{
 let exchangeCalls=0;
 const db={prepare(sql){return {bind(){return {
   async first(){return {google_sub:"123456789012345",expires_at:Date.now()-1};},
   async run(){return {success:true};},async all(){return {results:[]};}
 };}};}};
 const env={DB:db,GOOGLE_CLIENT_ID:"client",GOOGLE_CLIENT_SECRET:"secret",GOOGLE_REDIRECT_URI:"https://drive-backup.test/oauth/google/callback"};
 const original=globalThis.fetch;
 globalThis.fetch=async()=>{exchangeCalls++;return new Response("{}",{status:200});};
 try {
  const r=await worker.fetch(request("/oauth/google/callback?state=old&code=code"),env);
  assert.equal(r.status,400);
  assert.equal((await r.json()).error,"OAUTH_STATE_INVALID");
  assert.equal(exchangeCalls,0);
 } finally {globalThis.fetch=original;}
});
test("OAuth callback consumes state once and encrypts refresh tokens at rest",async()=>{
 const token=await encryptedRefreshToken("code-verifier"),updates=[];
 let stateConsumed=false,exchangeCalls=0,exchangedVerifier=null;
 const db={prepare(sql){return {bind(...args){return {
   async first(){
     if(sql.includes("DELETE FROM oauth_states")) {
       if(stateConsumed) return null;
       stateConsumed=true;
       return {google_sub:"123456789012345",code_verifier:token.cipher,expires_at:Date.now()+60000};
     }
     if(sql.includes("SELECT encrypted_refresh_token")) return null;
     return null;
   },
   async run(){if(sql.includes("UPDATE drive_users")) updates.push(args);return {success:true};},
   async all(){return {results:[]};}
 };}};}};
 const env={DB:db,GOOGLE_CLIENT_ID:"client",GOOGLE_CLIENT_SECRET:"secret",
   GOOGLE_REDIRECT_URI:"https://drive-backup.test/oauth/google/callback",TOKEN_ENCRYPTION_KEY:token.key};
 const original=globalThis.fetch;
 globalThis.fetch=async (url,options={})=>{
   if(String(url)==="https://oauth2.googleapis.com/token") {
     exchangeCalls++;
     exchangedVerifier=new URLSearchParams(options.body).get("code_verifier");
     return new Response(JSON.stringify({refresh_token:"google-refresh-secret"}),{status:200});
   }
   throw new Error("Unexpected request");
 };
 try {
   const first=await worker.fetch(request("/oauth/google/callback?state=single-use&code=auth-code"),env);
   assert.equal(first.status,200);
   assert.equal(updates.length,1);
   assert.equal(exchangedVerifier,"code-verifier");
   assert.notEqual(updates[0][0],"google-refresh-secret");
   assert.match(updates[0][0],/^[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+$/);
   const second=await worker.fetch(request("/oauth/google/callback?state=single-use&code=auth-code"),env);
   assert.equal(second.status,400);
   assert.equal(exchangeCalls,1);
 } finally {globalThis.fetch=original;}
});
test("Drive disconnect revokes the Google refresh token, deletes pending sync and invalidates all sessions",async()=>{
 const token="D".repeat(43),hash=await hashToken(token),encrypted=await encryptedRefreshToken("google-refresh-secret");
 const changes=[],deletedSessions=[],deletedObjects=[];
 const db={prepare(sql){return {bind(...args){return {
   async first(){
     if(sql.includes("FROM drive_sessions")) return {google_sub:"123456789012345",expires_at:Date.now()+60000};
     if(sql.includes("SELECT encrypted_refresh_token")) return {encrypted_refresh_token:encrypted.cipher};
     return null;
   },
   async run(){changes.push({sql,args});return {success:true};},
   async all(){return {results:[]};}
 };}};}};
 const env={DB:db,GOOGLE_CLIENT_ID:"client",TOKEN_ENCRYPTION_KEY:encrypted.key,
   BACKUPS:{async delete(key){deletedObjects.push(key);}}};
 const original=globalThis.fetch;let revokedToken=null;
 globalThis.fetch=async(url,options={})=>{
   if(String(url)==="https://oauth2.googleapis.com/revoke") {
     revokedToken=new URLSearchParams(options.body).get("token");
     return new Response("",{status:200});
   }
   throw new Error("Unexpected request");
 };
 try {
  const r=await worker.fetch(request("/v1/drive/disconnect","POST",{authorization:"Bearer "+token}),env);
  assert.equal(r.status,200);
  assert.equal((await r.json()).status,"disconnected");
  assert.equal(revokedToken,"google-refresh-secret");
  assert.ok(changes.some(x=>x.sql.includes("encrypted_refresh_token=NULL")));
  const sessionDelete=changes.find(x=>x.sql.includes("DELETE FROM drive_sessions"));
  assert.equal(sessionDelete.args[0],"123456789012345");
  assert.deepEqual(deletedObjects,["pending/123456789012345"]);
  assert.equal(hash.length,43);
 } finally {globalThis.fetch=original;}
});
test("R2 cleanup failure leaves a durable retry marker after credentials and sessions are revoked",async()=>{
 const token="F".repeat(43),encrypted=await encryptedRefreshToken("google-refresh-secret");
 const changes=[];
 const db={prepare(sql){return {bind(...args){return {
   async first(){if(sql.includes("FROM drive_sessions")) return {google_sub:"123456789012345",expires_at:Date.now()+60000};if(sql.includes("SELECT encrypted_refresh_token")) return {encrypted_refresh_token:encrypted.cipher};return null;},
   async run(){changes.push({sql,args});return {success:true};},async all(){return {results:[]};}
 };}};}};
 const env={DB:db,GOOGLE_CLIENT_ID:"client",TOKEN_ENCRYPTION_KEY:encrypted.key,
   BACKUPS:{async delete(){throw new Error("R2 unavailable");}}};
 const original=globalThis.fetch;
 globalThis.fetch=async(url)=>String(url)==="https://oauth2.googleapis.com/revoke"
   ? new Response("",{status:200}) : Promise.reject(new Error("Unexpected fetch"));
 try {
  const r=await worker.fetch(request("/v1/drive/disconnect","POST",{authorization:"Bearer "+token}),env);
  assert.equal(r.status,200);
  const body=await r.json();
  assert.equal(body.pendingObjectCleanup,true);
  assert.ok(changes.some(x=>x.sql.includes("encrypted_refresh_token=NULL")&&x.sql.includes("disconnect_cleanup_pending=1")));
  assert.ok(changes.some(x=>x.sql.includes("DELETE FROM drive_sessions")));
 } finally {globalThis.fetch=original;}
});
test("scheduled cleanup retries pending R2 deletion after disconnect",async()=>{
 const deleted=[],updates=[];
 const db={prepare(sql){return {
   async all(){return sql.includes("disconnect_cleanup_pending=1") ? {results:[{google_sub:"123456789012345"}]} : {results:[]};},
   bind(...args){return {async run(){updates.push({sql,args});return {success:true};}};}
 };}};
 const env={DB:db,BACKUPS:{async delete(key){deleted.push(key);}}};
 await worker.scheduled({},env);
 assert.deepEqual(deleted,["pending/123456789012345"]);
 assert.ok(updates.some(x=>x.sql.includes("disconnect_cleanup_pending=0")));
});
test("Drive disconnect refuses to erase credentials when Google revocation has a transient failure",async()=>{
 const token="E".repeat(43),encrypted=await encryptedRefreshToken();
 const changes=[];
 const db={prepare(sql){return {bind(){return {
   async first(){if(sql.includes("FROM drive_sessions")) return {google_sub:"123456789012345",expires_at:Date.now()+60000};if(sql.includes("SELECT encrypted_refresh_token")) return {encrypted_refresh_token:encrypted.cipher};return null;},
   async run(){changes.push(sql);return {success:true};},async all(){return {results:[]};}
 };}};}};
 const env={DB:db,GOOGLE_CLIENT_ID:"client",TOKEN_ENCRYPTION_KEY:encrypted.key,BACKUPS:{async delete(){}}};
 const original=globalThis.fetch;
 globalThis.fetch=async url=>String(url)==="https://oauth2.googleapis.com/revoke"
   ? new Response("unavailable",{status:503}) : Promise.reject(new Error("Session token leaked to Google tokeninfo"));
 try {
  const r=await worker.fetch(request("/v1/drive/disconnect","POST",{authorization:"Bearer "+token}),env);
  assert.equal(r.status,502);
  assert.ok(!changes.some(sql=>sql.includes("encrypted_refresh_token=NULL")));
 } finally {globalThis.fetch=original;}
});
