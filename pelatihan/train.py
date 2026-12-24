import sys,glob,time,numpy as np,torch,torch.nn.functional as F,cv2,os
from model import Net
torch.set_num_threads(int(os.environ.get('T','5')))
ep,lr,init,out=int(sys.argv[1]),float(sys.argv[2]),sys.argv[3],sys.argv[4]; pola=sys.argv[5].split(',')
fs=[f for p in pola for f in sorted(glob.glob(f'set/{p}*_x.npy'))]
X=torch.from_numpy(np.concatenate([np.load(f) for f in fs])); Y=torch.from_numpy(np.concatenate([np.load(f.replace('_x','_y')) for f in fs])).long()
VX=torch.from_numpy(np.load('set/uji_x.npy')); VY=torch.from_numpy(np.load('set/uji_y.npy')).long()
AB='0123456789K'
def dec(p):
    a=p.argmax(-1); r=[]
    for s in a.tolist():
        o='';l=11
        for c in s:
            if c!=l and c!=11:o+=AB[c]
            l=c
        r.append(o)
    return r
txt=lambda y:[''.join(AB[c] for c in s if c>=0) for s in y.tolist()]
def dev():
    f=sorted(glob.glob('sel/dev/*.png')); 
    if not f: return ''
    x=torch.from_numpy(np.stack([cv2.imread(p,0) for p in f])).float()[:,None]/255; d=dec(net(x)); t=[os.path.basename(p).split('__')[0] for p in f]
    return f' dev {sum(a==b for a,b in zip(d,t))}/{len(f)} '+' '.join(f'{b}>{a}' for a,b in zip(d,t) if a!=b)
def nilai():
    net.eval()
    with torch.no_grad():
        ok=sum(sum(a==b for a,b in zip(dec(net(VX[i:i+256].float()[:,None]/255)),txt(VY[i:i+256]))) for i in range(0,len(VX),256))
        r=f'val {ok/len(VX):.4f}'+dev()
    net.train(); return r
net=Net().to(memory_format=torch.channels_last)
if init!='-': net.load_state_dict(torch.load(init))
print(sum(p.numel() for p in net.parameters()),len(X),flush=True)
bs=64; n=len(X); opt=torch.optim.AdamW(net.parameters(),lr,weight_decay=.01); sch=torch.optim.lr_scheduler.OneCycleLR(opt,lr,total_steps=ep*(n//bs)+1,pct_start=.15 if init=='-' else .05)
net.train(); t=time.time(); step=0
for e in range(ep):
    pm=torch.randperm(n); tot=0
    for i in range(0,n-bs+1,bs):
        j=pm[i:i+bs]; x=X[j].float()/255; y=Y[j]
        dx,dy=int(torch.randint(-3,5,(1,))),int(torch.randint(-1,2,(1,)))
        x=torch.roll(x,(dy,dx),(1,2)); 
        if dx>0:x[:,:,:dx]=0
        g=torch.rand(bs,1,1)*.7+.6; x=(x*g).clamp(0,1)[:,None].to(memory_format=torch.channels_last)
        p=net(x); ln=(y>=0).sum(1); tg=y[y>=0]
        loss=F.ctc_loss(p.transpose(0,1),tg,torch.full((bs,),p.shape[1]),ln,blank=11,zero_infinity=True)
        opt.zero_grad(); loss.backward(); torch.nn.utils.clip_grad_norm_(net.parameters(),2.); opt.step(); sch.step(); tot+=loss.item(); step+=1
        if step%200==0: print(step,f'{loss.item():.3f} {time.time()-t:.0f}s',flush=True)
    torch.save(net.state_dict(),out); print(f'== ep{e} loss {tot/(n//bs):.4f} {nilai()} {time.time()-t:.0f}s',flush=True)
