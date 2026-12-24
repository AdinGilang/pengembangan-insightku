import sys,glob,os,cv2,numpy as np,torch
from model import Net
AB='0123456789K'; torch.set_num_threads(2)
def muat(d,pilih=''):
    f=[p for p in sorted(glob.glob(f'sel/{d}/*.png')) if not pilih or any(k in p for k in pilih.split(','))]
    return np.stack([cv2.imread(p,0) for p in f]).astype(np.float32)/255,[os.path.basename(p).split('__')[0] for p in f],[os.path.basename(p)[:-4] for p in f]
def dek(s):
    o='';l=11
    for c in s.argmax(-1).tolist():
        if c!=l and c!=11:o+=AB[c]
        l=c
    return o
def balok(lp,B=12):
    """beam prefix CTC -> [(teks, logp)]"""
    b={'':(0.,-1e9)}; la=np.logaddexp
    for p in lp:
        n={}
        def t(k,x,y): a=n.get(k,(-1e9,-1e9)); n[k]=(la(a[0],x),la(a[1],y))
        for s,(pb,pn) in b.items():
            tot=la(pb,pn); t(s,tot+p[11],pn+p[AB.index(s[-1])] if s else -1e9)
            for c in range(11):
                if p[c]<-9: continue
                t(s+AB[c],-1e9,(pb if s and AB[c]==s[-1] else tot)+p[c])
        b=dict(sorted(n.items(),key=lambda q:-la(*q[1]))[:B])
    return sorted(((s,float(la(*v))) for s,v in b.items()),key=lambda q:-q[1])
def ubah(x,dx,s):
    M=np.float32([[s,0,4*(1-s)+dx],[0,s,16*(1-s)]]); return np.stack([cv2.warpAffine(i,M,(160,32)) for i in x])
def jalan(net,x):
    with torch.no_grad(): return net(torch.from_numpy(x)[:,None]).numpy()
if __name__=='__main__':
    net=Net(); net.load_state_dict(torch.load(sys.argv[1])); net.eval(); d=sys.argv[2]; x,t,nm=muat(d,sys.argv[3] if len(sys.argv)>3 else '')
    mode={'biasa':[(0,1)],'geser3':[(0,1),(1,1),(2,1)],'skala3':[(0,1),(0,.92),(0,1.07)],'tiga':[(0,1),(1,.94),(-1,1.05)],'lima':[(0,1),(1,.93),(-1,1.07),(2,1),(0,.88)]}
    P={}
    for m,a in mode.items():
        # digabung di tingkat hipotesis: rata-rata peluang tiap teks
        H=[{} for _ in t]
        for dx,s in a:
            for i,lp in enumerate(jalan(net,ubah(x,dx,s) if (dx,s)!=(0,1) else x)):
                for q,v in balok(lp): H[i][q]=H[i].get(q,0)+np.exp(v)/len(a)
        r=[max(h.items(),key=lambda q:q[1]) for h in H]; g=[(n,a[0],round(a[1],2)) for n,b,a in zip(nm,t,r) if a[0]!=b]
        top3=sum(b in [q for q,_ in sorted(h.items(),key=lambda q:-q[1])[:3]] for h,b in zip(H,t))
        print(f'{m}: {len(t)-len(g)}/{len(t)} top3 {top3}',g); P[m]=[(p[1],p[0]==b) for p,b in zip(r,t)]
