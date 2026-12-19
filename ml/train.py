"""Trains the LED strip reader on generated strips only. Usage: python ml/train.py out.pt [steps] [start.pt] [seed]"""
import sys, random, time, numpy as np, torch, torch.nn as nn, torch.nn.functional as F
sys.path.insert(0, __file__.rsplit('/', 1)[0]); import synth
class Net(nn.Module):
    def __init__(s):
        super().__init__()
        def c(i, o, k=3, p=1): return nn.Sequential(nn.Conv2d(i, o, k, padding=p, bias=False), nn.BatchNorm2d(o), nn.ReLU())
        s.c1 = c(1, 16); s.c2 = c(16, 32); s.c3 = c(32, 48); s.c4 = c(48, 64); s.c5 = c(64, 64, (2, 3), (0, 1)); s.out = nn.Conv2d(64, len(synth.CH) + 1, 1)
    def forward(s, x):
        x = F.max_pool2d(s.c1(x), 2); x = F.max_pool2d(s.c2(x), 2); x = F.max_pool2d(s.c3(x), (2, 1)); x = F.max_pool2d(s.c4(x), (2, 1))
        return s.out(s.c5(x)).squeeze(2)                       # N, classes, W/4
class DS(torch.utils.data.IterableDataset):
    def __iter__(s):
        w = torch.utils.data.get_worker_info(); seed = (int(sys.argv[4]) if len(sys.argv) > 4 else 7) * 100 + (w.id if w else 99); random.seed(seed); np.random.seed(seed)
        while True: yield synth.sample()
def coll(b):
    W = (max(x.shape[1] for x, _ in b) + 7) // 8 * 8; X = np.zeros((len(b), 1, 32, W), np.float32)
    for i, (x, _) in enumerate(b): X[i, 0, :, :x.shape[1]] = x
    return torch.from_numpy(X), torch.tensor([max(1, x.shape[1] // 4) for x, _ in b]), torch.tensor(sum((y for _, y in b), []), dtype=torch.long), torch.tensor([len(y) for _, y in b]), [y for _, y in b]
def dec(o, n):
    r = []; p = 0
    for k in o[:, :n].argmax(0).tolist():
        if k and k != p: r.append(k)
        p = k
    return r
if __name__ == '__main__':
    out = sys.argv[1]; steps = int(sys.argv[2]) if len(sys.argv) > 2 else 5000
    torch.manual_seed(1); torch.set_num_threads(3); net = Net(); len(sys.argv) > 3 and net.load_state_dict(torch.load(sys.argv[3])); opt = torch.optim.AdamW(net.parameters(), 2e-3, weight_decay=1e-3)
    sch = torch.optim.lr_scheduler.OneCycleLR(opt, 4e-3, steps); dl = iter(torch.utils.data.DataLoader(DS(), 64, num_workers=3, collate_fn=coll)); t = time.time()
    for i in range(1, steps + 1):
        X, n, y, m, ys = next(dl); o = net(X); l = F.ctc_loss(o.permute(2, 0, 1).log_softmax(2), y, n, m, zero_infinity=True)
        opt.zero_grad(); l.backward(); nn.utils.clip_grad_norm_(net.parameters(), 5); opt.step(); sch.step()
        if i % 250 == 0:
            ok = np.mean([dec(o[j], n[j]) == ys[j] for j in range(len(ys))]); print(i, round(l.item(), 3), 'batch exact', round(float(ok), 3), int(time.time() - t), 's', flush=True); torch.save(net.state_dict(), out)
