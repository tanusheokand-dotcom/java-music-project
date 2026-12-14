import { api, state, toast, esc } from './api.js';

/**
 * Persistent 30-second iTunes Audio Preview Player.
 * Never fakes playback progress; always reflects genuine HTMLAudioElement state.
 */
class SonoraPlayer {
  constructor() {
    this.audio = new Audio();
    this.audio.preload = 'metadata';
    this.queue = [];
    this.index = -1;
    this.shuffle = false;
    this.repeat = false;
    this.currentSong = null;
    this.onTrackChange = null;
  }

  init(onTrackChange) {
    this.onTrackChange = onTrackChange;

    const btnPlay = document.getElementById('btnPlayPause');
    const btnPrev = document.getElementById('btnPrev');
    const btnNext = document.getElementById('btnNext');
    const btnShuffle = document.getElementById('btnShuffle');
    const btnRepeat = document.getElementById('btnRepeat');
    const seekBar = document.getElementById('seekBar');
    const volumeBar = document.getElementById('volumeBar');
    const timeCur = document.getElementById('timeCurrent');
    const timeTot = document.getElementById('timeTotal');

    this.audio.volume = Number(volumeBar.value || 0.8);

    btnPlay.addEventListener('click', () => this.togglePlay());
    btnPrev.addEventListener('click', () => this.prev());
    btnNext.addEventListener('click', () => this.next());

    btnShuffle.addEventListener('click', () => {
      this.shuffle = !this.shuffle;
      btnShuffle.classList.toggle('active', this.shuffle);
      toast(this.shuffle ? 'Shuffle enabled' : 'Shuffle disabled');
    });

    btnRepeat.addEventListener('click', () => {
      this.repeat = !this.repeat;
      btnRepeat.classList.toggle('active', this.repeat);
      toast(this.repeat ? 'Repeat track enabled' : 'Repeat disabled');
    });

    volumeBar.addEventListener('input', () => {
      this.audio.volume = Number(volumeBar.value);
    });

    seekBar.addEventListener('input', () => {
      if (this.audio.duration && !isNaN(this.audio.duration)) {
        this.audio.currentTime = (Number(seekBar.value) / 100) * this.audio.duration;
      }
    });

    this.audio.addEventListener('loadedmetadata', () => {
      const dur = this.audio.duration;
      if (dur && !isNaN(dur)) {
        timeTot.textContent = formatSec(dur);
        seekBar.disabled = false;
      }
    });

    this.audio.addEventListener('timeupdate', () => {
      const cur = this.audio.currentTime || 0;
      const dur = this.audio.duration || 0;
      timeCur.textContent = formatSec(cur);
      if (dur > 0) {
        seekBar.value = String((cur / dur) * 100);
      }
    });

    this.audio.addEventListener('play', () => {
      btnPlay.textContent = '⏸';
    });

    this.audio.addEventListener('pause', () => {
      btnPlay.textContent = '▶';
    });

    this.audio.addEventListener('ended', () => {
      if (this.repeat) {
        this.audio.currentTime = 0;
        this.audio.play().catch(() => {});
      } else {
        this.next();
      }
    });

    this.audio.addEventListener('error', () => {
      toast('Could not load this 30s audio preview stream.', true);
      btnPlay.textContent = '▶';
    });

    document.getElementById('btnToggleQueue').addEventListener('click', () => {
      document.getElementById('queueDrawer').classList.toggle('hidden');
    });
    document.getElementById('closeQueueBtn').addEventListener('click', () => {
      document.getElementById('queueDrawer').classList.add('hidden');
    });
  }

  playTrack(song, list = null, idx = 0) {
    if (!song || !song.previewUrl) {
      toast('Audio preview is unavailable for this song.', true);
      return;
    }
    if (Array.isArray(list) && list.length > 0) {
      this.queue = list.filter(s => s && s.previewUrl);
      const found = this.queue.findIndex(s => s.externalTrackId === song.externalTrackId && s.title === song.title);
      this.index = found >= 0 ? found : Math.min(idx, this.queue.length - 1);
    } else if (!this.queue.some(s => s.externalTrackId === song.externalTrackId)) {
      this.queue.push(song);
      this.index = this.queue.length - 1;
    }

    this.currentSong = song;
    this.audio.src = song.previewUrl;
    this.audio.currentTime = 0;
    document.getElementById('seekBar').value = '0';
    document.getElementById('seekBar').disabled = false;
    document.getElementById('timeCurrent').textContent = '0:00';
    document.getElementById('timeTotal').textContent = '0:30';

    const art = document.getElementById('playerArt');
    const ph = document.getElementById('playerArtPlaceholder');
    if (song.artworkUrl) {
      art.src = song.artworkUrl;
      art.classList.remove('hidden');
      ph.classList.add('hidden');
    } else {
      art.classList.add('hidden');
      ph.classList.remove('hidden');
    }
    document.getElementById('playerTitle').textContent = song.title;
    document.getElementById('playerArtist').textContent = `${song.artistName}${song.albumName ? ' · ' + song.albumName : ''}`;
    document.getElementById('previewBadge').classList.remove('hidden');

    this.audio.play().catch(() => toast('Click play again to start audio.', true));
    this.renderQueue();
    this.onTrackChange?.(song);

    if (state.token) {
      api('/api/library/history', {
        method: 'POST',
        body: JSON.stringify({ ...song, sourceModule: state.activeRoute, playedSeconds: 30 })
      }).catch(() => {});
    }
  }

  togglePlay() {
    if (!this.currentSong) {
      toast('Pick any track with a 30s preview first.');
      return;
    }
    if (this.audio.paused) this.audio.play().catch(() => {});
    else this.audio.pause();
  }

  next() {
    if (this.queue.length === 0) return;
    if (this.shuffle && this.queue.length > 1) {
      let nextIdx = Math.floor(Math.random() * this.queue.length);
      if (nextIdx === this.index) nextIdx = (this.index + 1) % this.queue.length;
      this.index = nextIdx;
    } else {
      this.index = (this.index + 1) % this.queue.length;
    }
    this.playTrack(this.queue[this.index]);
  }

  prev() {
    if (this.queue.length === 0) return;
    if (this.audio.currentTime > 3) {
      this.audio.currentTime = 0;
      return;
    }
    this.index = (this.index - 1 + this.queue.length) % this.queue.length;
    this.playTrack(this.queue[this.index]);
  }

  renderQueue() {
    document.getElementById('queueCount').textContent = String(this.queue.length);
    const list = document.getElementById('queueList');
    if (this.queue.length === 0) {
      list.innerHTML = '<div style="color:var(--text-muted);font-size:0.86rem;padding:12px;">Queue is empty. Play any song to build your queue.</div>';
      return;
    }
    list.innerHTML = '';
    this.queue.forEach((s, i) => {
      const row = document.createElement('div');
      row.className = 'queue-row' + (i === this.index ? ' active' : '');
      row.innerHTML = `
        <img src="${esc(s.artworkUrl || '')}" alt="" />
        <div style="min-width:0;flex:1;">
          <div style="font-weight:600;font-size:0.84rem;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${esc(s.title)}</div>
          <div style="font-size:0.74rem;color:var(--text-muted);white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${esc(s.artistName)}</div>
        </div>
        <span class="tag-pill cyan">30s</span>
      `;
      row.addEventListener('click', () => {
        this.index = i;
        this.playTrack(s);
      });
      list.appendChild(row);
    });
  }

  isPlaying() {
    return !this.audio.paused && !this.audio.ended && Boolean(this.currentSong);
  }
}

function formatSec(sec) {
  const s = Math.max(0, Math.floor(sec));
  const m = Math.floor(s / 60);
  const rem = s % 60;
  return `${m}:${String(rem).padStart(2, '0')}`;
}

export const player = new SonoraPlayer();
