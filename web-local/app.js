(function(){
"use strict";
const KEY="jarvis-local-demo-v1";
const bnDigits={"০":"0","১":"1","২":"2","৩":"3","৪":"4","৫":"5","৬":"6","৭":"7","৮":"8","৯":"9"};
function normalize(s){return String(s||"").replace(/[০-৯]/g,d=>bnDigits[d]).toLowerCase().replace(/[।,;!?]/g," ").replace(/\s+/g," ").trim();}
function localDateAt(dayOffset,hour,minute){const d=new Date();d.setSeconds(0,0);d.setDate(d.getDate()+dayOffset);d.setHours(hour,minute,0,0);return d;}
function extractDateTime(q){
 let dayOffset=null;
 if(/আগামীকাল|কাল\b|tomorrow/.test(q)) dayOffset=1;
 else if(/আজ\b|আজকে|today/.test(q)) dayOffset=0;
 let hour=null,minute=0,ampm="";
 let m=q.match(/(?:সকাল|দুপুর|বিকেল|সন্ধ্যা|রাত)?\s*(\d{1,2})(?:[:.](\d{2}))?\s*(টা|টায়|টায়|am|pm)?/);
 if(m){hour=Number(m[1]);minute=Number(m[2]||0);ampm=m[3]||"";}
 if(hour!==null){
   if((/সকাল/.test(q)||ampm==="am")&&hour===12)hour=0;
   else if((/দুপুর|বিকেল|সন্ধ্যা|রাত/.test(q)||ampm==="pm")&&hour<12)hour+=12;
 }
 if(dayOffset===null&&hour===null)return null;
 if(dayOffset===null)return {missingDate:true};
 if(hour===null)return {missingTime:true};
 if(hour>23||minute>59)return {invalid:true};
 const when=localDateAt(dayOffset,hour,minute);
 if(when.getTime()<=Date.now())return {past:true};
 return {timestamp:when.getTime(),label:when.toLocaleString()};
}
function extractTitle(q,type){
 let t=q;
 const patterns=type==="reminder"?[
  /remind me(?: to)?/g,/set (?:a )?reminder(?: for)?/g,/রিমাইন্ডার(?:টি)?/g,/মনে করিয়ে দাও/g,/মনে করিয়ে দাও/g,/মনে করাও/g,/দাও/g,/দিয়ে দাও/g,/দিয়ে দাও/g,/আগামীকাল|আজকে|আজ|কাল/g,/সকাল|দুপুর|বিকেল|সন্ধ্যা|রাত/g,/\d{1,2}(?:[:.]\d{2})?\s*(?:টা|টায়|টায়|am|pm)?/g
 ]:[
  /add (?:a )?to[- ]?do(?: item)?/g,/create (?:a )?task/g,/to[- ]?do যোগ করো/g,/একটি to[- ]?do যোগ করো/g,/নতুন কাজ যোগ করো/g,/কাজ যোগ করো/g,/একটি/g
 ];
 for(const p of patterns)t=t.replace(p," ");
 return t.replace(/\b(at|on|for|to|please|a|the)\b/g," ").replace(/\s+/g," ").replace(/^[ :—-]+|[ :—-]+$/g,"").trim();
}
function parseCommand(raw){
 const q=normalize(raw); if(!q)return {kind:"none",route:"LOCAL",message:"কমান্ড লিখুন।"};
 const isReminder=/রিমাইন্ডার|মনে কর|remind me|set (?:a )?reminder/.test(q);
 const isTodo=/to[- ]?do|task|কাজ যোগ|কাজের তালিকা/.test(q);
 if(isReminder&&isTodo)return {kind:"clarify",route:"LOCAL",message:"আপনি Reminder নাকি To-do তৈরি করতে চান?"};
 if(isReminder){
  const title=extractTitle(q,"reminder");
  const dt=extractDateTime(q);
  if(!title)return {kind:"clarify",route:"LOCAL",message:"কী বিষয়ে রিমাইন্ডার দেব? বিষয়টি লিখুন।"};
  if(!dt||dt.missingDate||dt.missingTime)return {kind:"clarify",route:"LOCAL",title,message:!dt||dt.missingDate?"কোন দিন রিমাইন্ডার দেব? তারিখ বা আজ/আগামীকাল বলুন।":"কয়টায় রিমাইন্ডার দেব? সময়টি বলুন।"};
  if(dt.invalid||dt.past)return {kind:"clarify",route:"LOCAL",title,message:"সময়টি সঠিক নয় বা ইতিমধ্যে পার হয়েছে। ভবিষ্যতের সময় দিন।"};
  return {kind:"proposal",route:"LOCAL",type:"reminder",title,triggerAt:dt.timestamp,timeLabel:dt.label,requiresConfirmation:true};
 }
 if(isTodo){
  const title=extractTitle(q,"todo");
  if(!title)return {kind:"clarify",route:"LOCAL",message:"কোন কাজটি To-do তালিকায় যোগ করব?"};
  return {kind:"proposal",route:"LOCAL",type:"todo",title,requiresConfirmation:true};
 }
 return {kind:"unsupported",route:"LOCAL",message:"এই Chrome prototype-এ কমান্ডটি এখনও সমর্থিত নয়। কোনো Cloud fallback করা হয়নি।"};
}
function loadItems(){try{return JSON.parse(localStorage.getItem(KEY)||"[]");}catch(_){return [];}}
function saveItems(items){localStorage.setItem(KEY,JSON.stringify(items));}
function routeChat(raw,provider){
 const result=parseCommand(raw);
 if(result.kind==="proposal"||result.kind==="clarify")return {route:"LOCAL",result};
 if(provider){provider(raw);return {route:"PROVIDER",result};}
 return {route:"LOCAL",result};
}
window.JarvisLocal={parseCommand,routeChat,loadItems,saveItems,KEY};
const $=id=>document.getElementById(id);let pending=null;
function renderItems(){const host=$("items"),items=loadItems();host.innerHTML="";if(!items.length){host.textContent="এখনও কোনো Demo item নেই।";return;}items.forEach(x=>{const el=document.createElement("div");el.className="item";const title=document.createElement("strong");title.textContent=(x.type==="reminder"?"Reminder: ":"To-do: ")+x.title;el.appendChild(title);if(x.timeLabel){const p=document.createElement("p");p.className="muted small";p.textContent=x.timeLabel;el.appendChild(p);}host.appendChild(el);});}
function showAnalysis(r){const box=$("analysis");const nl=String.fromCharCode(10);box.classList.remove("hidden");box.textContent="Route: "+r.route+nl+"ধরন: "+r.kind+(r.type?nl+"Type: "+(r.type==="reminder"?"Reminder":"To-do"):"")+(r.title?nl+"বিষয়: "+r.title:"")+(r.timeLabel?nl+"সময়: "+r.timeLabel:"")+(r.message?nl+r.message:"")+(r.requiresConfirmation?nl+"সংরক্ষণের আগে আপনার স্পষ্ট অনুমতি প্রয়োজন।":"");}
$("analyze").addEventListener("click",()=>{pending=parseCommand($("command").value);showAnalysis(pending);$("confirm").classList.toggle("hidden",pending.kind!=="proposal");$("status").textContent=pending.kind==="proposal"?"প্রস্তাব তৈরি হয়েছে; এখনো কিছু সংরক্ষণ করা হয়নি।":"Local clarification/unsupported response; কোনো item সংরক্ষণ হয়নি।";});
$("confirm").addEventListener("click",()=>{if(!pending||pending.kind!=="proposal")return;const items=loadItems();items.push({id:Date.now().toString(36)+Math.random().toString(36).slice(2,7),type:pending.type,title:pending.title,triggerAt:pending.triggerAt||null,timeLabel:pending.timeLabel||"",completed:false});saveItems(items);pending=null;$("confirm").classList.add("hidden");$("status").textContent="শুধু আপনার Confirm চাপার পর Demo item সংরক্ষিত হয়েছে।";renderItems();});
$("clear").addEventListener("click",()=>{$("command").value="";$("analysis").classList.add("hidden");$("confirm").classList.add("hidden");pending=null;$("status").textContent="ইনপুট পরিষ্কার করা হয়েছে।";});
$("reset").addEventListener("click",()=>{localStorage.removeItem(KEY);renderItems();$("status").textContent="Demo data মুছে ফেলা হয়েছে।";});
renderItems();
})();
if ("serviceWorker" in navigator) { window.addEventListener("load", () => navigator.serviceWorker.register("./sw.js").catch(() => {})); }
