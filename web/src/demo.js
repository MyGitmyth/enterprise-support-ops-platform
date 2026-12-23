// Browser-only deterministic adapter. It does not provide real authentication, database or JVM.
export const NEXT = {OPEN:["INVESTIGATING"],INVESTIGATING:["RESOLVED"],RESOLVED:["CLOSED","INVESTIGATING"],CLOSED:[]};
const services = scenario => {
  const bad = scenario === "TRANSACTION_TIMEOUT";
  return [
    {name:"incident-api",status:"HEALTHY",latencyMs:36,errorRate:0},
    {name:"identity",status:"HEALTHY",latencyMs:48,errorRate:0.1},
    {name:"transaction-processor",status:bad?"DEGRADED":"HEALTHY",latencyMs:bad?1540:85,errorRate:bad?12.4:0.2},
    {name:"redis-cache",status:"HEALTHY",latencyMs:4,errorRate:0}
  ];
};
const transactions = scenario=>{
  const bad=scenario==="TRANSACTION_TIMEOUT";
  return [
    {id:"TX-10481",service:"transaction-processor",status:bad?"FAILED":"SUCCESS",durationMs:bad?2100:80,detail:bad?"Synthetic downstream timeout":"Simulated processing ok"},
    {id:"TX-10482",service:"transaction-processor",status:bad?"RETRYING":"SUCCESS",durationMs:bad?1490:91,detail:bad?"Synthetic retry queued":"Simulated processing ok"},
    {id:"TX-10483",service:"identity",status:"SUCCESS",durationMs:48,detail:"Simulated validation ok"}
  ];
};
export function createDemo(){
  let user={username:"analyst",role:"ANALYST"},scenario="HEALTHY",events=[],id=3;
  const stamp=()=>new Date().toISOString();
  const incident=(id,title,service,severity,status,description,owner,version=0)=>({id,title,service,severity,status,description,owner,version,createdAt:stamp(),updatedAt:stamp()});
  let incidents=[
    incident("OPS-002","Intermittent identity validation timeouts","identity","P2","INVESTIGATING","Synthetic review of intermittent validation latency.","analyst",1),
    incident("OPS-001","Review cache refresh behavior","redis-cache","P3","OPEN","Fictional cache refresh verification.","analyst")
  ];
  let audit=new Map(incidents.map(i=>[i.id,[{actor:"analyst",action:"CREATED",note:"Fictional seed incident",occurredAt:stamp()}]]));
  let users=[{username:"admin",role:"ADMIN"},{username:"analyst",role:"ANALYST"},{username:"viewer",role:"VIEWER"}];
  const writable=()=>{if(user.role==="VIEWER")throw Error("Viewer role cannot change incidents or scenarios.");};
  const admin=()=>{if(user.role!=="ADMIN")throw Error("Admin role required.");};
  const lookup=id=>{let found=incidents.find(i=>i.id===id);if(!found)throw Error("Incident not found");return found;};
  const view=()=>({mode:"BROWSER_SIMULATION",snapshot:{scenario,services:services(scenario),transactions:transactions(scenario)},events:[...events]});
  return {
    login:async (username)=>{const found=users.find(u=>u.username===username);if(!found)throw Error("Choose a fictional demo role.");user={...found};return user;},
    list:async()=>incidents.map(i=>({...i})),
    summary:async()=>({active:incidents.filter(i=>["OPEN","INVESTIGATING"].includes(i.status)).length,critical:incidents.filter(i=>i.severity==="P1"&&["OPEN","INVESTIGATING"].includes(i.status)).length,resolved:incidents.filter(i=>["RESOLVED","CLOSED"].includes(i.status)).length}),
    monitor:async()=>view(),
    scenario:async next=>{writable();if(!["HEALTHY","TRANSACTION_TIMEOUT","RECOVERED"].includes(next))throw Error("Invalid scenario");scenario=next;events.unshift({actor:user.username,timestamp:stamp(),scenario,detail:next==="TRANSACTION_TIMEOUT"?"Synthetic downstream timeout induced":next==="RECOVERED"?"Synthetic recovery confirmed":"Baseline restored"});events=events.slice(0,100);return view();},
    create:async c=>{writable();if(!c.title?.trim()||c.title.length>160||!c.description?.trim()||c.description.length>2000||!["P1","P2","P3","P4"].includes(c.severity)||!services(scenario).some(s=>s.name===c.service))throw Error("Invalid incident fields.");
      const row=incident("OPS-"+String(id++).padStart(3,"0"),c.title.trim(),c.service,c.severity,"OPEN",c.description.trim(),user.username);
      incidents.unshift(row);audit.set(row.id,[{actor:user.username,action:"CREATED",note:"Incident reported",occurredAt:stamp()}]);return {...row};},
    transition:async (id,{status,version,note})=>{writable();const i=lookup(id);if(version!==i.version)throw Error("Stale version; reload.");if(!NEXT[i.status]?.includes(status)||!note?.trim()||note.length>1000)throw Error("Invalid transition.");const previous=i.status;Object.assign(i,{status,version:i.version+1,updatedAt:stamp()});audit.get(id).push({actor:user.username,action:previous+"_TO_"+status,note,occurredAt:stamp()});return {...i};},
    audit:async id=>{lookup(id);return [...audit.get(id)];},
    users:async()=>{admin();return users.map(u=>({...u}));},
    createUser:async ({username,password,role})=>{admin();if(!/^[a-z0-9][a-z0-9_-]{2,63}$/.test(username)||!["ANALYST","VIEWER"].includes(role)||password.length<12||users.some(u=>u.username===username))throw Error("Invalid or duplicate fictional user.");const u={username,role};users.push(u);return {...u};}
  };
}
