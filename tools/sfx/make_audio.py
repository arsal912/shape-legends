#!/usr/bin/env python3
"""Synthesizes every sound effect and music loop in Shape Legends and writes them as OGG Vorbis
into app/src/main/assets/audio/. Everything is generated from code with fixed seeds, so the output
is reproducible and original (no third-party samples, nothing to license).

Needs:  python3 -m pip install numpy scipy soundfile
Run from the repo root:  python3 tools/sfx/make_audio.py
"""
import os
import numpy as np
import soundfile as sf
from scipy.signal import lfilter

SR = 44100
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "app", "src", "main", "assets", "audio")
rng = np.random.default_rng(20270101)


# ---- building blocks ----------------------------------------------------------------------------

def t_of(dur):
    return np.arange(int(dur * SR)) / SR


def env(n, a=0.005, d=0.1, s=0.0, r=0.05, sus=None):
    """ADSR envelope over n samples. sus = seconds held at level s before release."""
    total = n / SR
    if sus is None:
        sus = max(0.0, total - a - d - r)
    pts_t = [0, a, a + d, a + d + sus, a + d + sus + r]
    pts_v = [0, 1, s, s, 0]
    return np.interp(np.arange(n) / SR, pts_t, pts_v)


def exp_decay(n, tau):
    return np.exp(-np.arange(n) / SR / tau)


def osc(freq, dur, kind="sine", duty=0.5, phase=0.0):
    n = int(dur * SR)
    f = np.broadcast_to(np.asarray(freq, dtype=float), (n,)) if np.ndim(freq) else np.full(n, float(freq))
    ph = (np.cumsum(f) / SR + phase) % 1.0
    if kind == "sine":
        return np.sin(2 * np.pi * ph)
    if kind == "square":
        return np.where(ph < duty, 1.0, -1.0) * 0.8
    if kind == "saw":
        return (2 * ph - 1) * 0.8
    if kind == "tri":
        return (4 * np.abs(ph - 0.5) - 1)
    raise ValueError(kind)


def sweep(f0, f1, dur, curve="exp"):
    n = int(dur * SR)
    x = np.linspace(0, 1, n)
    if curve == "exp":
        return f0 * (f1 / f0) ** x
    return f0 + (f1 - f0) * x


def noise(dur):
    return rng.uniform(-1, 1, int(dur * SR))


def lowpass(x, cutoff):
    """One-pole low-pass; cutoff may be a scalar or an array (swept filter)."""
    c = np.broadcast_to(np.asarray(cutoff, dtype=float), x.shape)
    a = 1 - np.exp(-2 * np.pi * c / SR)
    y = np.empty_like(x)
    acc = 0.0
    for i in range(len(x)):
        acc += a[i] * (x[i] - acc)
        y[i] = acc
    return y


def lp_fast(x, cutoff):
    """Fixed-cutoff one-pole low-pass."""
    a = 1 - np.exp(-2 * np.pi * cutoff / SR)
    return lfilter([a], [1, -(1 - a)], x)


def highpass(x, cutoff):
    return x - lp_fast(x, cutoff)


def bandpass(x, lo, hi):
    return lp_fast(highpass(x, lo), hi)


def pad_to(x, n):
    return np.pad(x, (0, max(0, n - len(x))))[:n] if len(x) < n else x[:n]


def mix(*parts):
    n = max(len(p) for p in parts)
    out = np.zeros(n)
    for p in parts:
        out[:len(p)] += p
    return out


def at(x, delay, total=None):
    d = int(delay * SR)
    y = np.concatenate([np.zeros(d), x])
    return pad_to(y, total) if total else y


def softclip(x, drive=1.0):
    return np.tanh(x * drive) / np.tanh(drive)


def normalize(x, peak_db=-1.0, rms_db=None):
    x = x - np.mean(x)
    if rms_db is not None:
        rms = np.sqrt(np.mean(x ** 2)) + 1e-9
        x = x * (10 ** (rms_db / 20) / rms)
    p = np.max(np.abs(x)) + 1e-9
    lim = 10 ** (peak_db / 20)
    if p > lim:
        x = softclip(x / p * 1.2, 1.2) * lim if rms_db is not None else x / p * lim
    return x


def fade(x, fin=0.002, fout=0.01):
    n = len(x)
    a = min(n, int(fin * SR)); b = min(n, int(fout * SR))
    x = x.copy()
    if a: x[:a] *= np.linspace(0, 1, a)
    if b: x[-b:] *= np.linspace(1, 0, b)
    return x


def reverb(x, wet=0.25, size=1.0):
    """Small Schroeder reverb: 4 parallel combs + 2 series allpasses."""
    out_len = len(x) + int(SR * 1.2 * size)
    dry = np.pad(x, (0, out_len - len(x)))
    acc = np.zeros(out_len)
    for dl, g in [(1557, 0.78), (1617, 0.77), (1491, 0.79), (1422, 0.80)]:
        d = int(dl * size)
        a = np.zeros(d + 1); a[0] = 1; a[d] = -g
        acc += lfilter([1.0], a, dry) * 0.25
    for dl, g in [(225, 0.5), (556, 0.5)]:
        b = np.zeros(dl + 1); b[0] = -g; b[dl] = 1
        a = np.zeros(dl + 1); a[0] = 1; a[dl] = -g
        acc = lfilter(b, a, acc)
    return dry * (1 - wet) + acc * wet


def bell(freq, dur, tau=0.35, bright=1.0):
    t = t_of(dur)
    partials = [(1, 1.0), (2.76, 0.5 * bright), (5.4, 0.25 * bright), (8.93, 0.12 * bright)]
    y = sum(a * np.sin(2 * np.pi * freq * m * t) * np.exp(-t / (tau / (1 + 0.6 * k))) for k, (m, a) in enumerate(partials))
    return y * env(len(t), a=0.002, d=dur, s=0, r=0.001, sus=0)


def whoosh(dur, f0, f1, q_lo=0.5):
    n = noise(dur)
    cut = sweep(f0, f1, dur)
    y = lowpass(n, cut) - lowpass(n, cut * q_lo)
    return y * env(len(y), a=dur * 0.3, d=dur * 0.6, s=0, r=dur * 0.1, sus=0)


def thump(f0, f1, dur, tau):
    f = sweep(f0, f1, dur)
    return osc(f, dur) * exp_decay(int(dur * SR), tau)


def write(name, x, stereo=False, q=0.5):
    os.makedirs(OUT, exist_ok=True)
    path = os.path.join(OUT, name + ".ogg")
    data = x.T if stereo else x
    sf.write(path, data.astype(np.float32), SR, format="OGG", subtype="VORBIS", compression_level=q)
    return path


# ---- sound effects ------------------------------------------------------------------------------

def sfx():
    S = {}
    S["ui_tap"] = fade(osc(sweep(1400, 900, 0.045), 0.045) * exp_decay(int(0.045 * SR), 0.012) + 0.3 * highpass(noise(0.045), 3000) * exp_decay(int(0.045 * SR), 0.004))
    S["ui_back"] = fade(osc(sweep(900, 600, 0.06), 0.06) * exp_decay(int(0.06 * SR), 0.018))
    S["ui_confirm"] = mix(bell(660, 0.18, 0.08, 0.4), at(bell(990, 0.3, 0.12, 0.5), 0.07))
    S["ui_error"] = mix(lp_fast(osc(220, 0.09, "square"), 1400) * env(int(0.09 * SR), 0.004, 0.08), at(lp_fast(osc(175, 0.13, "square"), 1200) * env(int(0.13 * SR), 0.004, 0.12), 0.1))
    S["ui_toggle"] = fade(osc(1700, 0.03) * exp_decay(int(0.03 * SR), 0.006))
    S["claim"] = reverb(mix(bell(1318.5, 0.35, 0.15), at(bell(1568, 0.35, 0.15), 0.06), at(bell(2093, 0.6, 0.25), 0.12), at(0.15 * highpass(noise(0.4), 5000) * exp_decay(int(0.4 * SR), 0.12), 0.1)), 0.2, 0.6)
    S["reward_pop"] = fade(mix(osc(sweep(380, 1300, 0.09), 0.09) * env(int(0.09 * SR), 0.002, 0.085), 0.2 * highpass(noise(0.02), 2000)))
    notes = [523.25, 659.25, 783.99, 1046.5]
    S["level_up"] = reverb(mix(*[at(mix(0.6 * bell(f, 0.5, 0.25), 0.25 * lp_fast(osc(f, 0.18, "square"), 3000) * exp_decay(int(0.18 * SR), 0.08)), i * 0.09) for i, f in enumerate(notes)], at(bell(1567.98, 0.9, 0.4), 0.38)), 0.25)
    for i, f in enumerate([880, 1108.7, 1318.5]):
        S[f"star_{i + 1}"] = reverb(mix(bell(f, 0.6, 0.25, 1.2), 0.2 * at(bell(f * 2, 0.4, 0.15), 0.02)), 0.2, 0.5)
    S["chest_open"] = reverb(mix(0.6 * bandpass(noise(0.35), 300, 1400) * env(int(0.35 * SR), 0.05, 0.3), at(thump(160, 60, 0.2, 0.06), 0.25), at(S["claim"] * 0.8, 0.3)), 0.2)
    charge = mix(0.5 * whoosh(1.2, 300, 5000, 0.6), 0.35 * osc(sweep(110, 880, 1.2), 1.2, "saw") * env(int(1.2 * SR), 1.0, 0.2))
    S["forge_charge"] = lp_fast(charge, 6000)
    S["forge_reveal"] = reverb(mix(thump(200, 50, 0.5, 0.12), *[0.4 * bell(f, 1.2, 0.5) for f in [523.25, 659.25, 783.99]], 0.2 * highpass(noise(0.8), 6000) * exp_decay(int(0.8 * SR), 0.25)), 0.35, 1.0)
    S["reveal_rare"] = reverb(mix(S["forge_reveal"], *[at(0.35 * bell(f, 0.8, 0.3), 0.15 + i * 0.07) for i, f in enumerate([1046.5, 1318.5, 1568, 2093])]), 0.3)
    S["purchase"] = mix(bell(987.77, 0.25, 0.1), at(bell(1318.5, 0.4, 0.18), 0.08))
    # Battle.
    S["swing_light"] = whoosh(0.13, 600, 4200, 0.4)
    S["swing_heavy"] = 1.2 * whoosh(0.24, 300, 2600, 0.35)
    S["hit_light"] = softclip(mix(thump(190, 60, 0.11, 0.03), 0.5 * bandpass(noise(0.05), 800, 5000) * exp_decay(int(0.05 * SR), 0.01)), 1.5)
    S["hit_heavy"] = softclip(mix(thump(140, 40, 0.3, 0.07), 0.7 * lp_fast(noise(0.2), 3000) * exp_decay(int(0.2 * SR), 0.04)), 2.0)
    S["hit_crit"] = mix(S["hit_heavy"], 0.5 * at(bell(1760, 0.4, 0.12, 1.5), 0.01))
    S["block"] = mix(0.6 * bandpass(noise(0.08), 500, 2500) * exp_decay(int(0.08 * SR), 0.015), 0.4 * osc(420, 0.12) * exp_decay(int(0.12 * SR), 0.03))
    S["perfect_guard"] = reverb(mix(bell(2093, 0.5, 0.18, 1.5), at(bell(3136, 0.4, 0.12), 0.02), 0.3 * highpass(noise(0.15), 6000) * exp_decay(int(0.15 * SR), 0.05)), 0.3, 0.7)
    boom = mix(thump(90, 28, 1.0, 0.3), 0.9 * lp_fast(noise(0.9), 900) * exp_decay(int(0.9 * SR), 0.22))
    S["ko"] = reverb(softclip(boom, 2.5), 0.3, 1.2)
    S["jump"] = fade(0.6 * lp_fast(osc(sweep(220, 560, 0.12), 0.12, "square", 0.3), 2500) * env(int(0.12 * SR), 0.005, 0.11))
    S["land"] = mix(thump(120, 50, 0.1, 0.03), 0.3 * lp_fast(noise(0.06), 1200) * exp_decay(int(0.06 * SR), 0.015))
    S["dash"] = 1.1 * whoosh(0.16, 900, 6000, 0.5)
    S["tag"] = reverb(mix(whoosh(0.22, 500, 5000), at(bell(1174.7, 0.4, 0.15), 0.1)), 0.2, 0.6)
    S["projectile"] = fade(0.6 * osc(sweep(1800, 500, 0.18), 0.18, "square", 0.25) * exp_decay(int(0.18 * SR), 0.06) + 0.2 * whoosh(0.18, 2000, 7000))
    S["skill_fire"] = reverb(mix(1.6 * whoosh(0.5, 150, 2800, 0.25), 0.8 * lp_fast(noise(0.5), 600) * env(int(0.5 * SR), 0.05, 0.4), 0.12 * bandpass(noise(0.5), 1500, 7000) * (rng.uniform(0, 1, int(0.5 * SR)) > 0.985) * 4 * exp_decay(int(0.5 * SR), 0.2)), 0.2)
    bub = mix(*[at(0.3 * osc(sweep(f, f * 2.2, 0.06), 0.06) * env(int(0.06 * SR), 0.005, 0.05), k * 0.05) for k, f in enumerate([420, 560, 380, 700, 520])])
    S["skill_water"] = reverb(mix(bub, 0.6 * whoosh(0.35, 400, 2500, 0.5)), 0.3)
    S["skill_earth"] = softclip(mix(thump(80, 30, 0.6, 0.18), 0.8 * lp_fast(noise(0.6), 400) * env(int(0.6 * SR), 0.01, 0.55)), 2.0)
    S["skill_air"] = reverb(1.2 * whoosh(0.5, 1500, 9000, 0.7), 0.25)
    S["skill_light"] = reverb(mix(*[0.35 * bell(f, 0.9, 0.4) for f in [880, 1108.7, 1318.5, 1760]]), 0.4, 1.0)
    S["skill_shadow"] = reverb(mix(*[0.35 * lp_fast(osc(sweep(f, f * 0.5, 0.7), 0.7, "saw"), 1200) * env(int(0.7 * SR), 0.02, 0.65) for f in [220, 233, 207]]), 0.35, 1.0)
    S["ult_charge"] = reverb(mix(0.5 * whoosh(1.15, 200, 8000, 0.6), 0.35 * osc(sweep(80, 640, 1.15), 1.15, "saw") * env(int(1.15 * SR), 1.0, 0.15), 0.3 * osc(sweep(160, 1280, 1.15), 1.15, "square", 0.3) * env(int(1.15 * SR), 1.0, 0.15)), 0.3)
    S["ult_hit"] = reverb(softclip(mix(thump(110, 30, 0.6, 0.15), 0.9 * lp_fast(noise(0.5), 2500) * exp_decay(int(0.5 * SR), 0.1), 0.3 * bell(1318.5, 0.4, 0.1)), 2.2), 0.25)
    S["heal"] = reverb(mix(*[at(0.4 * bell(f, 0.5, 0.2), i * 0.06) for i, f in enumerate([783.99, 987.77, 1174.7, 1568])]), 0.3)
    S["shield"] = reverb(0.5 * osc(330, 0.6) * osc(6, 0.6) * env(int(0.6 * SR), 0.05, 0.5) + 0.3 * bell(1318.5, 0.6, 0.25), 0.3)
    S["status"] = 0.5 * bandpass(noise(0.2), 2000, 8000) * env(int(0.2 * SR), 0.01, 0.18)
    S["tick"] = fade(osc(1000, 0.03) * exp_decay(int(0.03 * SR), 0.008))
    S["time_up"] = mix(lp_fast(osc(440, 0.6, "square"), 2500) * env(int(0.6 * SR), 0.01, 0.1, 0.7, 0.1), 0.5 * lp_fast(osc(443, 0.6, "square"), 2500) * env(int(0.6 * SR), 0.01, 0.1, 0.7, 0.1))
    for name, x in S.items():
        write(name, normalize(fade(x, 0.001, 0.02), -2.0, -14.0 if not name.startswith("ui_") else -18.0))
    return list(S)


# ---- music --------------------------------------------------------------------------------------

NOTE = {n: i for i, n in enumerate(["C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"])}


def hz(midi):
    return 440.0 * 2 ** ((midi - 69) / 12)


def chord_midi(name, octave=3):
    """'Em' -> [E, G, B] midi numbers at the given octave."""
    root = name[:2] if len(name) > 1 and name[1] == "#" else name[:1]
    minor = name[len(root):].startswith("m")
    r = 12 * (octave + 1) + NOTE[root]
    return [r, r + (3 if minor else 4), r + 7]


class Track:
    def __init__(self, bpm, bars, seconds_tail=2.0):
        self.bpm = bpm
        self.beat = 60.0 / bpm
        self.bars = bars
        self.length = int(bars * 4 * self.beat * SR)
        self.L = np.zeros(self.length + int(seconds_tail * SR))
        self.R = np.zeros_like(self.L)
        self.send = np.zeros_like(self.L)

    def add(self, x, when_beats, pan=0.0, gain=1.0, rev=0.0):
        i = int(when_beats * self.beat * SR)
        if i >= len(self.L):
            return
        n = min(len(x), len(self.L) - i)
        l = np.sqrt(0.5 * (1 - pan)); r = np.sqrt(0.5 * (1 + pan))
        self.L[i:i + n] += x[:n] * gain * l
        self.R[i:i + n] += x[:n] * gain * r
        if rev:
            self.send[i:i + n] += x[:n] * gain * rev

    def render(self, rev_size=1.0):
        wet = reverb(self.send, 1.0, rev_size)[:len(self.L)] * 0.35
        L = self.L + wet; R = self.R + np.roll(wet, 331)
        # Seamless loop: fold everything past the loop end back onto the start.
        n = self.length
        L[:len(L) - n] += L[n:]; R[:len(R) - n] += R[n:]
        L = L[:n]; R = R[:n]
        st = np.stack([L, R])
        st = st / (np.max(np.abs(st)) + 1e-9) * 0.8
        return softclip(st, 1.1)


def kick(): return mix(thump(150, 42, 0.35, 0.1), 0.2 * highpass(noise(0.01), 3000))
def snare(): return mix(0.7 * bandpass(noise(0.2), 900, 6000) * exp_decay(int(0.2 * SR), 0.05), 0.4 * osc(185, 0.12) * exp_decay(int(0.12 * SR), 0.03))
def hat(open_=False): d = 0.18 if open_ else 0.04; return 0.35 * highpass(noise(d), 7000) * exp_decay(int(d * SR), d / 3)


def bass_note(m, dur, kind="square"):
    x = lp_fast(osc(hz(m), dur, kind, 0.4) + 0.5 * osc(hz(m - 12), dur), 900)
    return x * env(len(x), 0.005, dur * 0.6, 0.5, 0.03)


def pluck(m, dur, duty=0.25, cutoff=3500):
    x = lp_fast(osc(hz(m), dur, "square", duty), cutoff)
    return x * exp_decay(len(x), dur * 0.45) * env(len(x), 0.003, dur, 0, 0.01, 0)


def lead_note(m, dur, vib=5.5):
    t = t_of(dur)
    f = hz(m) * (1 + 0.006 * np.sin(2 * np.pi * vib * t) * np.clip(t / 0.15, 0, 1))
    x = lp_fast(0.6 * osc(f, dur, "square", 0.5) + 0.4 * osc(f * 1.003, dur, "saw"), 4200)
    return x * env(len(x), 0.01, 0.1, 0.7, 0.06)


def pad_chord(ms, dur):
    x = sum(osc(hz(m) * d, dur, "saw") for m in ms for d in (0.997, 1.0, 1.004))
    x = lp_fast(x, 1400)
    return x * env(len(x), 0.4, 0.3, 0.7, 0.5) / (3 * len(ms))


def melody(r, scale, chords, bars, density, octave=5):
    """Seeded melody following chord tones on strong beats, with an A A' B A structure."""
    def phrase(seed):
        rr = np.random.default_rng(seed)
        notes = []
        for bar in range(4):
            ch = chord_midi(chords[bar % len(chords)], octave)
            t = 0.0
            while t < 4:
                dur = rr.choice([0.5, 0.5, 1.0, 1.0, 1.5, 2.0]) if density < 0.6 else rr.choice([0.25, 0.5, 0.5, 0.5, 1.0])
                dur = min(dur, 4 - t)
                if t in (0.0, 2.0):
                    m = int(rr.choice(ch))
                else:
                    m = int(rr.choice(scale)) + 12 * (octave + 1)
                if rr.uniform() < density or t == 0:
                    notes.append((bar * 4 + t, m, dur))
                t += dur
        return notes
    a = phrase(r + 1); b = phrase(r + 2)
    a2 = [(t, m + (2 if i == len(a) - 1 else 0), d) for i, (t, m, d) in enumerate(a)]
    out = []
    for k, ph in enumerate([a, a2, b, a]):
        for t, m, d in ph:
            out.append((k * 16 + t, m, d))
    return [n for n in out if n[0] < bars * 4]


def make_track(name, bpm, chords, scale, key_root, bars=16, style="menu", seed=1):
    tr = Track(bpm, bars)
    K = kick(); Sn = snare(); H = hat(); HO = hat(True)
    for bar in range(bars):
        ch = chords[bar % len(chords)]
        cm = chord_midi(ch, 3)
        b0 = bar * 4
        # Pad
        tr.add(pad_chord([m + 12 for m in cm], 4 * tr.beat), b0, 0.0, 0.5 if style == "menu" else 0.35, rev=0.5)
        # Drums
        if style == "menu":
            for bt in (0, 2.5): tr.add(K, b0 + bt, 0, 0.7)
            tr.add(Sn, b0 + 1, 0.1, 0.35, rev=0.2); tr.add(Sn, b0 + 3, 0.1, 0.35, rev=0.2)
            for e in range(8): tr.add(H, b0 + e * 0.5, 0.3, 0.35 if e % 2 else 0.2)
        else:
            kp = [0, 1.5, 2, 3.5] if style == "battle" else [0, 0.75, 1.5, 2, 2.75, 3.5]
            for bt in kp: tr.add(K, b0 + bt, 0, 0.9)
            tr.add(Sn, b0 + 1, 0.1, 0.6, rev=0.15); tr.add(Sn, b0 + 3, 0.1, 0.6, rev=0.15)
            if bar % 4 == 3: [tr.add(Sn, b0 + 3.5 + k * 0.125, 0.1, 0.35) for k in range(4)]
            for e in range(16): tr.add(HO if e % 8 == 6 else H, b0 + e * 0.25, 0.3, 0.3 if e % 2 else 0.18)
        # Bass
        root = cm[0] - 12
        if style == "menu":
            tr.add(bass_note(root, 1.8 * tr.beat), b0, 0, 0.55); tr.add(bass_note(root + 7, 0.9 * tr.beat), b0 + 2, 0, 0.45); tr.add(bass_note(root, 0.9 * tr.beat), b0 + 3, 0, 0.45)
        else:
            for e in range(8):
                m = root + (12 if e % 4 == 3 else 0)
                tr.add(bass_note(m, 0.45 * tr.beat, "saw"), b0 + e * 0.5, 0, 0.6)
        # Arpeggio
        arp = cm + [cm[0] + 12]
        step = 0.5 if style == "menu" else 0.25
        for e in range(int(4 / step)):
            m = arp[e % len(arp)] + 24
            tr.add(pluck(m, step * tr.beat * 1.6, 0.25, 3000 if style == "menu" else 4500), b0 + e * step, -0.4 if e % 2 else 0.4, 0.22 if style == "menu" else 0.16, rev=0.3)
    # Lead melody
    for t, m, d in melody(seed, scale, chords, bars, 0.55 if style == "menu" else 0.8, 5 if style == "menu" else 5):
        tr.add(lead_note(m, d * tr.beat * 0.95), t, 0.15, 0.32 if style == "menu" else 0.28, rev=0.35)
    st = tr.render(1.1 if style == "menu" else 0.8)
    write(name, st, stereo=True, q=0.6)


def jingle(name, notes, bpm, style):
    beat = 60 / bpm
    total = sum(d for _, d in notes) * beat + 1.5
    L = np.zeros(int(total * SR))
    t = 0.0
    for m, d in notes:
        if m is not None:
            x = mix(lead_note(m, d * beat * 0.98) * 0.6, 0.4 * pluck(m + 12, d * beat, 0.5, 5000))
            if style == "win":
                for cm in chord_midi(["C", "F", "G", "C"][min(3, int(t))], 4):
                    x = mix(x, 0.12 * pluck(cm, d * beat, 0.5, 3000))
            i = int(t * beat * SR)
            L[i:i + len(x)] += x[:len(L) - i]
        t += d
    L = reverb(L, 0.3)[:len(L)]
    write(name, normalize(fade(L, 0.002, 0.3), -2.0, -16.0))


def music():
    make_track("music_menu", 100, ["Dm", "A#", "F", "C"], [2, 4, 5, 7, 9, 10, 0], "D", 16, "menu", seed=11)
    make_track("music_battle", 140, ["Em", "C", "G", "D"], [4, 6, 7, 9, 11, 0, 2], "E", 16, "battle", seed=23)
    make_track("music_boss", 150, ["Cm", "G#", "Fm", "G"], [0, 2, 3, 5, 7, 8, 11], "C", 16, "boss", seed=37)
    jingle("jingle_victory", [(72, 0.5), (76, 0.5), (79, 0.5), (84, 1.5), (83, 0.5), (84, 2)], 150, "win")
    jingle("jingle_defeat", [(67, 1), (66, 1), (65, 1), (64, 2.5)], 100, "lose")


# ---- voices -------------------------------------------------------------------------------------
# Wordless fighter shouts from a small formant synthesizer: a glottal pulse train shaped by three
# vowel resonances, with breath noise for the "h" onsets. The game pitches them per fighter.

VOWEL = {  # F1, F2, F3 in Hz
    "a": (780, 1250, 2550), "e": (520, 1850, 2600), "i": (330, 2250, 3000),
    "o": (520, 900, 2450), "u": (370, 820, 2350), "uh": (640, 1180, 2450),
}


def formant_voice(dur, f0_pts, vowel_pts, breath_pts=(0.0,), gain_pts=(1.0,), block=256):
    """f0_pts, vowel_pts, breath_pts and gain_pts are spread evenly over the duration."""
    n = int(dur * SR)
    x = np.linspace(0, 1, n)
    def curve(pts):
        return np.interp(x, np.linspace(0, 1, len(pts)), pts)
    vib = 1 + 0.012 * np.sin(2 * np.pi * 5.5 * np.arange(n) / SR) + 0.01 * lp_fast(rng.uniform(-1, 1, n), 25) * 8
    f0 = curve(f0_pts) * vib
    ph = np.cumsum(f0) / SR % 1.0
    # Rosenberg-like glottal flow derivative: smooth open phase, sharp closure.
    op = 0.6
    pulse = np.where(ph < op, np.sin(np.pi * ph / op) ** 2, 0.0)
    src = np.diff(pulse, prepend=0.0) * 30
    src = lp_fast(src, 4200)
    breath = curve(breath_pts)
    src = src * (1 - 0.7 * breath) + breath * 0.9 * rng.uniform(-1, 1, n)
    # Vowel formant tracks.
    names = [VOWEL[v] for v in vowel_pts]
    tracks = [curve([f[k] for f in names]) for k in range(3)]
    bws, gains = (90, 110, 160), (1.0, 0.55, 0.28)
    out = np.zeros(n)
    for k in range(3):
        zi = np.zeros(2)
        y = np.zeros(n)
        for s0 in range(0, n, block):
            s1 = min(n, s0 + block)
            f = tracks[k][(s0 + s1) // 2]
            r = np.exp(-np.pi * bws[k] / SR)
            th = 2 * np.pi * f / SR
            a = [1, -2 * r * np.cos(th), r * r]
            y[s0:s1], zi = lfilter([1 - r], a, src[s0:s1], zi=zi)
        out += gains[k] * y
    out *= curve(gain_pts)
    return softclip(out / (np.max(np.abs(out)) + 1e-9) * 1.3, 1.4)


def voices():
    V = {}
    V["vo_attack"] = formant_voice(0.24, (230, 250, 190), ("a", "a", "uh"), (0.9, 0.1, 0.05, 0.2), (0, 1, 0.8, 0))
    V["vo_heavy"] = formant_voice(0.36, (240, 300, 290, 210), ("i", "a", "a", "uh"), (0.8, 0.1, 0.05, 0.05, 0.3), (0, 1, 1, 0.7, 0))
    V["vo_hurt"] = formant_voice(0.26, (200, 170, 120), ("uh", "uh", "u"), (0.3, 0.1, 0.4), (0, 1, 0.6, 0))
    V["vo_ko"] = formant_voice(0.9, (260, 230, 160, 100), ("a", "a", "o", "u"), (0.2, 0.05, 0.1, 0.5), (0, 1, 0.9, 0.6, 0.3, 0))
    V["vo_ult"] = formant_voice(0.7, (200, 240, 300, 330, 280), ("uh", "a", "a", "a", "a"), (0.9, 0.2, 0.05, 0.05, 0.1, 0.4), (0, 0.7, 1, 1, 1, 0))
    V["vo_victory"] = formant_voice(0.55, (220, 300, 320, 260), ("i", "e", "a", "a"), (0.2, 0.05, 0.05, 0.3), (0, 1, 1, 0.8, 0))
    for name, x in V.items():
        write(name, normalize(fade(reverb(x, 0.12, 0.4), 0.003, 0.04), -3.0, -17.0))
    return list(V)


if __name__ == "__main__":
    names = sfx()
    music()
    names += voices()
    total = sum(os.path.getsize(os.path.join(OUT, f)) for f in os.listdir(OUT))
    print(f"wrote {len(names)} sfx and voice + 5 music files to {OUT} ({total // 1024} KB)")
