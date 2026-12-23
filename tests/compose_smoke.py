"""Exercise real standalone Java services through the actual Nginx reverse proxy."""
from pathlib import Path
from urllib.request import Request, urlopen
from urllib.error import HTTPError, URLError
import json
import os
import time
import subprocess
from concurrent.futures import ThreadPoolExecutor
from statistics import median

base="http://127.0.0.1:8080"
env=dict(line.split("=",1) for line in Path(".env").read_text().splitlines() if line.strip())
password=env["OPS_DEMO_PASSWORD"]
def req(path,method="GET",body=None,token=None,expected=200):
    headers={"Content-Type":"application/json"}
    if token: headers["Authorization"]="Bearer "+token
    request=Request(base+path,data=json.dumps(body).encode() if body is not None else None,headers=headers,method=method)
    try:
        with urlopen(request,timeout=8) as r:
            assert r.status==expected,(path,r.status,expected)
            return json.load(r)
    except HTTPError as e:
        if e.code!=expected: raise AssertionError((path,e.code,expected)) from None
        return None

def login(user):
    return req("/api/auth/login","POST",{"username":user,"password":password})["accessToken"]

def ready():
    for _ in range(100):
        try:
            analyst=login("analyst")
            req("/api/monitor",token=analyst)
            return analyst
        except (AssertionError,URLError,OSError):
            time.sleep(3)
    raise RuntimeError("Java services failed startup")

def redis_keys():
    result=subprocess.run(["docker","compose","exec","-T","redis","redis-cli","--scan","--pattern","summary::*"],capture_output=True,text=True,check=True)
    return [x for x in result.stdout.splitlines() if x.strip()]

def main():
    analyst=ready()
    viewer=login("viewer")
    req("/api/incidents",expected=401)
    req("/api/monitor/scenario","POST",{"scenario":"TRANSACTION_TIMEOUT"},token=viewer,expected=403)
    initial=req("/api/incidents/summary",token=analyst)
    assert redis_keys(),"Redis summary cache entry missing"
    bad=req("/api/monitor/scenario","POST",{"scenario":"TRANSACTION_TIMEOUT"},analyst)
    assert bad["snapshot"]["services"][2]["status"]=="DEGRADED"
    assert bad["snapshot"]["transactions"][0]["status"]=="FAILED"
    incident={"title":"CI fictional processor timeout","service":"transaction-processor","severity":"P1","description":"Synthetic event for integration verification"}
    req("/api/incidents","POST",incident,viewer,403)
    r=req("/api/incidents","POST",incident,analyst,201)
    assert not redis_keys(),"Expected cache eviction after commit"
    assert req("/api/incidents/summary",token=analyst)["active"]==initial["active"]+1
    route=f"/api/incidents/{r['id']}/status"
    req(route,"PATCH",{"status":"CLOSED","version":0,"note":"invalid skip"},analyst,409)
    r=req(route,"PATCH",{"status":"INVESTIGATING","version":0,"note":"Synthetic investigation"},analyst)
    req(route,"PATCH",{"status":"RESOLVED","version":0,"note":"stale update"},analyst,409)
    recovered=req("/api/monitor/scenario","POST",{"scenario":"RECOVERED"},analyst)
    assert recovered["snapshot"]["services"][2]["status"]=="HEALTHY"
    r=req(route,"PATCH",{"status":"RESOLVED","version":1,"note":"Synthetic recovery confirmed"},analyst)
    audit=req("/api/incidents/"+r["id"]+"/audit",token=viewer)
    assert len(audit)==3 and audit[-1]["actor"]=="analyst"
    assert req("/api/incidents/summary",token=analyst)["active"]==initial["active"]
    # Restart the Java incident service and verify MySQL persistence.
    subprocess.run(["docker","compose","restart","incident-api","web"],check=True)
    analyst=ready()
    persisted=req("/api/incidents/"+r["id"],token=analyst)
    assert persisted["status"]=="RESOLVED" and persisted["version"]==2
    def read(_):
        start=time.perf_counter()
        req("/api/incidents/summary",token=analyst)
        return (time.perf_counter()-start)*1000
    with ThreadPoolExecutor(max_workers=8) as p: times=list(p.map(read,range(50)))
    result={"mode":"local Docker smoke, synthetic incident/transaction workload; no employer or production data",
            "mysql_persistence_after_restart":True,"redis_cache_materialized_and_evicted":True,
            "real_jwt_cross_service":True,"viewer_write_denied":True,"invalid_and_stale_transitions_rejected":True,
            "audit_events":len(audit),"recovered":True,"requests":len(times),"concurrency":8,
            "p50_ms":round(median(times),3),"p95_ms":round(sorted(times)[47],3)}
    Path("integration-results.json").write_text(json.dumps(result,indent=2)+"\n")
    print(json.dumps(result,indent=2))
if __name__=="__main__":main()
