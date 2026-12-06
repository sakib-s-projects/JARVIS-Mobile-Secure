import {test} from "node:test";
import assert from "node:assert/strict";
import worker from "./index.js";
const request=(path,method="GET",headers={},body)=>new Request("https://drive-backup.test"+path,{method,headers,body});
test("health is public and staging-labelled",async()=>{
 const r=await worker.fetch(request("/health"),{});
 assert.equal(r.status,200); assert.deepEqual(await r.json(),{status:"ok",service:"jarvis-drive-backup",stage:"staging"});
});
test("rejects API calls without Google identity",async()=>{
 const r=await worker.fetch(request("/v1/drive/status"),{});
 assert.equal(r.status,401); assert.equal((await r.json()).error,"GOOGLE_IDENTITY_REQUIRED");
});
test("scheduled backup cron is declared for Bangladesh 02:00",async()=>{
 const fs=await import("node:fs/promises");
 const config=await fs.readFile(new URL("../wrangler.toml",import.meta.url),"utf8");
 assert.match(config,/crons\s*=\s*\["0 20 \* \* \*"\]/);
});
