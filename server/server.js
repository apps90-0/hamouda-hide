// Hamouda Hide starter API. Use behind a TLS reverse proxy in production.
const http = require('http');
const crypto = require('crypto');
const devices = new Map();
const codes = new Map();
const requests = new Map();
const pairs = new Map();
const messages = new Map();
const json = (res, status, data) => { res.writeHead(status, {'content-type':'application/json; charset=utf-8','cache-control':'no-store'}); res.end(JSON.stringify(data)); };
const id = () => crypto.randomUUID();
function read(req) { return new Promise((resolve,reject)=>{let s=''; req.on('data',d=>{s+=d; if(s.length>16384) reject(new Error('Request too large'));}); req.on('end',()=>{try{resolve(s?JSON.parse(s):{});}catch{reject(new Error('Invalid JSON'));}});}); }
function auth(req) { const t=(req.headers.authorization||'').replace(/^Bearer /,''); const d=devices.get(t); if(!d) throw Object.assign(new Error('Unauthorized'),{status:401}); return {token:t,...d}; }
function connectedPair(deviceId) { for (const [pid,p] of pairs) if(p.devices.includes(deviceId)) return [pid,p]; return null; }
const server = http.createServer(async (req,res)=>{
  try {
    const url = new URL(req.url, 'http://localhost'); const path=url.pathname; const method=req.method;
    if(method==='GET' && path==='/health') return json(res,200,{ok:true,service:'Hamouda Hide API'});
    if(method==='POST' && path==='/v1/register') {
      const b=await read(req); if(typeof b.deviceId!=='string'||b.deviceId.length>100) return json(res,400,{error:'Invalid deviceId'});
      const token=crypto.randomBytes(32).toString('hex'); devices.set(token,{deviceId:b.deviceId}); return json(res,201,{token});
    }
    const me=auth(req);
    if(method==='POST' && path==='/v1/pairing/create') {
      // One active, short-lived code per device. Six digits; valid for five minutes.
      for(const [c,v] of codes) if(v.owner===me.deviceId) codes.delete(c);
      const code=String(crypto.randomInt(0,1000000)).padStart(6,'0'); codes.set(code,{owner:me.deviceId,expires:Date.now()+300000});
      return json(res,201,{code,expiresInSeconds:300});
    }
    if(method==='POST' && path==='/v1/pairing/request') {
      const b=await read(req); const entry=codes.get(String(b.code||''));
      if(!entry||entry.expires<Date.now()) { codes.delete(String(b.code||'')); return json(res,404,{error:'Code invalid or expired'}); }
      if(entry.owner===me.deviceId) return json(res,400,{error:'Cannot pair a device with itself'});
      const requestId=id(); requests.set(requestId,{requestId,owner:entry.owner,joiner:me.deviceId,createdAt:Date.now()});
      return json(res,201,{requestId,status:'pending_consent'});
    }
    if(method==='GET' && path==='/v1/pairing/requests') {
      const list=[...requests.values()].filter(r=>r.owner===me.deviceId).map(r=>({requestId:r.requestId,deviceLabel:'جهاز جديد',createdAt:r.createdAt}));
      return json(res,200,{requests:list});
    }
    if(method==='POST' && path==='/v1/pairing/accept') {
      const b=await read(req); const r=requests.get(String(b.requestId||''));
      if(!r||r.owner!==me.deviceId) return json(res,404,{error:'Request not found'});
      const pairId=id(); pairs.set(pairId,{devices:[r.owner,r.joiner],createdAt:Date.now()}); messages.set(pairId,[]); requests.delete(r.requestId);
      for(const [c,v] of codes) if(v.owner===r.owner) codes.delete(c);
      return json(res,200,{pairId,status:'paired'});
    }
    if(method==='POST' && path==='/v1/messages') {
      const b=await read(req); const found=connectedPair(me.deviceId);
      if(!found) return json(res,403,{error:'No approved paired device'});
      if(typeof b.text!=='string'||!b.text.trim()||b.text.length>4000) return json(res,400,{error:'Message must be 1-4000 characters'});
      const [pid,p]=found; const item={messageId:id(),from:me.deviceId,text:b.text.trim(),createdAt:Date.now()}; messages.get(pid).push(item);
      return json(res,201,{sent:true,messageId:item.messageId});
    }
    if(method==='GET' && path==='/v1/messages') {
      const found=connectedPair(me.deviceId); if(!found) return json(res,403,{error:'No approved paired device'});
      const [pid,p]=found; return json(res,200,{messages:messages.get(pid)});
    }
    if(method==='POST' && path==='/v1/pairing/revoke') {
      const found=connectedPair(me.deviceId); if(!found) return json(res,404,{error:'No pair found'});
      const [pid,p]=found; pairs.delete(pid); messages.delete(pid); return json(res,200,{revoked:true});
    }
    return json(res,404,{error:'Not found'});
  } catch(e) { return json(res,e.status||400,{error:e.message||'Bad request'}); }
});
const port=Number(process.env.PORT||8080); server.listen(port,()=>console.log(`Hamouda Hide API listening on ${port}`));
