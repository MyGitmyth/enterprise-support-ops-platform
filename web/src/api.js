import {createDemo} from "./demo";
export const DEMO = import.meta.env.MODE==="demo";
export function createBackend(){
  let token="";
  async function request(path,method="GET",body){
    const response=await fetch(path,{method,headers:{...(token?{Authorization:"Bearer "+token}:{}),...(body?{"Content-Type":"application/json"}:{})},...(body?{body:JSON.stringify(body)}:{})});
    if(!response.ok){
      const messages={400:"Invalid request",401:"Sign in again or check credentials",403:"Your role cannot perform this action",404:"Not found",409:"Conflict: reload the record or choose a valid transition"};
      throw Error(messages[response.status]||"Service request failed ("+response.status+")");
    }
    return response.json();
  }
  return {
    login:async (username,password)=>{const r=await request("/api/auth/login","POST",{username,password});token=r.accessToken;return {username:r.username,role:r.role};},
    list:()=>request("/api/incidents"),summary:()=>request("/api/incidents/summary"),
    monitor:()=>request("/api/monitor"),
    scenario:scenario=>request("/api/monitor/scenario","POST",{scenario}),
    create:body=>request("/api/incidents","POST",body),
    transition:(id,body)=>request("/api/incidents/"+encodeURIComponent(id)+"/status","PATCH",body),
    audit:id=>request("/api/incidents/"+encodeURIComponent(id)+"/audit"),
    users:()=>request("/api/users"),createUser:body=>request("/api/users","POST",body),
    logout:()=>{token="";}
  };
}
export const api=DEMO?createDemo():createBackend();
