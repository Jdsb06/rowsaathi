"""Folds batch norm into the convolutions and writes the weights file read by LedNet.kt. Usage: export.py in.pt out.bin [check.txt]"""
import sys, struct, random, numpy as np, torch
sys.path.insert(0, __file__.rsplit('/', 1)[0]); import synth; from train import Net, dec
net = Net(); net.load_state_dict(torch.load(sys.argv[1], map_location='cpu')); net.eval(); L = []
for m in (net.c1, net.c2, net.c3, net.c4, net.c5):
    c, b = m[0], m[1]; g = b.weight / torch.sqrt(b.running_var + b.eps); L.append((c.weight * g[:, None, None, None], b.bias - b.running_mean * g, c.padding))
L.append((net.out.weight, net.out.bias, (0, 0)))
with open(sys.argv[2], 'wb') as f:
    f.write(struct.pack('>ii', 0x4C454431, len(L)))
    for w, b, p in L:
        o, i, kh, kw = w.shape; f.write(struct.pack('>6i', i, o, kh, kw, *p)); f.write(w.detach().numpy().astype('>f4').tobytes()); f.write(b.detach().numpy().astype('>f4').tobytes())
random.seed(4242); np.random.seed(4242); ok = n = 0
for _ in range(1500):
    a, y = synth.sample()
    with torch.no_grad(): o = net(torch.from_numpy(a)[None, None])[0]
    ok += dec(o, o.shape[1]) == y; n += 1
print('parameters', sum(w.numel() + b.numel() for w, b, _ in L), 'fresh generated strips exactly right', ok, '/', n)
