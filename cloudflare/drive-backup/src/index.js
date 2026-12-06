const JSON_HEADERS = { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" };
const MAX_ENVELOPE_BYTES = 25 * 1024 * 1024;
const DRIVE_FILE_NAME = "jarvis-backup.enc";
const DRIVE_SCOPE = "https://www.googleapis.com/auth/drive.file";

function json(data, status=200) { return new Response(JSON.stringify(data), { status, headers: JSON_HEADERS }); }
function b64url(bytes) { return btoa(String.fromCharCode(...new Uint8Array(bytes))).replace(/\+/g,"-").replace(/\//g,"_").replace(/=+$/,""); }
function fromB64url(s) { const x=s.replace(/-/g,"+").replace(/_/g,"/"); return Uint8Array.from(atob(x+"=".repeat((4-x.length%4)%4)), c=>c.charCodeAt(0)); }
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
  const [iv,cipher]=value.split(".");
  const plain=await crypto.subtle.decrypt({name:"AES-GCM",iv:fromB64url(iv)},await tokenKey(env),fromB64url(cipher));
  return new TextDecoder().decode(plain);
}
async function identify(request, env) {
  const auth=request.headers.get("authorization")||"";
  const match=auth.match(/^Bearer\s+(.+)$/i);
  if(!match) return null;
  const response=await fetch("https://oauth2.googleapis.com/tokeninfo?id_token="+encodeURIComponent(match[1]));
  if(!response.ok) return null;
  const claims=await response.json();
  if(claims.aud!==env.GOOGLE_CLIENT_ID || !claims.sub || (claims.email_verified!=="true" && claims.email_verified!==true)) return null;
  return {sub:claims.sub,email:claims.email||""};
}
async function ensureUser(db,user) {
  await db.prepare("INSERT OR IGNORE INTO drive_users (google_sub,email,created_at) VALUES (?,?,?)").bind(user.sub,user.email,Date.now()).run();
}
async function oauthStart(request, env, user) {
  const state=b64url(crypto.getRandomValues(new Uint8Array(32)));
  await env.DB.prepare("INSERT INTO oauth_states (state_hash,google_sub,expires_at) VALUES (?,?,?)").bind(await sha256(state),user.sub,Date.now()+10*60*1000).run();
  const url=new URL("https://accounts.google.com/o/oauth2/v2/auth");
  for(const [k,v] of Object.entries({client_id:env.GOOGLE_CLIENT_ID,redirect_uri:env.GOOGLE_REDIRECT_URI,response_type:"code",scope:DRIVE_SCOPE,access_type:"offline",prompt:"consent",state,include_granted_scopes:"true"})) url.searchParams.set(k,v);
  return Response.redirect(url.toString(),302);
}
async function callback(request, env) {
  const u=new URL(request.url), state=u.searchParams.get("state"), code=u.searchParams.get("code");
  if(!state||!code) return json({error:"OAUTH_CALLBACK_INVALID"},400);
  const hash=await sha256(state), row=await env.DB.prepare("SELECT google_sub,expires_at FROM oauth_states WHERE state_hash=?").bind(hash).first();
  await env.DB.prepare("DELETE FROM oauth_states WHERE state_hash=?").bind(hash).run();
  if(!row || row.expires_at<Date.now()) return json({error:"OAUTH_STATE_INVALID"},400);
  const body=new URLSearchParams({code,client_id:env.GOOGLE_CLIENT_ID,client_secret:env.GOOGLE_CLIENT_SECRET,redirect_uri:env.GOOGLE_REDIRECT_URI,grant_type:"authorization_code"});
  const tokenResponse=await fetch("https://oauth2.googleapis.com/token",{method:"POST",headers:{"content-type":"application/x-www-form-urlencoded"},body});
  const tokens=await tokenResponse.json();
  if(!tokenResponse.ok || !tokens.refresh_token) return json({error:"GOOGLE_TOKEN_EXCHANGE_FAILED"},502);
  const encrypted=await encryptToken(env,tokens.refresh_token);
  await env.DB.prepare("UPDATE drive_users SET encrypted_refresh_token=?,updated_at=? WHERE google_sub=?").bind(encrypted,Date.now(),row.google_sub).run();
  return new Response("<!doctype html><meta charset=utf-8><title>JARVIS Drive</title><p>Google Drive সংযোগ সম্পন্ন হয়েছে। JARVIS-এ ফিরে যান।</p>",{headers:{"content-type":"text/html; charset=utf-8","cache-control":"no-store"}});
}
async function accessToken(env, sub) {
  const row=await env.DB.prepare("SELECT encrypted_refresh_token FROM drive_users WHERE google_sub=?").bind(sub).first();
  if(!row?.encrypted_refresh_token) return null;
  const refresh=await decryptToken(env,row.encrypted_refresh_token);
  const r=await fetch("https://oauth2.googleapis.com/token",{method:"POST",headers:{"content-type":"application/x-www-form-urlencoded"},body:new URLSearchParams({client_id:env.GOOGLE_CLIENT_ID,client_secret:env.GOOGLE_CLIENT_SECRET,refresh_token:refresh,grant_type:"refresh_token"})});
  const data=await r.json(); return r.ok?data.access_token:null;
}
async function drivePut(access, bytes) {
  const list=await fetch("https://www.googleapis.com/drive/v3/files?q="+encodeURIComponent("name='"+DRIVE_FILE_NAME+"' and trashed=false")+"&fields=files(id,name)",{headers:{authorization:"Bearer "+access}});
  if(!list.ok) throw new Error("DRIVE_LIST_FAILED");
  const files=(await list.json()).files||[];
  const metadata={name:DRIVE_FILE_NAME,mimeType:"application/octet-stream",appProperties:{jarvisBackup:"v1"}};
  const boundary="jarvis_"+crypto.randomUUID();
  const body=new Uint8Array([...new TextEncoder().encode("--"+boundary+"\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n"+JSON.stringify(metadata)+"\r\n--"+boundary+"\r\nContent-Type: application/octet-stream\r\n\r\n"),...bytes,...new TextEncoder().encode("\r\n--"+boundary+"--")]);
  const id=files[0]?.id, url=id?"https://www.googleapis.com/upload/drive/v3/files/"+id+"?uploadType=multipart":"https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart";
  const r=await fetch(url,{method:id?"PATCH":"POST",headers:{authorization:"Bearer "+access,"content-type":"multipart/related; boundary="+boundary},body});
  if(!r.ok) throw new Error("DRIVE_UPLOAD_FAILED");
  return r.json();
}
async function driveGet(access) {
  const list=await fetch("https://www.googleapis.com/drive/v3/files?q="+encodeURIComponent("name='"+DRIVE_FILE_NAME+"' and trashed=false")+"&fields=files(id)",{headers:{authorization:"Bearer "+access}});
  if(!list.ok) throw new Error("DRIVE_LIST_FAILED");
  const file=(await list.json()).files?.[0]; if(!file) return null;
  const r=await fetch("https://www.googleapis.com/drive/v3/files/"+file.id+"?alt=media",{headers:{authorization:"Bearer "+access}});
  if(!r.ok) throw new Error("DRIVE_DOWNLOAD_FAILED");
  return new Uint8Array(await r.arrayBuffer());
}
export default {
 async fetch(request,env) {
  try {
   const u=new URL(request.url);
   if(u.pathname==="/health" && request.method==="GET") return json({status:"ok",service:"jarvis-drive-backup",stage:"staging"});
   if(u.pathname==="/oauth/google/callback" && request.method==="GET") return callback(request,env);
   const user=await identify(request,env); if(!user) return json({error:"GOOGLE_IDENTITY_REQUIRED"},401);
   await ensureUser(env.DB,user);
   if(u.pathname==="/oauth/google/start" && request.method==="GET") return oauthStart(request,env,user);
   if(u.pathname==="/v1/backup" && request.method==="PUT") {
    const bytes=new Uint8Array(await request.arrayBuffer());
    if(bytes.length<32||bytes.length>MAX_ENVELOPE_BYTES) return json({error:"BACKUP_SIZE_INVALID"},413);
    let envelope; try{envelope=JSON.parse(new TextDecoder().decode(bytes));}catch{return json({error:"BACKUP_ENVELOPE_INVALID"},400);}
    if(envelope.format!=="jarvis-encrypted-backup"||envelope.version!==1||typeof envelope.ciphertext!=="string"||!envelope.ciphertext) return json({error:"BACKUP_MUST_BE_CLIENT_ENCRYPTED"},400);
    await env.BACKUPS.put("pending/"+user.sub,bytes,{customMetadata:{googleSub:user.sub,updatedAt:String(Date.now())}});
    await env.DB.prepare("UPDATE drive_users SET last_sync_at=? WHERE google_sub=?").bind(Date.now(),user.sub).run();
    return json({status:"synced_encrypted_blob",driveUpload:"scheduled"});
   }
   if(u.pathname==="/v1/backup" && request.method==="GET") {
    const access=await accessToken(env,user.sub); if(!access) return json({error:"DRIVE_NOT_CONNECTED"},409);
    const bytes=await driveGet(access); if(!bytes) return json({error:"BACKUP_NOT_FOUND"},404);
    return new Response(bytes,{headers:{"content-type":"application/json","cache-control":"no-store"}});
   }
   if(u.pathname==="/v1/drive/status" && request.method==="GET") {
    const row=await env.DB.prepare("SELECT encrypted_refresh_token,last_sync_at FROM drive_users WHERE google_sub=?").bind(user.sub).first();
    return json({connected:!!row?.encrypted_refresh_token,lastSyncedAt:row?.last_sync_at||null});
   }
   return json({error:"NOT_FOUND"},404);
  } catch(e) { return json({error:"INTERNAL_ERROR"},500); }
 },
 async scheduled(_event,env) {
  const rows=await env.DB.prepare("SELECT google_sub FROM drive_users WHERE encrypted_refresh_token IS NOT NULL").all();
  for(const row of rows.results||[]) {
   const object=await env.BACKUPS.get("pending/"+row.google_sub); if(!object) continue;
   try { const access=await accessToken(env,row.google_sub); if(!access) continue; await drivePut(access,new Uint8Array(await object.arrayBuffer())); await env.DB.prepare("UPDATE drive_users SET last_drive_backup_at=? WHERE google_sub=?").bind(Date.now(),row.google_sub).run(); }
   catch(_e) { /* retry on next scheduled run; never log tokens or backup contents */ }
  }
 }
};
