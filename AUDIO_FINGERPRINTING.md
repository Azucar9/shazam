# Audio Fingerprinting Specification

This document details the exact mathematical formulas, signal processing parameters, bit layouts, and scoring logic implemented in the **Shzm** music identification engine.

---

## 1. Signal Processing Specifications

| Parameter | Value | Rationale |
|---|---|---|
| Sample Rate ($F_s$) | 11,025 Hz | Nyquist frequency at 5,512.5 Hz captures the dominant musical harmonics while halving memory and FFT complexity compared to 22.05 kHz or 44.1 kHz. |
| Audio Channels | 1 (Mono) | Phase differences between stereo channels are a source of noise rather than identifying signal. |
| Bit Depth | Signed 16-bit PCM | High dynamic range ($\approx 96\text{ dB}$) with compact 2 bytes per sample. |
| Window Function | Hann (Hanning) | Reduces spectral leakage between adjacent frequency bins. |
| Window Size ($N$) | 2,048 samples | $185.76\text{ ms}$ time resolution; provides a frequency resolution of $\Delta f = \frac{11025}{2048} \approx 5.383\text{ Hz}$ per bin. |
| Hop Size ($H$) | 512 samples | $46.44\text{ ms}$ hop step (75% overlap) ensures transient peaks across frame boundaries are not attenuated. |
| Frequency Bins ($K$) | 1,024 bins | Frequencies from $0\text{ Hz}$ (bin 0) to $5,507.12\text{ Hz}$ (bin 1023). |

---

## 2. Spectrogram Computation

For each frame $m$, a slice of 2,048 audio samples $x[n]$ is extracted and multiplied by the Hann window:
$$w[n] = 0.5 \cdot \left(1 - \cos\left(\frac{2\pi n}{N - 1}\right)\right), \quad 0 \le n < N$$

The windowed frame $x_w[n] = x[n] \cdot w[n]$ is transformed using a Radix-2 Cooley-Tukey Fast Fourier Transform:
$$X[k] = \sum_{n=0}^{N-1} x_w[n] \cdot e^{-j 2\pi k n / N}, \quad 0 \le k < \frac{N}{2}$$

The logarithmic power magnitude in decibels is calculated as:
$$S[m, k] = 20 \cdot \log_{10}\left(\sqrt{\text{Re}(X[k])^2 + \text{Im}(X[k])^2} + 10^{-9}\right)$$

A noise floor threshold of $-60.0\text{ dB}$ is applied to eliminate background room silence and sensor noise.

---

## 3. Sub-Band Peak Detection

Human hearing and musical energy are logarithmic across the frequency spectrum. To prevent loud low-frequency bass lines from masking delicate high-frequency percussion or vocal harmonics, peak detection is split across **5 logarithmic sub-bands**:

| Band | Frequency Range | Bin Range ($k$) | Musical Significance |
|---|---|---|---|
| Band 0 | $0 - 100\text{ Hz}$ | $0 - 18$ | Sub-bass, bass drum fundamental |
| Band 1 | $100 - 400\text{ Hz}$ | $19 - 74$ | Bass guitar, low-mid resonance |
| Band 2 | $400 - 1000\text{ Hz}$ | $75 - 185$ | Vocal fundamentals, rhythm guitar |
| Band 3 | $1000 - 2500\text{ Hz}$ | $186 - 464$ | Vocal clarity, brass, lead synthesizers |
| Band 4 | $2500 - 5500\text{ Hz}$ | $465 - 1023$ | Hi-hats, cymbals, harmonic overtones |

A point $(m, k)$ is declared a peak if:
1. $S[m, k] > -60.0\text{ dB}$
2. $S[m, k]$ is the local maximum within a neighborhood of $\pm 2$ frames in time ($[m-2, m+2]$) and $\pm 1$ bin in frequency ($[k-1, k+1]$).

---

## 4. Combinatorial Hash Pairing

Single peaks are prone to false-positive collisions across a large song catalog. Shzm pairs each anchor peak with future peaks inside a **target zone forward window**:
- Time offset minimum: $\Delta t_{\min} = 2$ frames ($\approx 92.88\text{ ms}$)
- Time offset maximum: $\Delta t_{\max} = 50$ frames ($\approx 2.32\text{ s}$)
- Fan-out ($N$): Up to 5 target peaks per anchor peak.

Each pair $(f_1, f_2, \Delta t)$ is encoded into a single **32-bit signed INTEGER**:

```
 31             22 21             12 11                      0
┌─────────────────┬─────────────────┬─────────────────────────┐
│  f1 (10 bits)   │  f2 (10 bits)   │     Δt (12 bits)        │
│    (0 – 1023)   │    (0 – 1023)   │      (0 – 4095)         │
└─────────────────┴─────────────────┴─────────────────────────┘
```

Bit-packing formula:
$$\text{hash} = (f_1 \ll 22) \mid (f_2 \ll 12) \mid \Delta t$$

---

## 5. Time-Offset Voting & Scoring

When querying with a sample, the query produces fingerprints with time offsets $t_{\text{query}}$. The database returns matches with stored time offsets $t_{\text{db}}$.

For every match on the same candidate song:
$$\Delta T = t_{\text{db}} - t_{\text{query}}$$

Because the true song was played at a constant tempo relative to the recording, all legitimate matches will yield the **identical** time difference $\Delta T$. Spurious hash collisions scatter randomly across the timeline.

Deltas are quantized into buckets of 2 frames:
$$\text{Bucket}(\Delta T) = \left\lfloor \frac{\Delta T}{2} \right\rfloor$$

The dominant bucket count ($C_{\text{dom}}$), total candidate matches ($C_{\text{total}}$), unique query offset breadth ($U_{\text{query}}$), and runner-up margin ($M_{\text{runner}}$) form the final composite confidence:

$$\text{Confidence} = 0.35 \cdot \frac{C_{\text{dom}}}{\text{targetMatches}} + 0.35 \cdot \frac{C_{\text{dom}}}{C_{\text{total}}} + 0.15 \cdot \frac{U_{\text{query}}}{C_{\text{dom}}} + 0.15 \cdot M_{\text{runner}}$$

A match is confirmed if:
- $C_{\text{dom}} \ge 5$
- $\text{Confidence} \ge 0.60$
- $C_{\text{dom}} \ge 1.2 \times C_{\text{second\_best}}$
