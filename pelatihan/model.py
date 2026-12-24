import torch,torch.nn as nn
def cb(i,o,k=3,p=1): return nn.Sequential(nn.Conv2d(i,o,k,padding=p,bias=False),nn.BatchNorm2d(o),nn.ReLU(inplace=True))
class Net(nn.Module):
    def __init__(s):
        super().__init__()
        s.f=nn.Sequential(cb(1,12),nn.MaxPool2d(2),cb(12,24),cb(24,24),nn.MaxPool2d(2),cb(24,48),cb(48,56),nn.MaxPool2d((2,1)),cb(56,88),nn.MaxPool2d((2,1)),cb(88,120,(2,3),(0,1)),nn.Dropout(.12),cb(120,120,(1,3),(0,1)),nn.Dropout(.12))
        s.o=nn.Conv2d(120,12,1)
    def forward(s,x): return s.o(s.f(x)).squeeze(2).permute(0,2,1).log_softmax(-1)  # B,T,12
