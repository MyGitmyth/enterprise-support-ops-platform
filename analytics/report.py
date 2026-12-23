"""Synthetic ETL data quality report, not employer data or production metrics."""
from pathlib import Path
import argparse
import json
import numpy as np
import pandas as pd

def report(path):
    df=pd.read_csv(path,dtype={"id":"string","service":"string","status":"string"})
    rows=len(df)
    duplicate=df.duplicated(subset="id",keep="first")
    data=df.loc[~duplicate].copy()
    data["duration_ms"]=pd.to_numeric(data["duration_ms"],errors="coerce")
    valid=(data["id"].notna() & data["service"].isin(["transaction-processor","identity","incident-api","redis-cache"])
           & data["status"].isin(["SUCCESS","FAILED","RETRYING"]) & np.isfinite(data["duration_ms"]) & data["duration_ms"].ge(0))
    good=data.loc[valid]
    services=[]
    for name,g in good.groupby("service",sort=True):
        services.append({"service":name,"transactions":len(g),
                         "failed":int(g["status"].eq("FAILED").sum()),
                         "retrying":int(g["status"].eq("RETRYING").sum()),
                         "p95_ms":round(float(np.percentile(g["duration_ms"],95)),2)})
    return {"input_rows":rows,"duplicate_ids":int(duplicate.sum()),"rejected_rows":int((~valid).sum()),"accepted_rows":len(good),"services":services}

if __name__=="__main__":
    p=argparse.ArgumentParser();p.add_argument("--input",type=Path,default=Path(__file__).with_name("transactions.csv"));p.add_argument("--output",type=Path);a=p.parse_args()
    text=json.dumps(report(a.input),indent=2)
    print(text)
    if a.output:a.output.write_text(text+"\n")
