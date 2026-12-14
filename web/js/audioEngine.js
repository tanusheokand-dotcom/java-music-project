/**
 * Web Audio API procedural soundscape synthesizer for SoundWorld & StoryTune.
 * Generates genuine real-time ambient audio without external CORS/broken MP3 links.
 */
class AmbientEngine {
  constructor() {
    this.ctx = null;
    this.master = null;
    this.analyser = null;
    this.channels = {};
    this.timers = {};
  }

  ensureContext() {
    if (!this.ctx) {
      const AudioCtx = window.AudioContext || window.webkitAudioContext;
      this.ctx = new AudioCtx();
      this.master = this.ctx.createGain();
      this.master.gain.value = 0.8;
      this.analyser = this.ctx.createAnalyser();
      this.analyser.fftSize = 128;
      this.master.connect(this.analyser);
      this.analyser.connect(this.ctx.destination);
    }
    if (this.ctx.state === 'suspended') {
      this.ctx.resume();
    }
  }

  createNoiseBuffer(seconds = 3, color = 'pink') {
    const sr = this.ctx.sampleRate;
    const len = sr * seconds;
    const buffer = this.ctx.createBuffer(1, len, sr);
    const data = buffer.getChannelData(0);
    let b0 = 0, b1 = 0, b2 = 0, lastOut = 0;
    for (let i = 0; i < len; i++) {
      const white = Math.random() * 2 - 1;
      if (color === 'brown') {
        lastOut = (lastOut + 0.02 * white) / 1.02;
        data[i] = lastOut * 3.2;
      } else {
        b0 = 0.99765 * b0 + white * 0.099046;
        b1 = 0.96300 * b1 + white * 0.2965164;
        b2 = 0.57000 * b2 + white * 1.0526913;
        data[i] = (b0 + b1 + b2 + white * 0.1848) * 0.14;
      }
    }
    return buffer;
  }

  setChannelVolume(key, volume) {
    this.ensureContext();
    const vol = Math.max(0, Math.min(1, Number(volume) || 0));
    if (vol === 0) {
      this.stopChannel(key);
      return;
    }
    if (!this.channels[key]) {
      this.startChannel(key);
    }
    const ch = this.channels[key];
    if (ch && ch.gain) {
      ch.gain.gain.setTargetAtTime(vol * 0.65, this.ctx.currentTime, 0.08);
    }
  }

  startChannel(key) {
    const gain = this.ctx.createGain();
    gain.gain.value = 0.001;
    gain.connect(this.master);

    const nodes = [];
    if (key === 'rain' || key === 'library' || key === 'nature') {
      const src = this.ctx.createBufferSource();
      src.buffer = this.createNoiseBuffer(4, 'pink');
      src.loop = true;
      const filter = this.ctx.createBiquadFilter();
      filter.type = key === 'library' ? 'lowpass' : 'bandpass';
      filter.frequency.value = key === 'rain' ? 1400 : key === 'library' ? 420 : 900;
      filter.Q.value = key === 'rain' ? 0.7 : 0.9;
      src.connect(filter).connect(gain);
      src.start();
      nodes.push(src, filter);
    } else if (key === 'ocean') {
      const src = this.ctx.createBufferSource();
      src.buffer = this.createNoiseBuffer(4, 'brown');
      src.loop = true;
      const filter = this.ctx.createBiquadFilter();
      filter.type = 'lowpass';
      filter.frequency.value = 450;
      const lfo = this.ctx.createOscillator();
      const lfoGain = this.ctx.createGain();
      lfo.frequency.value = 0.14;
      lfoGain.gain.value = 260;
      lfo.connect(lfoGain).connect(filter.frequency);
      src.connect(filter).connect(gain);
      src.start();
      lfo.start();
      nodes.push(src, filter, lfo, lfoGain);
    } else if (key === 'forest') {
      const src = this.ctx.createBufferSource();
      src.buffer = this.createNoiseBuffer(4, 'pink');
      src.loop = true;
      const filter = this.ctx.createBiquadFilter();
      filter.type = 'bandpass';
      filter.frequency.value = 620;
      const lfo = this.ctx.createOscillator();
      const lfoGain = this.ctx.createGain();
      lfo.frequency.value = 0.22;
      lfoGain.gain.value = 180;
      lfo.connect(lfoGain).connect(filter.frequency);
      src.connect(filter).connect(gain);
      src.start();
      lfo.start();
      nodes.push(src, filter, lfo, lfoGain);
    } else if (key === 'space') {
      const osc1 = this.ctx.createOscillator();
      const osc2 = this.ctx.createOscillator();
      osc1.type = 'sine';
      osc2.type = 'triangle';
      osc1.frequency.value = 73.42;
      osc2.frequency.value = 110.0;
      const g2 = this.ctx.createGain();
      g2.gain.value = 0.25;
      osc1.connect(g2);
      osc2.connect(g2);
      g2.connect(gain);
      osc1.start();
      osc2.start();
      nodes.push(osc1, osc2, g2);
    } else if (key === 'fireplace') {
      const src = this.ctx.createBufferSource();
      src.buffer = this.createNoiseBuffer(3, 'brown');
      src.loop = true;
      const filter = this.ctx.createBiquadFilter();
      filter.type = 'lowpass';
      filter.frequency.value = 320;
      src.connect(filter).connect(gain);
      src.start();
      nodes.push(src, filter);
      this.timers[key] = setInterval(() => this.triggerCrackle(gain), 420);
    } else if (key === 'thunder') {
      const src = this.ctx.createBufferSource();
      src.buffer = this.createNoiseBuffer(4, 'brown');
      src.loop = true;
      const filter = this.ctx.createBiquadFilter();
      filter.type = 'lowpass';
      filter.frequency.value = 150;
      src.connect(filter).connect(gain);
      src.start();
      nodes.push(src, filter);
    } else if (key === 'birds') {
      this.timers[key] = setInterval(() => this.triggerBirdChirp(gain), 1500);
    }

    this.channels[key] = { gain, nodes };
  }

  triggerCrackle(dest) {
    if (!this.ctx || !dest) return;
    if (Math.random() > 0.55) return;
    const osc = this.ctx.createOscillator();
    const g = this.ctx.createGain();
    osc.type = 'triangle';
    osc.frequency.value = 900 + Math.random() * 1400;
    g.gain.setValueAtTime(0.08, this.ctx.currentTime);
    g.gain.exponentialRampToValueAtTime(0.001, this.ctx.currentTime + 0.045);
    osc.connect(g).connect(dest);
    osc.start();
    osc.stop(this.ctx.currentTime + 0.05);
  }

  triggerBirdChirp(dest) {
    if (!this.ctx || !dest) return;
    const now = this.ctx.currentTime;
    const osc = this.ctx.createOscillator();
    const g = this.ctx.createGain();
    const base = 1800 + Math.random() * 1100;
    osc.type = 'sine';
    osc.frequency.setValueAtTime(base, now);
    osc.frequency.exponentialRampToValueAtTime(base * 1.35, now + 0.09);
    osc.frequency.exponentialRampToValueAtTime(base * 0.9, now + 0.19);
    g.gain.setValueAtTime(0.001, now);
    g.gain.linearRampToValueAtTime(0.11, now + 0.03);
    g.gain.exponentialRampToValueAtTime(0.001, now + 0.22);
    osc.connect(g).connect(dest);
    osc.start(now);
    osc.stop(now + 0.24);
  }

  stopChannel(key) {
    if (this.timers[key]) {
      clearInterval(this.timers[key]);
      delete this.timers[key];
    }
    const ch = this.channels[key];
    if (!ch) return;
    ch.nodes.forEach(n => {
      try { n.stop?.(); } catch {}
      try { n.disconnect?.(); } catch {}
    });
    try { ch.gain.disconnect(); } catch {}
    delete this.channels[key];
  }

  stopAll() {
    Object.keys(this.channels).forEach(k => this.stopChannel(k));
  }

  getFrequencyData() {
    if (!this.analyser || Object.keys(this.channels).length === 0) return null;
    const arr = new Uint8Array(this.analyser.frequencyBinCount);
    this.analyser.getByteFrequencyData(arr);
    return arr;
  }
}

export const ambientEngine = new AmbientEngine();
