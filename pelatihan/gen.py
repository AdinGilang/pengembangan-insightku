import numpy as np, cv2, gzip, sys, os, glob
H,W=32,160
R=np.random.default_rng
def mnist(p='train'):
    a=np.frombuffer(gzip.open(f'data/{p}-images-idx3.gz').read(),np.uint8,offset=16).reshape(-1,28,28)
    l=np.frombuffer(gzip.open(f'data/{p}-labels-idx1.gz').read(),np.uint8,offset=8)
    return [a[l==d] for d in range(10)]
# templat goresan digit dan huruf, koordinat 0..1 (y ke bawah)
def el(cx,cy,rx,ry,a0,a1,n=14): 
    t=np.radians(np.linspace(a0,a1,n)); return np.c_[cx+rx*np.cos(t),cy+ry*np.sin(t)]
P=lambda *p: np.array(p,float)
def digit(d,r):
    v=r.random()
    if d==0 and r.random()<.2: a=r.uniform(-100,-30); return [np.r_[el(.4,.5,.33,.48,a,a-350,18),P((.7+r.uniform(0,.5),r.uniform(0,.3)),)]]
    if d==0: return [el(.4,.5,.33,.48,-90+r.uniform(-40,40),270+r.uniform(-40,40),20)]
    if d==1:
        if v<.75: return [P((.2,0),(.2+r.uniform(-.05,.05),.5),(.2,1))]
        return [P((.02,.25),(.25,0),(.25,1))]
    if d==2:
        if v<.6: return [np.r_[el(.38,.27,.32,.26,-170,50),P((.3,.7),(.02,.98)),P((.35,.95),(.75,.97))]]
        return [np.r_[el(.38,.27,.32,.26,-170,50),P((.2,.85),),el(.12,.88,.1,.09,0,-300,8),P((.4,.93),(.8,.97))]]
    if d==3:
        if v<.7: return [np.r_[el(.33,.25,.32,.24,-160,80),el(.33,.73,.36,.26,-80,150)]]
        return [np.r_[P((.03,.02),(.6,.02),(.3,.4)),el(.32,.7,.34,.29,-80,150)]]
    if d==4:
        if v<.6: return [P((.4,0),(.03,.62),(.75,.62)),P((.55,.3),(.52,1))]
        return [P((.08,0),(.08,.45),(.3,.55),(.6,.5)),P((.65,0),(.6,.5),(.58,1))]
    if d==5 and r.random()<.6:
        f=r.uniform(.7,1.5); q=r.uniform(0,.12); u=r.random()
        if u<.3: return [np.r_[P((f,q),(.25,.08),(.1,.4)),el(.3,.7,.33,.28,-100,150)]]
        if u<.55: return [np.r_[P((f,q),(.55,.04),(.18,.14),(.08,.42),(.42,.55),(.5,.8),(.25,.98),(.0,.9))]]
        if u<.75: return [np.r_[P((.12,.04),(.06,.45),(.4,.52),(.5,.78),(.28,.98),(.0,.9))],P((.1,.05),(.5,.08),(f,q))]
        if u<.88: return [P((f*.8,.05),(.2,.1),(.1,.35),(.5,.6),(.5,.9),(.15,.98),(.02,.8),(.45,.5))]
        return [P((f,q),(.4,.05),(.1,.25),(.05,.6),(.3,.95),(.6,.9))]
    if d==5:
        b=np.r_[P((.15,.03),(.1,.42)),el(.3,.69,.33,.29,-110,140)]
        if v<.5: return [b,P((.15,.03),(.7,.0))]
        if v<.8: return [np.r_[P((.68,.02),(.18,.04)),b[1:]]]
        return [np.r_[P((.7,.0),(.2,.08),(.1,.38),(.45,.5),(.55,.75),(.3,.98),(.0,.92))]]
    if d==6 and r.random()<.3: return [P((.7,.12),(.4,.02),(.12,.3),(.05,.7),(.35,.98),(.72,.8),(.66,.56),(r.uniform(.2,.4),.62))]
    if d==6:
        return [np.r_[P((.5,.0),(.2,.3)),el(.35,.7,.3,.28,180,-200,18)]]
    if d==7 and r.random()<.35:
        s=[P((r.uniform(-.05,.05),.35),(.1,.06),(.42,.02),(.66,.12),(.45,.5),(.25,1.05))]
        return s+[P((.12,.55),(.65,.5))] if r.random()<.25 else s
    if d==7:
        s=[P((.02,.06),(.35,.03),(.68,.05),(.45,.5),(.3,1))]
        if v<.3: s.append(P((.2,.5),(.62,.48)))
        if v>.8: s=[P((.02,.2),(.05,.03),(.4,.05),(.65,.03),(.42,.5),(.28,1))]
        return s
    if d==8:
        if v<.6:
            t=np.linspace(0,2*np.pi,26)+r.uniform(0,6); return [np.c_[.38+.33*np.sin(2*t)*(.85+.15*np.cos(t)),.5+.5*np.cos(t)]]
        return [el(.37,.25,.26,.24,-90,270),el(.37,.74,.33,.26,-90,270)]
    if d==9:
        e=el(.35,.27,.3,.26,-20,-370,16)
        return [np.r_[e,P((.62,.6),(.5 if v<.5 else .35,1))]] if v<.8 else [np.r_[e,P((.62,.7),(.5,.97),(.15,.95))]]
def halus(p,n=8):
    if len(p)<3: return p
    q=np.r_[p[:1],p,p[-1:]]; t=np.linspace(0,1,n,endpoint=False)[:,None]; o=[]
    for i in range(len(p)-1):
        a,b,c,d=q[i],q[i+1],q[i+2],q[i+3]
        o.append(.5*((2*b)+(c-a)*t+(2*a-5*b+4*c-d)*t**2+(3*b-a-3*c+d)*t**3))
    return np.r_[np.concatenate(o),p[-1:]]
HURUF=dict(
 c=lambda:el(.45,.5,.4,.48,-50,-300,10), o=lambda:el(.45,.5,.4,.48,-70,-430,14), O=lambda:el(.45,.5,.4,.48,-90,270,14),
 a=lambda:np.r_[el(.42,.5,.38,.45,-40,-400,12),P((.82,.3),(.85,.9),(1.,.85))],
 u=lambda:P((.05,.1),(.08,.7),(.3,.98),(.6,.8),(.72,.1),(.74,.7),(.95,.9)),
 v=lambda:P((.05,.1),(.3,.95),(.65,.1),(.8,.2)), n=lambda:P((.05,.95),(.1,.15),(.12,.6),(.4,.08),(.62,.3),(.68,.95),(.9,.8)),
 w=lambda:P((.02,.15),(.2,.95),(.45,.35),(.62,.95),(.9,.1),(1.,.15)), e=lambda:P((.05,.6),(.6,.4),(.45,.05),(.1,.3),(.2,.85),(.7,.9)),
 i=lambda:P((.1,.1),(.15,.9),(.4,.8)), m=lambda:P((.03,.95),(.08,.2),(.3,.1),(.36,.9),(.5,.15),(.7,.15),(.75,.95),(.95,.8)))
def ekor(r):
    """goresan ribuan, tinggi 1, mulai x=0"""
    v=r.random(); s=[]
    if v<.36: # nol lepas
        n=3 if r.random()<.72 else 2; x=0
        for _ in range(n):
            w=r.uniform(.5,1.0); g=el(.5,.5,.5,.5,-90+r.uniform(-60,60),270+r.uniform(-90,60),16)*[w,1]; 
            sk=r.uniform(.75,1.05); g=g*[1,sk]+[x,(1-sk)*r.random()]; s.append(g); x+=w*r.uniform(.72,1.3)
    elif v<.52: # lingkaran bersambung
        n=r.uniform(1.7,3.4); t=np.linspace(0,2*np.pi*n,int(14*n)); maju=r.uniform(.09,.2); ry=.5*np.linspace(1,r.uniform(.45,1.05),len(t))
        s.append(np.c_[.4+maju*t+.38*np.cos(t-1.3)*(1 if r.random()<.5 else -1), .5+ry*np.sin(t-1.3)])
    elif v<.88: # c-u-o dan sejenisnya
        kata=r.choice(['cuo','cuu','cun','cu','ooo','oo','ow','oan','on','un','uo','cou','coo','aoo','auo','cuw','am','ow','ouo','cw','cm','cu','cui','cuv','om','cul','uw','eo','ao','oro','cro','cuo','cuu','ou','avo','oao','nn','un','m','w'])
        x=0; g=[]; amp=1.
        for k in kata.replace('l','i').replace('r','v'):
            h=HURUF[k]() ; w=r.uniform(.45,1.0); a=amp*r.uniform(.7,1.05); g.append(h*[w,a]+[x,(1-a)*r.uniform(.3,1)]); x+=w*r.uniform(.72,1.05); amp*=r.uniform(.78,1.02)
        s=[np.concatenate(g)] if r.random()<.75 else g
        if r.random()<.25: e=s[-1][-1]; s[-1]=np.r_[s[-1],[e+[r.uniform(.2,.6),r.uniform(-.7,.1)]]]
    else: # gelombang mengecil
        n=r.uniform(1.5,4); t=np.linspace(0,2*np.pi*n,int(12*n)); a=.5*np.linspace(1,r.uniform(.15,.9),len(t))
        s.append(np.c_[t*r.uniform(.08,.16)+r.uniform(0,.22)*np.sin(2*t+1),.55+a*np.sin(t+r.uniform(0,6))])
    return s
def gores(k,strokes,sk,off,tebal,r,getar=.03):
    for p in strokes:
        p=p+r.normal(0,getar,p.shape); p=halus(p)*sk+off
        q=np.round(p*16).astype(np.int32).reshape(-1,1,2)
        cv2.polylines(k,[q],False,255,max(1,int(round(tebal))),cv2.LINE_AA,4)
FONTS=[]
def _font():
    from PIL import ImageFont
    if not FONTS:
        for f in ['Inkfree','segoepr','segoeprb','segoesc','comic','LHANDW','BRADHITC','FRADM']:
            p=f'C:/Windows/Fonts/{f}.ttf'
            if os.path.exists(p): FONTS.append(ImageFont.truetype(p,90))
    return FONTS
KEC=[k for k in os.environ.get('KECUALI','').split(',') if k]
saring=lambda l:[p for p in sorted(l) if not any(k in p for k in KEC)]
class Gen:
    def __init__(s,seed,split='train',ekor_asli=None):
        s.r=R(seed); s.m=mnist(split); s.asli=ekor_asli or []; s.tulis={d:[cv2.imread(p,0) for p in saring(glob.glob(f'angka/{d}_*.png'))] for d in range(10)}
    def label(s):
        r=s.r; v=r.random()
        if v<.80:
            u=r.random()
            if u<.10: n=int(r.integers(1,10))
            elif u<.34: n=int(r.integers(1,30))*10
            elif u<.62: n=int(r.integers(2,20))*5 if r.random()<.62 else int(r.integers(10,100))
            else: n=int(r.integers(20,200))*5 if r.random()<.6 else int(r.integers(100,1000))
            return f'{n}K'
        if v<.85: return f'{int(r.integers(1000,10000))}K'
        if v<.95:
            n=int(r.integers(1,100)); return f'{n}{int(r.choice([500,500,500,250,750,int(r.integers(1,10))*100]))}'
        if v<.98: return str(int(r.integers(1,1000)))
        return ''
    def gambar(s,lab):
        r=s.r; h=int(r.integers(44,74)); k=np.zeros((190,1100),np.uint8); y0=60; x=60.
        tebal=r.uniform(2.2,7.5); gaya=r.random(); getar=r.uniform(.005,.035); sp=r.uniform(-.06,.24)
        condong=r.normal(.05,.16); fn=None
        if gaya<.08 and _font(): fn=FONTS[int(r.integers(len(FONTS)))]
        campur=gaya>.72; asli=r.random()<.45 and os.environ.get('ASLI','1')=='1'
        if lab=='':
            if r.random()<.75:
                for _ in range(int(r.integers(1,5))):
                    n=int(r.integers(3,22)); p=np.c_[r.uniform(0,3,n),r.uniform(0,1,n)]; gores(k,[p],h,[x,y0],tebal,r)
        ang=lab.replace('K','')
        rib=None
        if 'K' not in lab and len(ang)>=4: rib=len(ang)-3
        if len(ang)==4 and 'K' in lab: rib=1
        if r.random()<.05 and lab: gores(k,[P((0,.5),(r.uniform(.3,.7),.5))],h,[x,y0],tebal,r); x+=h*r.uniform(.5,.95)
        for i,ch in enumerate(ang):
            if rib is not None and i==rib: x=s.pisah(k,x,y0,h,tebal)
            d=int(ch); hh=h*r.uniform(.84,1.1); yy=y0+(h-hh)*r.uniform(0,1)+r.normal(0,h*.04)
            if fn is not None:
                from PIL import Image,ImageDraw
                im=Image.new('L',(140,170)); ImageDraw.Draw(im).text((20,10),ch,font=fn,fill=255); a=np.array(im); ys,xs=np.where(a>40); a=a[ys.min():ys.max()+1,xs.min():xs.max()+1]
                x=s.tempel(k,a,x,yy,hh,tebal,ganti=False)
            elif asli and s.tulis[d] and r.random()<.8:
                x=s.tempel(k,s.lentur(s.tulis[d][int(r.integers(len(s.tulis[d])))]),x,yy,hh,tebal)
            elif (gaya<.45) or (campur and r.random()<.5):
                g=s.m[d]; a=g[int(r.integers(len(g)))]; ys,xs=np.where(a>60); a=a[ys.min():ys.max()+1,xs.min():xs.max()+1]
                x=s.tempel(k,a,x,yy,hh,tebal)
            else:
                st=digit(d,r); w=r.uniform(.72,1.25); wd=max(p[:,0].max() for p in st)
                gores(k,st,np.array([hh*w*.8,hh]),[x,yy],tebal,r,getar); x+=hh*w*.8*wd
            x+=h*(sp+r.normal(0,.05))+tebal*.6
        if 'K' in lab:
            q=r.random()
            if q<.22: x+=h*r.uniform(-.14,.06)-h*max(sp,0)          # ekor menempel ke digit terakhir
            elif q<.36:                                              # titik atau strip lalu jarak lebar
                x=s.pisah(k,x,y0,h,tebal)+h*r.uniform(.3,1.3)
            elif q<.44: x+=h*r.uniform(.6,1.7)
            else: x+=h*.05; x=s.pisah(k,x,y0,h,tebal)
            th=h*(r.uniform(.42,.8) if r.random()<.72 else r.uniform(.8,1.05)); ty=y0+(h-th)*np.clip(r.normal(.65,.3),0,1.1)
            if s.asli and r.random()<(.75 if asli else .12):
                a=s.lentur(s.asli[int(r.integers(len(s.asli)))]); 
                w2=int(a.shape[1]*th/a.shape[0]*r.uniform(.8,1.25))+1; x=s.tempel(k,a,x,ty,th,tebal,lebar=w2,ganti=False)
            else:
                st=ekor(r); w=r.uniform(.6,1.25); mn=min(p[:,0].min() for p in st); mx=max(p[:,0].max() for p in st)
                gores(k,st,np.array([th*w,th]),[x-mn*th*w,ty],tebal*r.uniform(.8,1.1),r,getar); x+=(mx-mn)*th*w
            if r.random()<.12: gores(k,[P((0,0),(r.uniform(.1,.5),r.uniform(-.1,.1)))],h,[x+h*.2,y0+h*r.uniform(.4,1)],tebal,r); x+=h*.4
        M=np.float32([[1,-condong,condong*90+0],[r.normal(0,.025),1,0]]); k=cv2.warpAffine(k,M,(1100,190))
        return k,h,y0,x
    def lentur(s,a):
        r=s.r; a=np.pad(a,14); h,w=a.shape; dx=cv2.resize(r.normal(0,1,(4,4)).astype(np.float32),(w,h),interpolation=cv2.INTER_CUBIC); dy=cv2.resize(r.normal(0,1,(4,4)).astype(np.float32),(w,h),interpolation=cv2.INTER_CUBIC)
        yy,xx=np.mgrid[0:h,0:w].astype(np.float32); t=r.normal(0,.1); k=r.uniform(1,4.5); sk=r.normal(0,.14); cx,cy=w/2,h/2
        X=cx+(xx-cx)*np.cos(t)-(yy-cy)*(np.sin(t)+sk)+dx*k; Y=cy+(xx-cx)*np.sin(t)+(yy-cy)*np.cos(t)+dy*k
        b=cv2.remap(a,X.astype(np.float32),Y.astype(np.float32),cv2.INTER_LINEAR); ys,xs=np.where(b>90)
        return b[ys.min():ys.max()+1,xs.min():xs.max()+1] if len(xs) else a
    def pisah(s,k,x,y0,h,t):
        r=s.r; v=r.random(); x+=h*r.uniform(0,.12)
        if v<.36: # strip
            w=h*r.uniform(.12,.5); y=y0+h*r.uniform(.4,.75); cv2.line(k,(int(x),int(y)),(int(x+w),int(y+r.normal(0,2))),255,max(1,int(t)),cv2.LINE_AA); x+=w+h*r.uniform(-.05,.2)
        elif v<.64: # titik/koma
            y=y0+h*r.uniform(.55,1.02); cv2.circle(k,(int(x+t/2),int(y)),max(1,int(t*r.uniform(.45,.8))),255,-1,cv2.LINE_AA); x+=t+h*r.uniform(0,.25)
        elif v<.84: x+=h*r.uniform(.1,.75)
        return x
    def tempel(s,k,a,x,y,h,tebal,lebar=None,ganti=True):
        r=s.r; h=max(8,int(h)); w=lebar or max(3,int(a.shape[1]*h/a.shape[0]*r.uniform(.8,1.2)));
        if a.shape[0]>a.shape[1]*4 and lebar is None: w=max(3,min(w,int(h*.4)))
        b=cv2.resize(a,(w,h),interpolation=cv2.INTER_CUBIC)
        if ganti: # samakan ketebalan pena
            m=(b>110).astype(np.uint8); d=cv2.distanceTransform(np.pad(m,1),cv2.DIST_L2,3); now=2*np.percentile(d[d>0],88) if m.any() else 1; e=int(round((now-tebal)/2))
            if e>0: b=cv2.erode(b,cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(2*min(e,3)+1,)*2)) if now-2*min(e,3)>1.6 else b
            elif e<0: q=min(-e,3); b=cv2.dilate(np.pad(b,q),cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(2*q+1,)*2)); 
        hh,ww=b.shape; X,Y=int(max(0,x)),int(max(0,y)); hh=min(hh,k.shape[0]-Y); ww=min(ww,k.shape[1]-X)
        if hh>0 and ww>0: k[Y:Y+hh,X:X+ww]=np.maximum(k[Y:Y+hh,X:X+ww],b[:hh,:ww])
        return x+w
    def sampel(s):
        r=s.r; lab=s.label(); k,h,y0,_=s.gambar(lab)
        # garis nota terhapus: sebagian tinta ikut hilang
        if r.random()<.35:
            y=int(y0+h*r.uniform(0,1.1)); t=int(r.integers(1,5)); a=int(r.integers(0,900)); k[y:y+t,a:a+int(r.integers(40,900))]=(k[y:y+t,a:a+1]*0) if r.random()<.6 else 0
        ys,xs=np.where(k>70)
        if len(xs)==0: x0,x1,ya,yb=0,200,0,60
        else: x0,x1,ya,yb=xs.min(),xs.max()+1,ys.min(),ys.max()+1
        # sisa garis dan bintik sesudah kotaknya ditentukan, atau sebelum
        def kotor():
            n=x1-x0+60
            if r.random()<.3:
                y=int(r.uniform(ya-4,yb+4)); 
                for _ in range(int(r.integers(1,5))):
                    a=int(x0-20+r.uniform(0,n)); cv2.line(k,(max(0,a),y),(a+int(r.uniform(4,70)),y+int(r.integers(-1,2))),int(r.integers(90,255)),int(r.integers(1,4)),cv2.LINE_AA)
            if r.random()<.12: a=int(r.choice([x0-r.uniform(3,14),x1+r.uniform(3,30)])); cv2.line(k,(max(0,a),0),(max(0,a+int(r.integers(-3,4))),189),int(r.integers(90,255)),int(r.integers(1,4)),cv2.LINE_AA)
            if r.random()<.3:
                for _ in range(int(r.integers(1,9))): cv2.circle(k,(int(x0+r.uniform(-10,n)),int(r.uniform(ya-3,yb+3))),int(r.integers(1,3)),int(r.integers(90,255)),-1)
            if r.random()<.05: p=np.c_[r.uniform(x1,x1+90,4),r.uniform(ya-20,yb+20,4)]; gores(k,[p],1,[0,0],4,r,0)
        awal=r.random()<.35
        if awal: 
            kotor(); ys,xs=np.where(k>70)
            if len(xs): x0,ya,yb=xs.min(),max(ys.min(),ya-14),min(ys.max()+1,yb+14)
        else: kotor()
        tg=max(yb-ya,10); 
        if r.random()<.22: d=tg*r.uniform(0,.14); ya+=int(d) if r.random()<.5 else 0; yb-=int(d) if r.random()<.5 else 0; tg=max(yb-ya,8)
        if lab=='' : tg=max(tg,30)
        th=int(round(r.normal(26,1.0))); th=min(max(th,22),30); f=th/tg
        c=k[ya:yb,x0:]; 
        lb=min(W-4+4,int(c.shape[1]*f*r.uniform(.94,1.06)))
        c=cv2.resize(c,(max(1,int(c.shape[1]*f)),th),interpolation=cv2.INTER_AREA)
        if r.random()<.5: c=cv2.GaussianBlur(c,(0,0),r.uniform(.3,.8))
        o=np.zeros((H,W),np.float32); px=int(np.clip(round(r.normal(4,1)),0,9)); py=int(np.clip((H-th)//2+r.integers(-1,2),0,H-th)); n=min(W-px,c.shape[1]); o[py:py+th,px:px+n]=c[:,:n]/255.
        g=r.random()
        if g<.4: o=np.clip((o-r.uniform(.05,.35))*r.uniform(1.3,3.5),0,1)
        elif g<.7: o=o*r.uniform(.55,1)
        elif g<.8: o=(o>r.uniform(.25,.5)).astype(np.float32)
        if r.random()<.25: o=np.clip(o+r.normal(0,r.uniform(.01,.06),o.shape)*(o>.03 if r.random()<.6 else 1),0,1)
        if r.random()<.15: # serpihan hilang
            for _ in range(int(r.integers(1,4))): a,b=int(r.integers(0,H-3)),int(r.integers(0,120)); o[a:a+int(r.integers(1,4)),b:b+int(r.integers(1,6))]=0
        return (o*255).astype(np.uint8),lab
def muat_ekor():
    out=[]
    for p in saring(glob.glob('ekor/*.png')) if os.environ.get('ASLI','1')=='1' else []: out.append(cv2.imread(p,0))
    return out
if __name__=='__main__':
    seed,n,out,split=int(sys.argv[1]),int(sys.argv[2]),sys.argv[3],sys.argv[4]
    cv2.setNumThreads(1); g=Gen(seed,split,muat_ekor()); X=np.empty((n,H,W),np.uint8); L=np.full((n,7),-1,np.int8)
    for i in range(n):
        X[i],l=g.sampel()
        for j,c in enumerate(l[:7]): L[i,j]=10 if c=='K' else int(c)
    np.save(out+'_x.npy',X); np.save(out+'_y.npy',L)
