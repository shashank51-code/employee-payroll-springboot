"use strict";
const $=(id)=>document.getElementById(id), apiBase=(window.LEDGERPAY_API_BASE||"").replace(/\/$/,"");
const state={auth:null,session:null,view:"dashboard",month:currentMonth(),departments:[],employees:[],payslips:[]};
function currentMonth(){const d=new Date();return d.getFullYear()+"-"+String(d.getMonth()+1).padStart(2,"0")}
const currency=new Intl.NumberFormat("en-IN",{style:"currency",currency:"INR",maximumFractionDigits:2});
const cash=(n)=>currency.format(Number(n||0));
const moneyShort=(n)=>new Intl.NumberFormat("en-IN",{style:"currency",currency:"INR",maximumFractionDigits:0}).format(Number(n||0));
const monthLabel=(m)=>new Date(m+"-01T00:00:00").toLocaleDateString("en-IN",{month:"long",year:"numeric"});
const esc=(s)=>String(s??"").replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
const json=(form)=>Object.fromEntries(new FormData(form).entries());
const query=(obj)=>{const params=new URLSearchParams(Object.entries(obj).filter(([_,v])=>v!==undefined&&v!==null&&v!==""));return params.size?"?"+params:""};
async function api(path,{method="GET",body}={}){
    const response=await fetch(apiBase+"/api"+path,{method,headers:{...(state.auth?{Authorization:state.auth}:{}),...(body!==undefined?{"Content-Type":"application/json"}:{})},...(body!==undefined?{body:JSON.stringify(body)}:{})});
    let result;try{result=await response.json()}catch{result={message:"Server response could not be read"}}
    if(!response.ok){const details=Object.entries(result.fields||{}).map(([k,v])=>k+": "+v).join("; ");throw new Error((result.message||"Request failed ("+response.status+")")+(details?" — "+details:""))}
    return result;
}
function toast(message,error=false){const t=$("toast");t.textContent=message;t.classList.toggle("error",error);t.hidden=false;clearTimeout(toast.timer);toast.timer=setTimeout(()=>t.hidden=true,4000)}
async function login(username,password){try{
    $("login-error").textContent="";
    state.auth="Basic "+btoa(String.fromCharCode(...new TextEncoder().encode(username+":"+password)));
    state.session=await api("/session");$("login").hidden=true;$("app").hidden=false;
    $("role-chip").textContent=state.session.canWrite?"HR administrator":"Read-only viewer";$("avatar").textContent=state.session.username.charAt(0).toUpperCase();
    await switchView("dashboard");
}catch(err){state.auth=null;$("login-error").textContent=err.message}}
$("login-form").addEventListener("submit",e=>{e.preventDefault();const values=json(e.currentTarget),button=e.currentTarget.querySelector("button");button.disabled=true;login(values.username,values.password).finally(()=>button.disabled=false)});
function authMode(signup){
    $("login-form").hidden=signup;$("signup-form").hidden=!signup;
    $("signup-prompt").hidden=signup;$("login-prompt").hidden=!signup;
    $("auth-title").textContent=signup?"Create your account":"Welcome to LedgerPay";
    $("auth-description").textContent=signup?"Explore this synthetic payroll workspace with your own read-only viewer account.":"Sign in with your workspace role or explore the synthetic read-only demo.";
    $("login-error").textContent="";$("signup-message").textContent="";
}
$("show-signup").onclick=()=>{authMode(true);$("signup-form").elements.username.focus()};
$("show-login").onclick=()=>{authMode(false);$("login-form").elements.username.focus()};
$("signup-form").onsubmit=async e=>{
    e.preventDefault();const form=e.currentTarget,v=json(form),button=form.querySelector("button");
    $("login-error").textContent="";$("signup-message").textContent="";
    if(v.password!==v.confirmPassword){$("login-error").textContent="Passwords do not match.";return}
    button.disabled=true;
    try{
        const result=await api("/signup",{method:"POST",body:{username:v.username,password:v.password}});
        form.reset();authMode(false);$("login-form").elements.username.value=result.username;
        $("signup-message").textContent="Account created! Sign in with your new password.";
        $("login-form").elements.password.focus();
    }catch(err){$("login-error").textContent=err.message}finally{button.disabled=false}
};
$("demo-login").onclick=()=>login("viewer","viewer-demo");
function signout(){++viewEpoch;state.auth=null;state.session=null;$("app").hidden=true;$("login").hidden=false;$("login-form").reset();$("signup-form").reset();authMode(false);$("content").innerHTML="";$("modal").close()}
$("logout").onclick=signout;$("avatar").onclick=()=>{if(confirm("Sign out of LedgerPay?"))signout()};$("avatar").setAttribute("title","Sign out");
const canWrite=()=>state.session?.canWrite===true;
const readNotice=()=>canWrite()?"":'<p class="notice">Read-only portfolio access. You can explore synthetic employee data, payroll history and reports. Adding/editing employees and generating payroll requires HR access.</p>';
const headings={dashboard:"Overview",employees:"Employees",departments:"Departments",payroll:"Payroll runs",payslips:"Payslips",reports:"Reports"};
document.querySelectorAll(".nav-button").forEach(b=>b.onclick=()=>switchView(b.dataset.view));
let viewEpoch=0;
async function switchView(view){state.view=view;const epoch=++viewEpoch;$("crumb").textContent=headings[view];document.querySelectorAll(".nav-button").forEach(b=>b.classList.toggle("active",b.dataset.view===view));$("content").innerHTML="<div class='loading'>Loading workspace…</div>";try{
    if(view==="dashboard")await dashboard(epoch);
    else if(view==="employees")await employees(epoch);
    else if(view==="departments")await departments(epoch);
    else if(view==="payroll")await payroll(epoch);
    else if(view==="payslips")await payslips(epoch);
    else if(view==="reports")await reports(epoch);
}catch(err){if(epoch===viewEpoch)$("content").innerHTML='<div class="error-card">'+esc(err.message)+'<br><button class="secondary" id="retry-view" style="margin-top:12px">Try again</button></div>';const retry=$("retry-view");if(retry)retry.onclick=()=>switchView(view)}}
const live=(e)=>e===viewEpoch;
function head(title,subtitle,action="",kicker="PAYROLL WORKSPACE"){return '<div class="page-head"><div><p class="eyebrow">'+esc(kicker)+'</p><h1>'+esc(title)+'</h1><p class="muted">'+esc(subtitle)+'</p></div><div class="actions">'+action+'</div></div>'}
const monthSelect=()=>'<label><span class="small muted">Pay period</span><input class="month-control" id="month" type="month" min="2000-01" max="2100-12" value="'+esc(state.month)+'" aria-label="Pay period"></label>';
function bindMonth(view){const input=$("month");if(input)input.onchange=()=>{if(input.value){state.month=input.value;switchView(view)}}}
function table(headers,rows,empty="No records found for these filters."){return '<div class="table-wrap"><table class="data-table"><thead><tr>'+headers.map(x=>"<th scope='col'>"+esc(x)+"</th>").join("")+'</tr></thead><tbody>'+(rows.length?rows.join(""):'<tr><td class="empty" colspan="'+headers.length+'">'+esc(empty)+'</td></tr>')+'</tbody></table></div>'}
function stat(label,value,icon,foot,featured=false){return '<div class="stat'+(featured?" primary-stat":"")+'"><div class="stat-top">'+esc(label)+'<span class="stat-icon" aria-hidden="true">'+icon+'</span></div><strong class="stat-val">'+esc(value)+'</strong><span class="stat-foot">'+esc(foot)+'</span></div>'}
function moneyCell(x){return '<td class="num">'+esc(cash(x))+'</td>'}
function nameCell(name,id){return '<td><strong>'+esc(name)+'</strong><span class="id-label">'+esc(id)+'</span></td>'}
function deptOptions(value="",all=true){return (all?'<option value="">All departments</option>':'<option value="">Choose a department</option>')+state.departments.map(d=>'<option value="'+d.id+'" '+(String(value)===String(d.id)?"selected":"")+'>'+esc(d.name+" · "+d.code)+'</option>').join("")}
async function dashboard(epoch){let d=await api("/dashboard"+query({month:state.month}));if(!live(epoch))return;
  const max=Math.max(1,...d.reports.map(r=>Number(r.net)));const pct=Number(d.gross)?Math.max(0,Math.min(100,Number(d.net)/Number(d.gross)*100)):0;
  $("content").innerHTML=head("Payroll overview","Your monthly compensation picture, at a glance.",monthSelect())+readNotice()+
   '<div class="stat-grid">'+stat("Net payroll",moneyShort(d.net),"₹",monthLabel(d.month),true)+stat("Active employees",String(d.activeEmployees),"♙",d.employees+" total employee records")+stat("Deductions",moneyShort(d.deductions),"−","From gross compensation")+stat("Payslips generated",String(d.payslips),"▱",d.departments+" departments")+'</div>'+
   '<div class="grid-two"><section class="card"><div class="card-head"><div><h3>Department payroll</h3><p class="muted">Net pay by department · '+esc(monthLabel(d.month))+'</p></div><span class="pill">INR</span></div>'+
   (d.reports.length?d.reports.map(r=>'<div class="bar-row"><div class="bar-head"><span>'+esc(r.departmentName)+'</span><b>'+esc(moneyShort(r.net))+'</b></div><div class="track" role="img" aria-label="'+esc(r.departmentName+" net pay "+cash(r.net))+'"><div class="bar" style="width:'+Math.max(0,Number(r.net)/max*100)+'%"></div></div></div>').join(""):'<p class="empty">No payroll generated this period.</p>')+
   '</section><section class="card"><div class="card-head"><div><h3>Payroll breakdown</h3><p class="muted">Gross compensation allocation</p></div></div><div class="breakdown"><div class="donut" style="--pct:'+pct+'%" role="img" aria-label="'+pct.toFixed(1)+' percent net pay"><div><strong>'+pct.toFixed(1)+'%</strong><small>Net pay</small></div></div></div><div class="legend"><div class="legend-line"><span><i class="legend-dot"></i> Net pay</span><b>'+esc(cash(d.net))+'</b></div><div class="legend-line"><span><i class="legend-dot light"></i> Deductions</span><b>'+esc(cash(d.deductions))+'</b></div><div class="legend-line"><span class="muted">Total gross</span><b>'+esc(cash(d.gross))+'</b></div></div></section></div>'+
   '<section class="card table-card"><div class="card-head table-header"><div><h3>Recent payslips</h3><p class="muted">Generated for '+esc(monthLabel(d.month))+'</p></div><button class="quiet" id="all-payslips">View history →</button></div>'+table(["Employee","Department","Net pay",""],d.recentPayslips.map(p=>'<tr>'+nameCell(p.employeeName,p.employeeCode)+'<td>'+esc(p.departmentName)+'</td>'+moneyCell(p.netPay)+'<td><button class="table-action" data-slip="'+p.id+'">View payslip ↗</button></td></tr>'),'Payroll has not been generated for this month.')+'</section>';
  bindMonth("dashboard");$("all-payslips").onclick=()=>switchView("payslips");bindSlips()
}
async function employees(epoch){
  state.departments=await api("/departments");if(!live(epoch))return;
  $("content").innerHTML=head("Employee directory","Manage staff profiles, departments and monthly compensation.",canWrite()?'<button class="primary" id="new-employee">＋ Add employee</button>':"")+readNotice()+
   '<section class="card table-card"><div class="table-header"><div class="toolbar"><input id="employee-q" type="search" placeholder="Search name, ID or title" aria-label="Search employees"><select id="employee-dept" aria-label="Department">'+deptOptions()+'</select><select id="employee-active" aria-label="Employment status"><option value="">All statuses</option><option value="true">Active</option><option value="false">Inactive</option></select><span class="count" id="employee-count"></span></div></div><div id="employee-table" class="loading">Loading employee records…</div></section>';
  const refresh=async()=>{try{const filters={q:$("employee-q").value,departmentId:$("employee-dept").value,active:$("employee-active").value};
    const result=await api("/employees"+query(filters));if(!live(epoch))return;state.employees=result;$("employee-count").textContent=result.length+" records";$("employee-table").className="";$("employee-table").innerHTML=table(["Employee","Department","Position","Net / month","Status",""],result.map(e=>'<tr>'+nameCell(e.fullName,e.employeeCode)+'<td>'+esc(e.department.name)+'</td><td>'+esc(e.jobTitle)+'</td>'+moneyCell(e.netPay)+'<td><span class="pill '+(e.active?"":"inactive")+'">'+(e.active?"Active":"Inactive")+'</span></td><td><button class="table-action" data-employee="'+e.id+'">'+(canWrite()?"Edit":"Details")+' ↗</button></td></tr>'));
    document.querySelectorAll("[data-employee]").forEach(b=>b.onclick=()=>openEmployee(Number(b.dataset.employee)))
  }catch(err){toast(err.message,true)}};
  let timer;$("employee-q").oninput=()=>{clearTimeout(timer);timer=setTimeout(refresh,220)};$("employee-dept").onchange=refresh;$("employee-active").onchange=refresh;if($("new-employee"))$("new-employee").onclick=()=>openEmployee(null);await refresh()
}
function openDialog(title,html){$("modal-title").textContent=title;$("modal-body").innerHTML=html;$("modal").showModal()}
$("modal-close").onclick=()=>$("modal").close();
function dlgError(message){const target=$("dialog-error");if(target)target.textContent=message;else toast(message,true)}
async function openEmployee(id){try{
 let e=id?await api("/employees/"+id):{employeeCode:"",fullName:"",email:"",jobTitle:"",department:{id:""},basicPay:"",allowances:"0",deductions:"0",active:true};
 if(!canWrite()){openDialog(e.fullName,'<div class="sheet-meta">'+esc(e.employeeCode+" · "+e.jobTitle+" · "+e.department.name)+'</div><div class="sheet-row"><span>Basic pay</span><strong>'+esc(cash(e.basicPay))+'</strong></div><div class="sheet-row"><span>Allowances</span><strong>'+esc(cash(e.allowances))+'</strong></div><div class="sheet-row"><span>Deductions</span><strong>'+esc(cash(e.deductions))+'</strong></div><div class="sheet-total">Estimated net pay <strong>'+esc(cash(e.netPay))+'</strong></div>');return}
 const field=(label,name,val,type="text",extra="")=>'<label>'+label+'<input name="'+name+'" type="'+type+'" value="'+esc(val)+'" required '+extra+'></label>';
 const pay=(label,name,val)=>field(label,name,val,"number",'min="0" max="9999999999.99" step="0.01"');
 openDialog(id?"Edit employee":"Add employee",'<form id="employee-form" class="dialog-form"><div class="fields">'+field("Employee ID","employeeCode",e.employeeCode,"text",'maxlength="24" pattern="[A-Za-z0-9-]+"')+field("Full name","fullName",e.fullName,"text",'maxlength="100"')+field("Email (fictional demo only)","email",e.email,"email",'maxlength="160"')+field("Job title","jobTitle",e.jobTitle,"text",'maxlength="80"')+'<label>Department<select name="departmentId" required>'+deptOptions(e.department.id,false)+'</select></label><label>Status<select name="active"><option value="true" '+(e.active?"selected":"")+'>Active</option><option value="false" '+(!e.active?"selected":"")+'>Inactive</option></select></label>'+pay("Basic pay","basicPay",e.basicPay)+pay("Allowances","allowances",e.allowances)+pay("Deductions","deductions",e.deductions)+'<div class="notice">Net pay = basic + allowances − deductions.<br>Historical payslips remain unchanged.</div></div><p id="dialog-error" role="alert" class="error-text"></p><div class="dialog-actions"><button type="button" id="cancel-dialog" class="secondary">Cancel</button><button type="submit" class="primary">'+(id?"Save changes":"Add employee")+'</button></div></form>');
 $("cancel-dialog").onclick=()=>$("modal").close();$("employee-form").onsubmit=async ev=>{ev.preventDefault();const btn=ev.currentTarget.querySelector("[type=submit]");btn.disabled=true;try{const v=json(ev.currentTarget);v.departmentId=Number(v.departmentId);v.active=v.active==="true";["basicPay","allowances","deductions"].forEach(k=>v[k]=Number(v[k]));await api("/employees"+(id?"/"+id:""),{method:id?"PUT":"POST",body:v});$("modal").close();toast("Employee saved.");await switchView("employees")}catch(err){dlgError(err.message)}finally{btn.disabled=false}}
}catch(err){toast(err.message,true)}}
async function departments(epoch){const ds=await api("/departments");if(!live(epoch))return;state.departments=ds;
 $("content").innerHTML=head("Departments","Group employees and track payroll by cost centre.",canWrite()?'<button id="new-department" class="primary">＋ Add department</button>':"")+readNotice()+
 '<section class="card table-card"><div class="table-header"><div class="card-head"><div><h3>Department directory</h3><p class="muted">'+ds.length+' departments in your workspace</p></div></div></div>'+table(["Code","Department",""],ds.map(d=>'<tr><td><span class="pill">'+esc(d.code)+'</span></td><td>'+esc(d.name)+'</td><td>'+(canWrite()?'<button class="table-action" data-dept="'+d.id+'">Edit ↗</button>':'—')+'</td></tr>'))+'</section>';
 if($("new-department"))$("new-department").onclick=()=>openDepartment(null);document.querySelectorAll("[data-dept]").forEach(b=>b.onclick=()=>openDepartment(Number(b.dataset.dept)))
}
async function openDepartment(id){try{const d=id?await api("/departments/"+id):{code:"",name:""};openDialog(id?"Edit department":"Add department",'<form id="department-form" class="dialog-form"><div class="fields"><label>Department code<input required name="code" maxlength="12" pattern="[A-Za-z0-9-]+" value="'+esc(d.code)+'"></label><label>Name<input name="name" required maxlength="80" value="'+esc(d.name)+'"></label></div><p id="dialog-error" class="error-text" role="alert"></p><div class="dialog-actions"><button type="button" id="cancel-dialog" class="secondary">Cancel</button><button class="primary" type="submit">Save department</button></div></form>');$("cancel-dialog").onclick=()=>$("modal").close();$("department-form").onsubmit=async e=>{e.preventDefault();try{await api("/departments"+(id?"/"+id:""),{method:id?"PUT":"POST",body:json(e.currentTarget)});$("modal").close();toast("Department saved.");await switchView("departments")}catch(err){dlgError(err.message)}}}catch(err){toast(err.message,true)}}
async function payroll(epoch){state.departments=await api("/departments");if(!live(epoch))return;$("content").innerHTML=head("Run monthly payroll","Generate an immutable payslip for each eligible employee.","","PAYROLL OPERATIONS")+readNotice()+
 '<section class="card payroll-run"><div class="card-head"><div><h3>New payroll run</h3><p class="muted">Generate only missing payslips for a selected month.</p></div><span class="pill">Monthly</span></div><form id="run-form"><div class="fields"><label>Pay period<input required name="month" type="month" min="2000-01" max="2100-12" value="'+esc(state.month)+'"></label><label>Department<select name="departmentId">'+deptOptions()+'</select></label></div><div class="notice" style="margin-top:20px">This demo calculates net pay using compensation fields supplied in the employee directory. It does not calculate statutory deductions or transfer money.</div><button class="primary" type="submit" '+(canWrite()?"":"disabled")+'>Generate payroll →</button><div id="run-result"></div></form></section><section class="card payroll-run" style="margin-top:18px"><h3>What happens during a run?</h3><div class="run-steps">'+[["Select active employees","Inactive employees are excluded."],["Calculate gross and net","Basic pay + allowances − deductions."],["Store monthly snapshots","One payslip per employee and month; duplicate runs skip existing payslips."]].map((x,i)=>'<div class="step"><span class="step-icon">'+(i+1)+'</span><div><strong>'+x[0]+'</strong><small class="muted">'+x[1]+'</small></div></div>').join("")+'</div></section>';
 $("run-form").onsubmit=async e=>{e.preventDefault();const btn=e.currentTarget.querySelector("button");btn.disabled=true;try{const v=json(e.currentTarget);v.departmentId=v.departmentId?Number(v.departmentId):null;state.month=v.month;const result=await api("/payroll/runs",{method:"POST",body:v});$("run-result").innerHTML='<div class="run-result"><strong>Run completed · '+esc(monthLabel(result.month))+'</strong><br>'+result.generated+' payslips generated · '+result.alreadyGenerated+' already existed · '+esc(cash(result.generatedNet))+' new net pay. <button type="button" class="table-action" id="generated-history">View payslips →</button></div>';$("generated-history").onclick=()=>switchView("payslips");toast("Payroll run completed.");}catch(err){$("run-result").innerHTML='<p class="error-text">'+esc(err.message)+'</p>'}finally{btn.disabled=false}}
}
async function payslips(epoch){state.departments=await api("/departments");if(!live(epoch))return;
 $("content").innerHTML=head("Payslip history","Search and review immutable monthly payroll records.",monthSelect())+
 '<section class="card table-card"><div class="table-header"><div class="toolbar"><input id="slip-q" type="search" aria-label="Search payslips" placeholder="Search employee name or ID"><select id="slip-dept" aria-label="Department"><option value="">All departments</option>'+state.departments.map(d=>'<option value="'+esc(d.code)+'">'+esc(d.name)+'</option>').join("")+'</select><span class="count" id="slip-count"></span></div></div><div id="payslip-table"></div></section>';
 const refresh=async()=>{try{const result=await api("/payslips"+query({month:state.month,q:$("slip-q").value,departmentCode:$("slip-dept").value}));if(!live(epoch))return;state.payslips=result;$("slip-count").textContent=result.length+" records";$("payslip-table").innerHTML=table(["Employee","Department","Period","Gross pay","Deductions","Net pay",""],result.map(p=>'<tr>'+nameCell(p.employeeName,p.employeeCode)+'<td>'+esc(p.departmentName)+'</td><td>'+esc(monthLabel(p.month))+'</td>'+moneyCell(p.grossPay)+moneyCell(p.deductions)+moneyCell(p.netPay)+'<td><button class="table-action" data-slip="'+p.id+'">View ↗</button></td></tr>'));bindSlips()}catch(err){toast(err.message,true)}};
 bindMonth("payslips");let timer;$("slip-q").oninput=()=>{clearTimeout(timer);timer=setTimeout(refresh,220)};$("slip-dept").onchange=refresh;await refresh()
}
function bindSlips(){document.querySelectorAll("[data-slip]").forEach(b=>b.onclick=()=>openSlip(Number(b.dataset.slip)))}
function slipMarkup(p){return '<article class="payslip-sheet"><div class="sheet-top"><div><h2>LedgerPay · Payslip</h2><div class="sheet-meta">Synthetic portfolio sample · Not a real payroll document</div></div><span class="pill">'+esc(monthLabel(p.month))+'</span></div><h3>'+esc(p.employeeName)+'</h3><p class="sheet-meta">'+esc(p.employeeCode+" · "+p.departmentName+" · Payslip #"+p.id)+'</p>'+[
 ["Basic pay",p.basicPay],["Allowances",p.allowances],["Gross pay",p.grossPay],["Deductions",p.deductions]].map(([label,v])=>'<div class="sheet-row"><span>'+label+'</span><strong>'+esc(cash(v))+'</strong></div>').join("")+'<div class="sheet-total"><span>Net pay</span><strong>'+esc(cash(p.netPay))+'</strong></div><p class="muted small" style="margin-top:15px">Generated '+esc(new Date(p.generatedAt).toLocaleString("en-IN"))+'. Amounts are snapshots of compensation at generation time.</p></article>'}
async function openSlip(id){try{const p=await api("/payslips/"+id);openDialog("Payslip details",slipMarkup(p)+'<div class="dialog-actions"><button type="button" class="secondary" id="close-slip">Close</button><button type="button" class="primary" id="print-slip">Print / save PDF ↓</button></div>');$("close-slip").onclick=()=>$("modal").close();$("print-slip").onclick=()=>{$("print-content").innerHTML=slipMarkup(p);window.print()}}catch(err){toast(err.message,true)}}
async function reports(epoch){const ds=await api("/reports/departments"+query({month:state.month}));if(!live(epoch))return;
 const net=ds.reduce((a,d)=>a+Number(d.net),0), gross=ds.reduce((a,d)=>a+Number(d.gross),0), deductions=ds.reduce((a,d)=>a+Number(d.deductions),0), headcount=ds.reduce((a,d)=>a+Number(d.employees),0);
 $("content").innerHTML=head("Department reports","Compare payroll costs across departments for the selected month.",monthSelect())+
 '<div class="stat-grid">'+stat("Department net pay",moneyShort(net),"₹",monthLabel(state.month),true)+stat("Gross payroll",moneyShort(gross),"▣","Basic pay + allowances")+stat("Deductions",moneyShort(deductions),"−","Recorded deductions")+stat("Employees paid",String(headcount),"♙",ds.length+" cost centres")+'</div><section class="card table-card"><div class="table-header"><div class="card-head"><div><h3>Monthly department summary</h3><p class="muted">Historical compensation snapshots, not current salary estimates.</p></div></div></div>'+table(["Department","Employees","Gross","Deductions","Net pay",""],ds.map(r=>'<tr>'+nameCell(r.departmentName,r.departmentCode)+'<td>'+r.employees+'</td>'+moneyCell(r.gross)+moneyCell(r.deductions)+moneyCell(r.net)+'<td><button class="table-action" data-report="'+esc(r.departmentCode)+'">Details ↗</button></td></tr>'),"No payroll records for this period.")+'</section>';
 bindMonth("reports");document.querySelectorAll("[data-report]").forEach(b=>b.onclick=async()=>{try{const r=await api("/reports/departments/"+encodeURIComponent(b.dataset.report)+query({month:state.month}));openDialog(r.departmentName+' · '+monthLabel(state.month),'<p class="sheet-meta">'+r.employees+' payslips · '+esc(r.departmentCode)+'</p>'+[["Gross compensation",r.gross],["Deductions",r.deductions]].map(([k,v])=>'<div class="sheet-row"><span>'+k+'</span><strong>'+esc(cash(v))+'</strong></div>').join("")+'<div class="sheet-total">Net pay <strong>'+esc(cash(r.net))+'</strong></div>')}catch(err){toast(err.message,true)}})
}
