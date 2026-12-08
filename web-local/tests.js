(function(){
"use strict";
const $=id=>document.getElementById(id);
function run(){
 const cases=[
  ["BN reminder date/time","আগামীকাল সকাল ৮টায় সাইট ভিজিটের রিমাইন্ডার দাও",r=>r.kind==="proposal"&&r.type==="reminder"&&r.route==="LOCAL"&&r.triggerAt>Date.now()],
  ["EN reminder date/time","Remind me tomorrow at 8 AM to inspect slab",r=>r.kind==="proposal"&&r.type==="reminder"&&r.route==="LOCAL"&&r.triggerAt>Date.now()],
  ["BN to-do create","একটি to do যোগ করো: রডের হিসাব যাচাই",r=>r.kind==="proposal"&&r.type==="todo"&&r.route==="LOCAL"],
  ["EN to-do create","Add a to-do: review structural drawings",r=>r.kind==="proposal"&&r.type==="todo"&&r.route==="LOCAL"],
  ["Reminder missing time asks clarification","আগামীকাল সাইট ভিজিটের রিমাইন্ডার দাও",r=>r.kind==="clarify"&&/কয়টায়/.test(r.message)],
  ["Reminder missing date asks clarification","সকাল ৮টায় সাইট ভিজিটের রিমাইন্ডার দাও",r=>r.kind==="clarify"&&/কোন দিন/.test(r.message)],
  ["To-do missing title asks clarification","একটি to do যোগ করো",r=>r.kind==="clarify"],
  ["Unsupported command does not cloud-fallback","Open Instagram",r=>r.kind==="unsupported"&&r.route==="LOCAL"],
  ["Provider not called for local reminder",null,()=>{let calls=0;const x=JarvisLocal.routeChat("আগামীকাল সকাল ৮টায় সাইট ভিজিটের রিমাইন্ডার দাও",()=>calls++);return x.route==="LOCAL"&&calls===0;}],
  ["Provider not called for local To-do",null,()=>{let calls=0;const x=JarvisLocal.routeChat("Add a to-do: review drawings",()=>calls++);return x.route==="LOCAL"&&calls===0;}],
  ["No persistence before explicit confirmation",null,()=>{const before=JarvisLocal.loadItems().length;const r=JarvisLocal.parseCommand("Add a to-do: browser persistence gate");return r.kind==="proposal"&&JarvisLocal.loadItems().length===before;}]
 ];
 let passed=0,failed=0;const out=[];
 for(const [name,input,check] of cases){try{const result=input===null?check():check(JarvisLocal.parseCommand(input));if(result){passed++;out.push("PASS  "+name);}else{failed++;out.push("FAIL  "+name);}}catch(e){failed++;out.push("FAIL  "+name+" — "+e.message);}}
 out.push("\nSummary: "+passed+" PASS, "+failed+" FAIL, "+cases.length+" TOTAL");
 $("test-results").textContent=out.join("\n");
 $("test-results").className=failed?"fail":"pass";
 return {passed,failed,total:cases.length};
}
$("run-tests").addEventListener("click",run);
window.JarvisLocalTests={run};
})();