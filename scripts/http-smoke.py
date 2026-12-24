#!/usr/bin/env python3
"""Run real HTTP assertions on a disposable, locally bound, synthetic payroll DB.
This script writes demo employee data. Do not run against production/public URLs.
"""
import argparse, base64, csv, json, sys, urllib.request, urllib.error
from datetime import datetime, timezone
from urllib.parse import urlparse

p=argparse.ArgumentParser()
p.add_argument("--base",default="http://127.0.0.1:8080")
p.add_argument("--report",default="docs/http-smoke-results.csv")
p.add_argument("--hr-password",default="hr-demo")
p.add_argument("--allow-write-demo",action="store_true")
args=p.parse_args()
u=urlparse(args.base)
if not args.allow_write_demo or u.hostname not in ("127.0.0.1","localhost","::1"):
    sys.exit("Refusing: provide --allow-write-demo and a loopback disposable test server.")
timestamp=datetime.now(timezone.utc).isoformat()
rows=[]
def auth(role):
    if not role:return {}
    value=role if ":" in role else role+":"+(args.hr_password if role=="hr" else "viewer-demo")
    return {"Authorization":"Basic "+base64.b64encode(value.encode()).decode()}
def call(cid,method,path,code,expect,check=lambda _:True,role="viewer",body=None):
    headers=auth(role)
    if body is not None:headers["Content-Type"]="application/json"
    req=urllib.request.Request(args.base.rstrip("/")+path,data=json.dumps(body).encode() if body is not None else None,headers=headers,method=method)
    try:
        with urllib.request.urlopen(req,timeout=12) as r:
            got=r.status;raw=r.read().decode()
    except urllib.error.HTTPError as error:
        got=error.code;raw=error.read().decode()
    except Exception as error:
        got=0;raw=repr(error)
    try: parsed=json.loads(raw)
    except json.JSONDecodeError: parsed=raw
    try: passed=got==code and bool(check(parsed))
    except Exception:passed=False
    brief=json.dumps(parsed,ensure_ascii=True,separators=(",",":"))[:850] if not isinstance(parsed,str) else parsed[:200].replace("\n"," ")
    rows.append([cid,method,path,"HTTP "+str(code)+"; "+expect, "HTTP "+str(got)+"; "+brief,"PASS" if passed else "FAIL",timestamp])
    print(("PASS" if passed else "FAIL"),cid,method,path,got,flush=True)
    if not passed: print("  Expected:",expect,"\n  Actual:",brief,flush=True)
    return parsed
unique=datetime.now(timezone.utc).strftime("%H%M%S")
deptcode="QA"+unique
empcode="QA-"+unique
month="2026-10"
call("UI-01","GET","/",200,"HTML dashboard entry",lambda j:isinstance(j,str) and "signup-form" in j and "login-form" in j,role=None)
call("SYS-01","GET","/actuator/health",200,"UP",lambda j:j.get("status")=="UP",role=None)
call("API-01","GET","/api/session",200,"read-only role",lambda j:j["canWrite"] is False)
d=call("API-02","POST","/api/departments",201,"department created",lambda j:j["code"]==deptcode,role="hr",body={"code":deptcode,"name":"Smoke department"})
if "id" not in d:sys.exit("Test fixture creation failed")
did=d["id"]
call("API-03","GET","/api/departments",200,"directory includes fixture",lambda j:any(x["id"]==did for x in j))
call("API-04","GET",f"/api/departments/{did}",200,"correct code",lambda j:j["code"]==deptcode)
call("API-05","PUT",f"/api/departments/{did}",200,"updated department name",lambda j:j["name"]=="Smoke QA",role="hr",body={"code":deptcode,"name":"Smoke QA"})
emp={"employeeCode":empcode,"fullName":"Smoke Test Fictional","email":empcode.lower()+"@example.invalid","jobTitle":"QA","departmentId":did,"basicPay":12000.25,"allowances":500.25,"deductions":250.50,"active":True}
e=call("API-06","POST","/api/employees",201,"net 12250.00",lambda j:j["netPay"]==12250,role="hr",body=emp)
if "id" not in e:sys.exit("Test fixture employee failed")
eid=e["id"]
call("API-07","GET",f"/api/employees?q={empcode}&departmentId={did}",200,"1 matching employee",lambda j:len(j)==1 and j[0]["id"]==eid)
call("API-08","GET",f"/api/employees/{eid}",200,"gross 12500.50",lambda j:j["grossPay"]==12500.5)
run={"month":month,"departmentId":did}
r=call("API-09","POST","/api/payroll/runs",200,"1 generated, exact net",lambda j:j["generated"]==1 and j["generatedNet"]==12250,role="hr",body=run)
if not r.get("generatedIds"):sys.exit("Test fixture payslip failed")
sid=r["generatedIds"][0]
call("EDGE-01","POST","/api/payroll/runs",200,"rerun skips existing",lambda j:j["generated"]==0 and j["alreadyGenerated"]==1,role="hr",body=run)
call("API-10","GET",f"/api/payslips?month={month}&departmentCode={deptcode}",200,"1 payslip",lambda j:len(j)==1 and j[0]["id"]==sid)
call("API-11","GET",f"/api/payslips/{sid}",200,"exact gross and net",lambda j:j["grossPay"]==12500.5 and j["netPay"]==12250)
call("API-12","GET",f"/api/employees/{eid}/payslips",200,"history retains generated payslip",lambda j:len(j)==1 and j[0]["month"]==month)
call("API-13","GET","/api/payroll/months",200,"month available",lambda j:month in j)
call("API-14","GET",f"/api/reports/departments?month={month}",200,"cost centre aggregate",lambda j:any(x["departmentCode"]==deptcode and x["net"]==12250 for x in j))
call("API-15","GET",f"/api/reports/departments/{deptcode}?month={month}",200,"department totals",lambda j:j["employees"]==1 and j["gross"]==12500.5)
call("API-16","GET",f"/api/dashboard?month={month}",200,"dashboard aggregate covers smoke fixture",lambda j:j["payslips"]>=1 and j["net"]>=12250)
revised=dict(emp,basicPay=20000,fullName="Updated Synthetic")
call("API-17","PUT",f"/api/employees/{eid}",200,"modified employee compensation",lambda j:j["basicPay"]==20000,role="hr",body=revised)
call("EDGE-02","GET",f"/api/payslips/{sid}",200,"historic net unchanged",lambda j:j["netPay"]==12250 and j["employeeName"]=="Smoke Test Fictional")
call("API-18","PATCH",f"/api/employees/{eid}/active",200,"employee inactive",lambda j:j["active"] is False,role="hr",body={"active":False})
call("EDGE-03","POST","/api/payroll/runs",200,"inactive excluded in next period",lambda j:j["eligible"]==0,role="hr",body={"month":"2026-09","departmentId":did})
call("EDGE-04","POST","/api/employees",400,"negative basic rejected",role="hr",body=dict(emp,basicPay=-5))
call("EDGE-05","POST","/api/employees",400,"deductions higher than gross rejected",role="hr",body=dict(emp,basicPay=10,allowances=0,deductions=20))
call("EDGE-06","POST","/api/departments",409,"duplicate code rejected",role="hr",body={"code":deptcode,"name":"Repeat"})
call("EDGE-07","POST","/api/payroll/runs",400,"invalid month rejected",role="hr",body={"month":"2026-13"})
call("EDGE-08","POST","/api/payroll/runs",403,"viewer denied write",body=run)
call("EDGE-09","GET","/api/employees",401,"unauthenticated request rejected",role=None)
call("EDGE-10","GET","/api/payslips/99999999",404,"missing resource not found")
username="smoke_reader_"+unique
password="Demo!Only2026"
credentials=username+":"+password
call("API-19","POST","/api/signup",201,"new read-only viewer, no password echoed",lambda j:j=={"username":username,"role":"VIEWER"},role=None,body={"username":username,"password":password})
call("SIGNUP-02","GET","/api/session",200,"new account login and viewer role",lambda j:j["username"]==username and j["canWrite"] is False and j["roles"]==["ROLE_VIEWER"],role=credentials)
call("SIGNUP-03","GET","/api/dashboard",200,"new user can load authorized dashboard",lambda j:"employees" in j,role=credentials)
call("SIGNUP-04","POST","/api/payroll/runs",403,"new user denied write",role=credentials,body=run)
call("SIGNUP-05","POST","/api/signup",409,"case-insensitive duplicate rejected",role=None,body={"username":username.upper(),"password":"Different!2026"})
call("SIGNUP-06","GET","/api/session",401,"incorrect password rejected",role=username+":Different!2026")
call("SIGNUP-07","POST","/api/signup",400,"short password rejected",role=None,body={"username":"invalid_reader","password":"short"})
call("SIGNUP-08","POST","/api/signup",400,"invalid username rejected",role=None,body={"username":"a-","password":password})
call("SIGNUP-09","POST","/api/signup",400,"role escalation rejected",role=None,body={"username":"escalation_"+unique,"password":password,"role":"HR"})
call("SIGNUP-10","POST","/api/signup",400,"reserved HR username violates minimum length",role=None,body={"username":"hr","password":password})
call("SIGNUP-11","GET","/api/session",401,"client credential cleared; auth required",role=None)
call("SIGNUP-12","GET","/api/dashboard",401,"dashboard denied after client sign-out",role=None)
call("BOUNDARY-01","POST","/api/signup",400,"seven-character password rejected",role=None,body={"username":"seven_"+unique,"password":"Demo123"})
boundary_username="eight_"+unique
call("BOUNDARY-02","POST","/api/signup",201,"eight-character password accepted",lambda j:j["username"]==boundary_username and j["role"]=="VIEWER",role=None,body={"username":boundary_username,"password":"Demo!123"})
call("BOUNDARY-03","GET","/api/session",200,"eight-character password authenticates read-only account",lambda j:j["username"]==boundary_username and j["canWrite"] is False,role=boundary_username+":Demo!123")
with open(args.report,"w",newline="",encoding="utf-8") as f:
    csv.writer(f).writerows([["Check ID","Method","Path","Expected","Observed (response excerpt)","Result","UTC execution time"],*rows])
passed=sum(x[5]=="PASS" for x in rows)
print(f"RESULT: {passed}/{len(rows)} passed. Report {args.report}")
sys.exit(0 if passed==len(rows) else 1)
