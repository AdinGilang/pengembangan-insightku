import sys,struct,torch,torch.nn as nn,numpy as np
from model import Net
net=Net(); net.load_state_dict(torch.load(sys.argv[1])); net.eval()
L=[]  # [w,b,py,px,sy,sx,relu]
for m in list(net.f):
    if isinstance(m,nn.Sequential):
        c,b=m[0],m[1]; g=b.weight/torch.sqrt(b.running_var+b.eps); L.append([c.weight*g[:,None,None,None],b.bias-b.running_mean*g,*c.padding,1,1,1])
    elif isinstance(m,nn.MaxPool2d): k=m.kernel_size; k=(k,k) if isinstance(k,int) else k; L[-1][4],L[-1][5]=k
L.append([net.o.weight,net.o.bias,0,0,1,1,0])
o=struct.pack('>IB',0x414E474B,len(L)); Q=[]
for w,b,py,px,sy,sx,re in L:
    w=w.detach().numpy(); b=b.detach().numpy(); s=np.abs(w).reshape(len(w),-1).max(1)/127+1e-12; q=np.clip(np.round(w/s[:,None,None,None]),-127,127).astype(np.int8)
    o+=struct.pack('>HH7B',w.shape[1],w.shape[0],w.shape[2],w.shape[3],py,px,sy,sx,re)+s.astype('>f4').tobytes()+b.astype('>f4').tobytes()+q.tobytes(); Q.append((torch.from_numpy(q.astype(np.float32)*s.astype(np.float32)[:,None,None,None]),torch.from_numpy(b.copy()),(py,px),(sy,sx),re))
open('../app/src/main/assets/angka.bin','wb').write(o)
def maju(x):
    for w,b,p,s,r in Q:
        x=nn.functional.conv2d(x,w,b,padding=p)
        if r:x=x.relu()
        if s!=(1,1): x=nn.functional.max_pool2d(x,s)
    return x.squeeze(2).permute(0,2,1).log_softmax(-1)
if __name__=='__main__':
    X=np.load('set/uji_x.npy'); x=torch.from_numpy(X).float()[:,None]/255
    with torch.no_grad(): a=torch.cat([net(x[i:i+256]) for i in range(0,1536,256)]); b=torch.cat([maju(x[i:i+256]) for i in range(0,1536,256)])
    print('bytes',len(o),'maks beda peluang',(a.exp()-b.exp()).abs().max().item(),'argmax sama',(a.argmax(-1)==b.argmax(-1)).all(1).float().mean().item())
    n=6; f=struct.pack('>IIII',n,32*160,b.shape[1],12)
    for i in range(n): f+=X[i].tobytes()+b[i].numpy().astype('>f4').tobytes()
    open('../app/src/test/resources/angka-contoh.bin','wb').write(f)
