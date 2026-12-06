const JSON_HEADERS = { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" };
const MAX_ENVELOPE_BYTES = 25 * 1024 * 1024;
const DRIVE_FILE_NAME = "jarvis-backup.enc";
const DRIVE_SCOPE = "https://www.googleapis.com/auth/drive.file";
const GOOGLE_ISSUERS = new Set(["accounts.google.com", "https://accounts.google.com"]);

function json(data, status=200) { return new Response(JSON.stringify(data), { status, headers: JSON_HEADERS }); }
function b64url(bytes) { return btoa(String.fromCharCode(...new Uint8Array(bytes))).replace(/\+/g,"-").replace(/\//g,"_").replace(/=+$/,""); }
function fromB64url(s) {
  if (typeof s !== "string" || !/^[A-Za-z0-9_-]+$/.test(s)) throw new Error("INVALID_BASE64URL");
  const x=s.replace(/-/g,"+").replace(/_/g,"/");
  return Uint8Array.from(atob(x+"=".repeat((4-x.length%4)%4)), c=>c.charCodeAt(0));
}
async function sha256(text) { return b64url(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text))); }
async function tokenKey(env) {
  const raw = fromB64url(env.TOKEN_ENCRYPTION_KEY || "");
  if (raw.length !== 32) throw new Error("TOKEN_ENCRYPTION_KEY must be a 32-byte base64url value");
  return crypto.subtle.importKey("raw", raw, "AES-GCM", false, ["encrypt","decrypt"]);
}
async function encryptToken(env, token) {
  const key=await tokenKey(env), iv=crypto.getRandomValues(new Uint8Array(12));
  const cipher=await crypto.subtle.encrypt({name:"AES-GCM",iv},key,new TextEncoder().encode(token));
  return b64url(iv)+"."+b64url(cipher);
}
async function decryptToken(env, value) {
  const parts=value.split(".");
  if(parts.length!==2) throw new Error("INVALID_ENCRYPTED_TOKEN");
  const [iv,cipher]=parts;
  const ivBytes=fromB64url(iv), cipherBytes=fromB64url(cipher);
  if(ivBytes.length!==12 || cipherBytes.length<16) throw new Error("INVALID_ENCRYPTED_TOKEN");
  const plain=await crypto.subtle.decrypt({name:"AES-GCM",iv:ivBytes},await tokenKey(env),cipherBytes);
  return new TextDecoder().decode(plain);
}
async function readLimitedBody(request, limit) {
  if (!request.body) return new Uint8Array();
  const reader=request.body.getReader(), chunks=[];
  let total=0;
  try {
    while (true) {
      const part=await reader.read();
      if (part.done) break;
      total+=part.value.byteLength;
      if (total>limit) { await reader.cancel(); return null; }
      chunks.push(part.value);
    }
  } finally { reader.releaseLock(); }
  const bytes=new Uint8Array(total);
  let offset=0;
  for (const chunk of chunks) { bytes.set(chunk,offset); offset+=chunk.byteLength; }
  return bytes;
}

async function readLimitedResponse(response, limit) {
  if (!response.body) return new Uint8Array();
  const reader=response.body.getReader(), chunks=[];
  let total=0;
  try {
    while (true) {
      const part=await reader.read();
      if (part.done) break;
      total+=part.value.byteLength;
      if (total>limit) { await reader.cancel(); throw new Error("DRIVE_BACKUP_TOO_LARGE"); }
      chunks.push(part.value);
    }
  } finally { reader.releaseLock(); }
  const bytes=new Uint8Array(total);
  let offset=0;
  for (const chunk of chunks) { bytes.set(chunk,offset); offset+=chunk.byteLength; }
  return bytes;
}
async function identify(request, env) {
  const auth=request.headers.get("authorization")||"";
  const match=auth.match(/^Bearer\s+(.+)$/i);
  if(!match) return null;
  const bearer=match[1];

  // Google ID tokens are JWTs. Never send opaque JARVIS session tokens to Google's tokeninfo
  // endpoint: doing so would disclose a reusable application bearer token to a third party.
  const looksLikeJwt=/^[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+$/.test(bearer);
  if(looksLikeJwt && env.GOOGLE_CLIENT_ID) {
    try {
      const response=await fetch("https://oauth2.googleapis.com/tokeninfo?id_token="+encodeURIComponent(bearer));
      if(response.ok) {
        const claims=await response.json();
        const now=Math.floor(Date.now()/1000), exp=Number(claims.exp), iat=Number(claims.iat);
        if(claims.aud===env.GOOGLE_CLIENT_ID &&
           typeof claims.sub==="string" && /^[0-9]{5,30}$/.test(claims.sub) &&
           typeof claims.email==="string" && claims.email.length<=320 &&
           (claims.email_verified==="true" || claims.email_verified===true) &&
           GOOGLE_ISSUERS.has(claims.iss) && Number.isFinite(exp) && exp>now &&
           Number.isFinite(iat) && iat<=now+60 && iat>=now-3600) {
          return {sub:claims.sub,email:claims.email,authType:"google"};
        }
      }
    } catch (_e) { /* Invalid Google identity; opaque sessions are checked separately below. */ }
  }
  if(env.DB && /^[A-Za-z0-9_-]{43}$/.test(bearer)) {
    try {
      const sessionHash=await sha256(bearer);
      const row=await env.DB.prepare("SELECT google_sub,expires_at FROM drive_sessions WHERE session_hash=?")
        .bind(sessionHash).first();
      if(row && Number(row.expires_at)>Date.now())
        return {sub:row.google_sub,email:"",authType:"session",sessionHash};
    } catch (_e) { /* Fail closed if session storage is unavailable. */ }
  }
  return null;
}
async function ensureUser(db,user) {
  await db.prepare("INSERT OR IGNORE INTO drive_users (google_sub,email,created_at) VALUES (?,?,?)").bind(user.sub,user.email,Date.now()).run();
}
async function oauthStart(env, user) {
  if(!env.GOOGLE_CLIENT_ID || !env.GOOGLE_REDIRECT_URI || !env.TOKEN_ENCRYPTION_KEY)
    return json({error:"DRIVE_OAUTH_NOT_CONFIGURED"},503);
  const state=b64url(crypto.getRandomValues(new Uint8Array(32)));
  const verifier=b64url(crypto.getRandomValues(new Uint8Array(32)));
  const challenge=b64url(await crypto.subtle.digest("SHA-256",new TextEncoder().encode(verifier)));
  const encryptedVerifier=await encryptToken(env,verifier);
  await env.DB.prepare("INSERT INTO oauth_states (state_hash,google_sub,code_verifier,expires_at) VALUES (?,?,?,?)")
    .bind(await sha256(state),user.sub,encryptedVerifier,Date.now()+10*60*1000).run();
  const url=new URL("https://accounts.google.com/o/oauth2/v2/auth");
  for(const [k,v] of Object.entries({client_id:env.GOOGLE_CLIENT_ID,redirect_uri:env.GOOGLE_REDIRECT_URI,
    response_type:"code",scope:DRIVE_SCOPE,access_type:"offline",prompt:"consent",state,
    include_granted_scopes:"true",code_challenge:challenge,code_challenge_method:"S256"})) url.searchParams.set(k,v);
  return Response.redirect(url.toString(),302);
}
async function callback(request, env) {
  const u=new URL(request.url), state=u.searchParams.get("state"), code=u.searchParams.get("code");
  if(!state||!code||code.length>4096||!env.DB) return json({error:"OAUTH_CALLBACK_INVALID"},400);
  // Consume state atomically: concurrent/replayed callbacks cannot both redeem it.
  const row=await env.DB.prepare("DELETE FROM oauth_states WHERE state_hash=? RETURNING google_sub,code_verifier,expires_at").bind(await sha256(state)).first();
  if(!row || Number(row.expires_at)<=Date.now() || !row.code_verifier) return json({error:"OAUTH_STATE_INVALID"},400);
  if(!env.GOOGLE_CLIENT_ID || !env.GOOGLE_CLIENT_SECRET || !env.GOOGLE_REDIRECT_URI)
    return json({error:"DRIVE_OAUTH_NOT_CONFIGURED"},503);
  const verifier=await decryptToken(env,row.code_verifier);
  const body=new URLSearchParams({code,client_id:env.GOOGLE_CLIENT_ID,client_secret:env.GOOGLE_CLIENT_SECRET,
    redirect_uri:env.GOOGLE_REDIRECT_URI,grant_type:"authorization_code",code_verifier:verifier});
  const tokenResponse=await fetch("https://oauth2.googleapis.com/token",{method:"POST",headers:{"content-type":"application/x-www-form-urlencoded"},body});
  const tokens=await tokenResponse.json();
  if(!tokenResponse.ok || (!tokens.refresh_token && !tokens.access_token)) return json({error:"GOOGLE_TOKEN_EXCHANGE_FAILED"},502);
  if(!tokens.refresh_token) {
    const existing=await env.DB.prepare("SELECT encrypted_refresh_token FROM drive_users WHERE google_sub=?").bind(row.google_sub).first();
    if(!existing?.encrypted_refresh_token) return json({error:"GOOGLE_REFRESH_TOKEN_MISSING"},502);
  }
  if(tokens.refresh_token) {
    const encrypted=await encryptToken(env,tokens.refresh_token);
    await env.DB.prepare("UPDATE drive_users SET encrypted_refresh_token=?,updated_at=? WHERE google_sub=?").bind(encrypted,Date.now(),row.google_sub).run();
  }
  return new Response("<!doctype html><meta charset=utf-8><title>JARVIS Drive</title><p>Google Drive সংযোগ সম্পন্ন হয়েছে। JARVIS-এ ফিরে যান।</p>",{headers:{"content-type":"text/html; charset=utf-8","cache-control":"no-store","content-security-policy":"default-src 'none'; style-src 'unsafe-inline'; base-uri 'none'; frame-ancestors 'none'","x-content-type-options":"nosniff"}});
}
async function accessToken(env, sub) {
  const row=await env.DB.prepare("SELECT encrypted_refresh_token FROM drive_users WHERE google_sub=?").bind(sub).first();
  if(!row?.encrypted_refresh_token) return null;
  const refresh=await decryptToken(env,row.encrypted_refresh_token);
  const r=await fetch("https://oauth2.googleapis.com/token",{method:"POST",headers:{"content-type":"application/x-www-form-urlencoded"},body:new URLSearchParams({client_id:env.GOOGLE_CLIENT_ID,client_secret:env.GOOGLE_CLIENT_SECRET,refresh_token:refresh,grant_type:"refresh_token"})});
  const data=await r.json(); return r.ok && typeof data.access_token==="string"?data.access_token:null;
}
function driveQuery() {
  return "appProperties has { key='jarvisBackup' and value='v1' } and trashed=false";
}
async function drivePut(access, bytes) {
  const list=await fetch("https://www.googleapis.com/drive/v3/files?q="+encodeURIComponent(driveQuery())+"&fields=files(id,name)",{headers:{authorization:"Bearer "+access}});
  if(!list.ok) throw new Error("DRIVE_LIST_FAILED");
  const files=(await list.json()).files||[];
  const metadata={name:DRIVE_FILE_NAME,mimeType:"application/octet-stream",appProperties:{jarvisBackup:"v1"}};
  const boundary="jarvis_"+crypto.randomUUID();
  const prefix=new TextEncoder().encode("--"+boundary+"\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n"+JSON.stringify(metadata)+"\r\n--"+boundary+"\r\nContent-Type: application/octet-stream\r\n\r\n");
  const suffix=new TextEncoder().encode("\r\n--"+boundary+"--");
  const body=new Uint8Array(prefix.length+bytes.length+suffix.length); body.set(prefix); body.set(bytes,prefix.length); body.set(suffix,prefix.length+bytes.length);
  const id=files[0]?.id, url=id?"https://www.googleapis.com/upload/drive/v3/files/"+encodeURIComponent(id)+"?uploadType=multipart":"https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart";
  const r=await fetch(url,{method:id?"PATCH":"POST",headers:{authorization:"Bearer "+access,"content-type":"multipart/related; boundary="+boundary},body});
  if(!r.ok) throw new Error("DRIVE_UPLOAD_FAILED");
  return r.json();
}
async function driveGet(access) {
  const list=await fetch("https://www.googleapis.com/drive/v3/files?q="+encodeURIComponent(driveQuery())+"&fields=files(id)",{headers:{authorization:"Bearer "+access}});
  if(!list.ok) throw new Error("DRIVE_LIST_FAILED");
  const file=(await list.json()).files?.[0]; if(!file) return null;
  const r=await fetch("https://www.googleapis.com/drive/v3/files/"+encodeURIComponent(file.id)+"?alt=media",{headers:{authorization:"Bearer "+access}});
  if(!r.ok) throw new Error("DRIVE_DOWNLOAD_FAILED");
  const bytes=await readLimitedResponse(r,MAX_ENVELOPE_BYTES);
  return bytes;
}
export default {
 async fetch(request,env) {
  try {
   const u=new URL(request.url);
   if(u.pathname==="/health" && request.method==="GET") return json({status:"ok",service:"jarvis-drive-backup",stage:"staging"});
   if(u.pathname==="/oauth/google/callback" && request.method==="GET") return callback(request,env);
   const user=await identify(request,env); if(!user) return json({error:"GOOGLE_IDENTITY_REQUIRED"},401);
   if(!env.DB || !env.BACKUPS) return json({error:"BACKUP_STORAGE_NOT_CONFIGURED"},503);
   await ensureUser(env.DB,user);
   if(u.pathname==="/v1/session" && request.method==="POST") {
    if(user.authType!=="google") return json({error:"GOOGLE_IDENTITY_REQUIRED"},403);
    const sessionToken=b64url(crypto.getRandomValues(new Uint8Array(32)));
    const expiresAt=Date.now()+30*24*60*60*1000;
    await env.DB.prepare("INSERT INTO drive_sessions (session_hash,google_sub,created_at,expires_at) VALUES (?,?,?,?)")
      .bind(await sha256(sessionToken),user.sub,Date.now(),expiresAt).run();
    return json({sessionToken,expiresAt},201);
   }
   if(u.pathname==="/v1/session/renew" && request.method==="POST") {
    if(user.authType!=="session") return json({error:"JARVIS_SESSION_REQUIRED"},401);
    const expiresAt=Date.now()+30*24*60*60*1000;
    await env.DB.prepare("UPDATE drive_sessions SET expires_at=? WHERE session_hash=?")
      .bind(expiresAt,user.sessionHash).run();
    return json({status:"renewed",expiresAt});
   }
   if(u.pathname==="/v1/session" && request.method==="DELETE") {
    if(user.authType==="session") {
      await env.DB.prepare("DELETE FROM drive_sessions WHERE session_hash=?").bind(user.sessionHash).run();
    } else {
      await env.DB.prepare("DELETE FROM drive_sessions WHERE google_sub=?").bind(user.sub).run();
    }
    return json({status:"revoked"});
   }
   if(u.pathname==="/v1/drive/disconnect" && request.method==="POST") {
    if(user.authType!=="session") return json({error:"JARVIS_SESSION_REQUIRED"},401);
    const row=await env.DB.prepare("SELECT encrypted_refresh_token FROM drive_users WHERE google_sub=?")
      .bind(user.sub).first();
    if(row?.encrypted_refresh_token) {
      const refresh=await decryptToken(env,row.encrypted_refresh_token);
      const revoked=await fetch("https://oauth2.googleapis.com/revoke",{
        method:"POST",
        headers:{"content-type":"application/x-www-form-urlencoded"},
        body:new URLSearchParams({token:refresh})
      });
      // Google returns 400 for an already-invalid/revoked token; either way it is no longer usable.
      if(!revoked.ok && revoked.status!==400) return json({error:"GOOGLE_REVOKE_FAILED"},502);
    }
    // Invalidate credentials first. If R2 cleanup fails, a durable flag lets the daily cron
    // retry deletion without retaining a usable Drive grant or JARVIS session.
    await env.DB.prepare("UPDATE drive_users SET encrypted_refresh_token=NULL,disconnect_cleanup_pending=1,updated_at=? WHERE google_sub=?")
      .bind(Date.now(),user.sub).run();
    await env.DB.prepare("DELETE FROM drive_sessions WHERE google_sub=?").bind(user.sub).run();
    let pendingObjectCleanup=false;
    try {
      await env.BACKUPS.delete("pending/"+user.sub);
      await env.DB.prepare("UPDATE drive_users SET disconnect_cleanup_pending=0 WHERE google_sub=?")
        .bind(user.sub).run();
    } catch(_e) {
      pendingObjectCleanup=true;
    }
    return json({status:"disconnected",backupRetainedInGoogleDrive:true,pendingObjectCleanup});
   }
   if(u.pathname==="/oauth/google/start" && request.method==="GET") {
    if(user.authType!=="google") return json({error:"GOOGLE_IDENTITY_REQUIRED"},403);
    return oauthStart(env,user);
   }
   if(u.pathname==="/v1/backup" && request.method==="PUT") {
    const connection=await env.DB.prepare("SELECT encrypted_refresh_token,disconnect_cleanup_pending FROM drive_users WHERE google_sub=?")
      .bind(user.sub).first();
    if(!connection?.encrypted_refresh_token || Number(connection.disconnect_cleanup_pending||0)!==0)
      return json({error:"DRIVE_NOT_CONNECTED"},409);
    const declared=Number(request.headers.get("content-length")||0);
    if(declared>MAX_ENVELOPE_BYTES) return json({error:"BACKUP_SIZE_INVALID"},413);
    const bytes=await readLimitedBody(request,MAX_ENVELOPE_BYTES);
    if(!bytes || bytes.length<32) return json({error:"BACKUP_SIZE_INVALID"},413);
    let envelope; try{envelope=JSON.parse(new TextDecoder("utf-8",{fatal:true}).decode(bytes));}catch{return json({error:"BACKUP_ENVELOPE_INVALID"},400);}
    if(!envelope || envelope.format!=="jarvis-encrypted-backup"||envelope.version!==1||
       envelope.algorithm!=="AES-256-GCM"||envelope.kdf!=="PBKDF2-HMAC-SHA256"||
       envelope.iterations!==310000||typeof envelope.ciphertext!=="string"||
       typeof envelope.iv!=="string"||typeof envelope.salt!=="string") return json({error:"BACKUP_MUST_BE_CLIENT_ENCRYPTED"},400);
    try {
      const iv=fromB64url(envelope.iv), salt=fromB64url(envelope.salt), cipher=fromB64url(envelope.ciphertext);
      if(iv.length!==12 || salt.length!==16 || cipher.length<16) return json({error:"BACKUP_ENVELOPE_INVALID"},400);
    } catch { return json({error:"BACKUP_ENVELOPE_INVALID"},400); }
    await env.BACKUPS.put("pending/"+user.sub,bytes,{customMetadata:{googleSub:user.sub,updatedAt:String(Date.now())}});
    await env.DB.prepare("UPDATE drive_users SET last_sync_at=? WHERE google_sub=?").bind(Date.now(),user.sub).run();
    return json({status:"synced_encrypted_blob",driveUpload:"scheduled"});
   }
   if(u.pathname==="/v1/backup" && request.method==="GET") {
    const access=await accessToken(env,user.sub); if(!access) return json({error:"DRIVE_NOT_CONNECTED"},409);
    const bytes=await driveGet(access); if(!bytes) return json({error:"BACKUP_NOT_FOUND"},404);
    return new Response(bytes,{headers:{"content-type":"application/json","cache-control":"no-store","x-content-type-options":"nosniff"}});
   }
   if(u.pathname==="/v1/drive/status" && request.method==="GET") {
    const row=await env.DB.prepare("SELECT encrypted_refresh_token,last_sync_at,last_drive_backup_at FROM drive_users WHERE google_sub=?").bind(user.sub).first();
    return json({connected:!!row?.encrypted_refresh_token,lastSyncedAt:row?.last_sync_at||null,lastDriveBackupAt:row?.last_drive_backup_at||null});
   }
   return json({error:"NOT_FOUND"},404);
  } catch(_e) { return json({error:"INTERNAL_ERROR"},500); }
 },
 async scheduled(_event,env) {
  const cleanupRows=await env.DB.prepare("SELECT google_sub FROM drive_users WHERE disconnect_cleanup_pending=1").all();
  for(const row of cleanupRows.results||[]) {
   try {
    await env.BACKUPS.delete("pending/"+row.google_sub);
    await env.DB.prepare("UPDATE drive_users SET disconnect_cleanup_pending=0 WHERE google_sub=?").bind(row.google_sub).run();
   } catch(_e) { /* retain the cleanup marker and retry on the next scheduled run */ }
  }
  const rows=await env.DB.prepare("SELECT google_sub FROM drive_users WHERE encrypted_refresh_token IS NOT NULL AND disconnect_cleanup_pending=0").all();
  for(const row of rows.results||[]) {
   try {
    const object=await env.BACKUPS.get("pending/"+row.google_sub); if(!object) continue;
    let bytes;
    if(object.body) {
      bytes=await readLimitedResponse(new Response(object.body),MAX_ENVELOPE_BYTES);
    } else {
      // Test doubles and compatible object stores may expose only arrayBuffer().
      bytes=new Uint8Array(await object.arrayBuffer());
      if(bytes.length>MAX_ENVELOPE_BYTES) continue;
    }
    const access=await accessToken(env,row.google_sub); if(!access) continue;
    await drivePut(access,bytes);
    await env.DB.prepare("UPDATE drive_users SET last_drive_backup_at=? WHERE google_sub=?").bind(Date.now(),row.google_sub).run();
   } catch(_e) { /* retry next scheduled run; never log tokens or backup contents */ }
  }
 }
};