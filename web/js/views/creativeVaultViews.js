import { api, state, toast, esc, createSongCard } from '../api.js';
import { buildCardHandlers, openAuthModal } from './coreViews.js';
import { ambientEngine } from '../audioEngine.js';
import { player } from '../player.js';

export async function renderSoundWorld(container) {
  const channels = [
    { key: 'rain', label: 'Rain', icon: '🌧' },
    { key: 'ocean', label: 'Ocean Waves', icon: '🌊' },
    { key: 'forest', label: 'Forest Wind', icon: '🌲' },
    { key: 'birds', label: 'Birds', icon: '🐦' },
    { key: 'thunder', label: 'Thunder', icon: '⛈' },
    { key: 'library', label: 'Library Ambience', icon: '📚' },
    { key: 'space', label: 'Space Ambience', icon: '🪐' },
    { key: 'fireplace', label: 'Fireplace', icon: '🔥' },
    { key: 'nature', label: 'Nature Stream', icon: '🍃' }
  ];

  let presets = [];
  if (state.token) {
    const res = await api('/api/soundworld').catch(() => ({ presets: [] }));
    presets = res.presets || [];
  }

  container.innerHTML = `
    <div class="hero-banner">
      <div class="hero-eyebrow">≋ SOUNDWORLD · PROCEDURAL AMBIENT STUDIO</div>
      <h1 class="hero-title">Craft Your Own Sound Environment</h1>
      <p class="hero-subtitle">Mix multiple real-time synthesized ambient layers, adjust individual volumes, and save presets to MySQL.</p>
      <div class="form-row">
        <button class="btn-secondary" id="swStopAll">Mute All Layers</button>
        <input class="input-field" id="swPresetName" placeholder="Preset name (e.g. Cozy Rainy Library)" style="max-width:260px;" />
        <button class="btn-primary" id="swSaveBtn">Save Environment</button>
      </div>
    </div>
    <div class="grid-wide" id="swGrid" style="margin-bottom:24px;"></div>
    <div class="section-head"><h2>Saved Sound Environments</h2></div>
    <div class="grid-wide" id="swPresets"></div>
  `;

  const grid = container.querySelector('#swGrid');
  channels.forEach(ch => {
    const val = state.soundMix[ch.key] || 0;
    const card = document.createElement('div');
    card.className = 'glass-card';
    card.innerHTML = `
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
        <div style="font-weight:700;">${ch.icon} ${esc(ch.label)}</div>
        <span class="tag-pill cyan" id="lbl-${ch.key}">${Math.round(val * 100)}%</span>
      </div>
      <input type="range" class="range-slider sw-slider" data-key="${ch.key}" min="0" max="1" step="0.02" value="${val}" style="width:100%;" />
    `;
    card.querySelector('.sw-slider').addEventListener('input', (e) => {
      const v = Number(e.target.value);
      state.soundMix[ch.key] = v;
      card.querySelector(`#lbl-${ch.key}`).textContent = `${Math.round(v * 100)}%`;
      ambientEngine.setChannelVolume(ch.key, v);
    });
    grid.appendChild(card);
  });

  container.querySelector('#swStopAll').onclick = () => {
    ambientEngine.stopAll();
    Object.keys(state.soundMix).forEach(k => state.soundMix[k] = 0);
    renderSoundWorld(container);
    toast('All ambient channels muted.');
  };

  container.querySelector('#swSaveBtn').onclick = async () => {
    if (!state.token) { openAuthModal('login'); return toast('Sign in to save custom sound mixes.'); }
    const name = container.querySelector('#swPresetName').value.trim();
    if (!name) return toast('Enter a preset name.', true);
    await api('/api/soundworld', { method: 'POST', body: JSON.stringify({ name, mix: state.soundMix }) });
    toast(`Saved "${name}"!`);
    renderSoundWorld(container);
  };

  const pBox = container.querySelector('#swPresets');
  if (!state.token) {
    pBox.innerHTML = '<div class="glass-card" style="color:var(--text-muted);">Sign in to save and recall your custom SoundWorld mixes.</div>';
  } else if (!presets.length) {
    pBox.innerHTML = '<div class="glass-card" style="color:var(--text-muted);">No saved presets yet. Adjust sliders above and click Save Environment.</div>';
  } else {
    presets.forEach(p => {
      const c = document.createElement('div');
      c.className = 'glass-card';
      c.innerHTML = `<div style="display:flex;justify-content:space-between;align-items:center;"><strong>${esc(p.name)}</strong><button class="icon-btn del-sw">🗑</button></div><div style="margin-top:10px;"><button class="btn-chip apply-sw">▶ Load Mix</button></div>`;
      c.querySelector('.apply-sw').onclick = () => {
        const mix = JSON.parse(p.mixJson || '{}');
        ambientEngine.stopAll();
        Object.keys(state.soundMix).forEach(k => {
          const v = Number(mix[k] || 0);
          state.soundMix[k] = v;
          if (v > 0) ambientEngine.setChannelVolume(k, v);
        });
        toast(`Loaded "${p.name}"!`);
        renderSoundWorld(container);
      };
      c.querySelector('.del-sw').onclick = async () => {
        await api(`/api/soundworld/${p.id}`, { method: 'DELETE' });
        renderSoundWorld(container);
      };
      pBox.appendChild(c);
    });
  }
}

let canvasRaf = null;

export function renderSoundCanvas(container) {
  if (canvasRaf) cancelAnimationFrame(canvasRaf);
  let mode = 'waves';
  let phase = 0;

  container.innerHTML = `
    <div class="section-head">
      <h2>∿ SoundCanvas Visualizer</h2>
      <div class="form-row">
        <button class="pill-tab active" data-mode="waves">Sound Waves</button>
        <button class="pill-tab" data-mode="bars">Aurora Spectrum</button>
        <button class="pill-tab" data-mode="orbital">Orbital Nebula</button>
        <button class="pill-tab" data-mode="pulse">Geometric Pulse</button>
        <button class="btn-secondary" id="canvasFullBtn">⛶ Fullscreen</button>
      </div>
    </div>
    <canvas id="sonoraCanvas" class="canvas-stage"></canvas>
    <div class="glass-card" style="margin-top:14px;display:flex;justify-content:space-between;align-items:center;">
      <div><strong>Now Visualizing:</strong> ${esc(player.currentSong ? `${player.currentSong.title} — ${player.currentSong.artistName}` : 'Ambient / Harmonic Idle State (Play a track or SoundWorld mix)')}</div>
      <span class="tag-pill cyan">${player.isPlaying() ? 'LIVE PLAYBACK' : 'AMBIENT PULSE'}</span>
    </div>
  `;

  container.querySelectorAll('.pill-tab').forEach(b => {
    b.onclick = () => {
      container.querySelectorAll('.pill-tab').forEach(x => x.classList.remove('active'));
      b.classList.add('active');
      mode = b.dataset.mode;
    };
  });

  const canvas = container.querySelector('#sonoraCanvas');
  container.querySelector('#canvasFullBtn').onclick = () => canvas.requestFullscreen?.();
  const ctx = canvas.getContext('2d');

  const draw = () => {
    if (!document.body.contains(canvas)) return;
    canvas.width = canvas.clientWidth;
    canvas.height = canvas.clientHeight;
    const w = canvas.width;
    const h = canvas.height;
    ctx.clearRect(0, 0, w, h);

    const freq = ambientEngine.getFrequencyData();
    const activePlayback = player.isPlaying();
    phase += activePlayback ? 0.065 : 0.025;

    const getAmp = (i, count) => {
      if (freq && freq.length) return freq[i % freq.length] / 255;
      const base = activePlayback ? 0.58 : 0.2;
      return Math.max(0.08, base + 0.35 * Math.sin(phase * 1.8 + i * 0.45) * Math.cos(phase * 0.7 - i * 0.15));
    };

    if (mode === 'waves') {
      for (let layer = 0; layer < 4; layer++) {
        ctx.beginPath();
        const hue = 255 + layer * 28;
        ctx.strokeStyle = `hsla(${hue}, 90%, 68%, ${0.85 - layer * 0.16})`;
        ctx.lineWidth = 3 - layer * 0.4;
        for (let x = 0; x <= w; x += 8) {
          const amp = getAmp(Math.floor(x / 16) + layer * 4, 64) * (h * 0.28);
          const y = h / 2 + Math.sin(x * 0.015 + phase + layer) * amp;
          if (x === 0) ctx.moveTo(x, y);
          else ctx.lineTo(x, y);
        }
        ctx.stroke();
      }
    } else if (mode === 'bars') {
      const bars = 48;
      const bw = w / bars;
      for (let i = 0; i < bars; i++) {
        const amp = getAmp(i, bars);
        const bh = amp * (h * 0.78);
        const grad = ctx.createLinearGradient(0, h, 0, h - bh);
        grad.addColorStop(0, '#7c3aed');
        grad.addColorStop(0.5, '#d946ef');
        grad.addColorStop(1, '#22d3ee');
        ctx.fillStyle = grad;
        ctx.fillRect(i * bw + 3, h - bh, Math.max(4, bw - 6), bh);
      }
    } else if (mode === 'orbital') {
      const cx = w / 2, cy = h / 2;
      for (let i = 0; i < 36; i++) {
        const angle = (i / 36) * Math.PI * 2 + phase * 0.4;
        const r = 75 + getAmp(i, 36) * 120;
        const x = cx + Math.cos(angle) * r;
        const y = cy + Math.sin(angle) * r;
        ctx.fillStyle = i % 2 === 0 ? '#a78bfa' : '#22d3ee';
        ctx.beginPath();
        ctx.arc(x, y, 4 + getAmp(i, 36) * 6, 0, Math.PI * 2);
        ctx.fill();
      }
    } else {
      const cx = w / 2, cy = h / 2;
      for (let rIdx = 1; rIdx <= 5; rIdx++) {
        const radius = rIdx * 34 + getAmp(rIdx * 5, 16) * 45;
        ctx.strokeStyle = `hsla(${250 + rIdx * 20}, 92%, 68%, 0.7)`;
        ctx.lineWidth = 2.5;
        ctx.beginPath();
        ctx.arc(cx, cy, radius, 0, Math.PI * 2);
        ctx.stroke();
      }
    }
    canvasRaf = requestAnimationFrame(draw);
  };
  draw();
}

export async function renderSongDiary(container) {
  if (!state.token) {
    container.innerHTML = `<div class="glass-card"><h2>✎ SongDiary</h2><p style="color:var(--text-muted);">Sign in to write your personal musical journal and monthly timeline.</p><button class="btn-primary" id="sdAuth">Sign In</button></div>`;
    container.querySelector('#sdAuth').onclick = () => openAuthModal('login', () => renderSongDiary(container));
    return;
  }
  const res = await api('/api/diary');
  const entries = res.entries || [];
  const cur = player.currentSong;

  container.innerHTML = `
    <div class="hero-banner">
      <div class="hero-eyebrow">✎ SONGDIARY · PERSONAL MUSIC JOURNAL</div>
      <h1 class="hero-title">Pair Today's Song With Your Story</h1>
      <p class="hero-subtitle">Capture memories, moods, and reflections alongside the soundtrack of your day.</p>
    </div>
    <div class="grid-2">
      <form class="glass-card form-stack" id="diaryForm">
        <h3 style="margin-top:0;">New Diary Entry</h3>
        <input class="input-field" name="songTitle" value="${esc(cur?.title || '')}" placeholder="Song of the day..." required />
        <input class="input-field" name="artistName" value="${esc(cur?.artistName || '')}" placeholder="Artist..." required />
        <input class="input-field" name="artworkUrl" type="hidden" value="${esc(cur?.artworkUrl || '')}" />
        <div class="form-row">
          <input class="input-field" name="entryDate" type="date" value="${new Date().toISOString().slice(0, 10)}" style="flex:1;" required />
          <select class="input-field" name="moodTag" style="flex:1;">
            <option>Nostalgic</option><option>Happy</option><option>Peaceful</option><option>Motivated</option><option>Melancholy</option>
          </select>
        </div>
        <textarea class="input-field" name="note" rows="4" placeholder="Write your memory or reflection..." required></textarea>
        <button class="btn-primary" type="submit">Save Memory</button>
      </form>
      <div class="glass-card">
        <h3 style="margin-top:0;">Monthly Timeline (${entries.length})</h3>
        <div class="form-stack" id="diaryList"></div>
      </div>
    </div>
  `;

  container.querySelector('#diaryForm').onsubmit = async (e) => {
    e.preventDefault();
    const body = Object.fromEntries(new FormData(e.target).entries());
    await api('/api/diary', { method: 'POST', body: JSON.stringify(body) });
    toast('Diary entry saved!');
    renderSongDiary(container);
  };

  const list = container.querySelector('#diaryList');
  if (!entries.length) list.innerHTML = '<p style="color:var(--text-muted);">No entries yet.</p>';
  entries.forEach(en => {
    const item = document.createElement('div');
    item.style.cssText = 'padding:12px;border-radius:12px;background:rgba(255,255,255,0.03);border:1px solid rgba(255,255,255,0.08);';
    item.innerHTML = `
      <div style="display:flex;justify-content:space-between;align-items:center;">
        <div><strong>${esc(en.songTitle)}</strong> — ${esc(en.artistName)}</div>
        <div>
          <span class="tag-pill">${esc(en.entryDate)}</span>
          <button class="icon-btn fav-d ${en.favourite ? 'active' : ''}">${en.favourite ? '♥' : '♡'}</button>
          <button class="icon-btn del-d">🗑</button>
        </div>
      </div>
      <div style="margin-top:6px;font-size:0.86rem;color:var(--text-muted);">${esc(en.note)}</div>
    `;
    item.querySelector('.fav-d').onclick = async () => { await api(`/api/diary/${en.id}/favourite`, { method: 'POST' }); renderSongDiary(container); };
    item.querySelector('.del-d').onclick = async () => { await api(`/api/diary/${en.id}`, { method: 'DELETE' }); renderSongDiary(container); };
    list.appendChild(item);
  });
}

export async function renderFutureBeats(container) {
  if (!state.token) {
    container.innerHTML = `<div class="glass-card"><h2>⌛ FutureBeats Time Capsule</h2><p style="color:var(--text-muted);">Sign in to seal songs and messages for your future self.</p><button class="btn-primary" id="fbAuth">Sign In</button></div>`;
    container.querySelector('#fbAuth').onclick = () => openAuthModal('login', () => renderFutureBeats(container));
    return;
  }
  const res = await api('/api/futurebeats');
  const cur = player.currentSong;
  const tomorrow = new Date(Date.now() + 86400000 * 30).toISOString().slice(0, 10);

  container.innerHTML = `
    <div class="hero-banner">
      <div class="hero-eyebrow">⌛ FUTUREBEATS · MUSICAL TIME CAPSULE</div>
      <h1 class="hero-title">Send a Song to Your Future Self</h1>
      <p class="hero-subtitle">Seal a track and personal message until a future unlock date arrives.</p>
    </div>
    <div class="grid-2">
      <form class="glass-card form-stack" id="fbForm">
        <h3 style="margin-top:0;">Seal New Capsule</h3>
        <input class="input-field" name="songTitle" value="${esc(cur?.title || '')}" placeholder="Song title..." required />
        <input class="input-field" name="artistName" value="${esc(cur?.artistName || '')}" placeholder="Artist..." required />
        <input class="input-field" name="artworkUrl" type="hidden" value="${esc(cur?.artworkUrl || '')}" />
        <input class="input-field" name="previewUrl" type="hidden" value="${esc(cur?.previewUrl || '')}" />
        <label>Unlock Date <input class="input-field" name="unlockDate" type="date" value="${tomorrow}" required /></label>
        <textarea class="input-field" name="message" rows="3" placeholder="Message to unlock on that date..." required></textarea>
        <button class="btn-primary" type="submit">Lock Time Capsule</button>
      </form>
      <div class="glass-card">
        <h3 style="margin-top:0;">Your Capsules (${(res.capsules || []).length})</h3>
        <div class="form-stack" id="fbList"></div>
      </div>
    </div>
  `;

  container.querySelector('#fbForm').onsubmit = async (e) => {
    e.preventDefault();
    const body = Object.fromEntries(new FormData(e.target).entries());
    await api('/api/futurebeats', { method: 'POST', body: JSON.stringify(body) });
    toast('Time capsule sealed!');
    renderFutureBeats(container);
  };

  const list = container.querySelector('#fbList');
  (res.capsules || []).forEach(c => {
    const el = document.createElement('div');
    el.style.cssText = 'padding:12px;border-radius:12px;background:rgba(255,255,255,0.03);border:1px solid rgba(255,255,255,0.08);';
    el.innerHTML = `
      <div style="display:flex;justify-content:space-between;align-items:center;">
        <strong>${esc(c.songTitle)} — ${esc(c.artistName)}</strong>
        <span class="tag-pill ${c.unlocked ? 'green' : 'warn'}">${c.unlocked ? '🔓 Unlocked' : '🔒 ' + esc(c.unlockDate)}</span>
      </div>
      <div style="margin-top:6px;font-size:0.86rem;color:var(--text-muted);">${esc(c.message)}</div>
    `;
    list.appendChild(el);
  });
}

export async function renderSmartPlaylist(container) {
  if (!state.token) {
    container.innerHTML = `<div class="glass-card"><h2>✧ Smart Playlist Generator</h2><p style="color:var(--text-muted);">Sign in so SONORA can analyze your favourites and history.</p><button class="btn-primary" id="spAuth">Sign In</button></div>`;
    container.querySelector('#spAuth').onclick = () => openAuthModal('login', () => renderSmartPlaylist(container));
    return;
  }
  container.innerHTML = `
    <div class="hero-banner">
      <div class="hero-eyebrow">✧ SMART PLAYLIST GENERATOR</div>
      <h1 class="hero-title">Intelligent Personalized Mixes</h1>
      <p class="hero-subtitle">Blends your MySQL favourites, listening history, preferred genres, and target mood.</p>
    </div>
    <div class="glass-card" style="margin-bottom:20px;">
      <div class="form-row">
        <select class="input-field" id="spMood" style="width:180px;">
          <option>Chill</option><option>Energetic</option><option>Happy</option><option>Focused</option><option>Romantic</option><option>Nostalgic</option>
        </select>
        <input class="input-field" id="spGenre" placeholder="Target genre (e.g. Indie, Jazz, Pop)" style="width:240px;" />
        <button class="btn-primary" id="spGenBtn">Generate Smart Playlist</button>
      </div>
    </div>
    <div id="spResult"></div>
  `;

  const generate = async () => {
    const mood = container.querySelector('#spMood').value;
    const genre = container.querySelector('#spGenre').value;
    const res = await api('/api/playlists/smart', { method: 'POST', body: JSON.stringify({ mood, genre }) });
    const handlers = buildCardHandlers();
    const box = container.querySelector('#spResult');
    box.innerHTML = `
      <div class="glass-card" style="margin-bottom:18px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
        <div>
          <h2 style="margin:0;">${esc(res.suggestedName)}</h2>
          <div style="color:var(--text-muted);font-size:0.84rem;">Seeded from ${res.basedOn.favouritesUsed} favourites, ${res.basedOn.historyUsed} history plays & artist "${esc(res.basedOn.seedArtist)}"</div>
        </div>
        <button class="btn-primary" id="saveSmartBtn">Save to My Playlists</button>
      </div>
      <div class="grid-cards" id="spSongs"></div>
    `;
    (res.songs || []).forEach((s, i) => box.querySelector('#spSongs').appendChild(createSongCard(s, res.songs, i, handlers)));
    box.querySelector('#saveSmartBtn').onclick = async () => {
      await api('/api/playlists', { method: 'POST', body: JSON.stringify({ name: res.suggestedName, category: 'Smart Mix', songs: res.songs || [] }) });
      toast(`Saved "${res.suggestedName}"!`);
    };
  };
  container.querySelector('#spGenBtn').onclick = generate;
  await generate();
}

export async function renderTimeline(container) {
  if (!state.token) {
    container.innerHTML = `<div class="glass-card"><h2>▤ Music Memory Timeline</h2><p style="color:var(--text-muted);">Sign in to view your real listening analytics and monthly activity.</p><button class="btn-primary" id="tlAuth">Sign In</button></div>`;
    container.querySelector('#tlAuth').onclick = () => openAuthModal('login', () => renderTimeline(container));
    return;
  }
  const st = await api('/api/timeline');
  const maxArtist = Math.max(1, ...(st.topArtists || []).map(a => a.plays));
  const maxGenre = Math.max(1, ...(st.topGenres || []).map(g => g.plays));
  const handlers = buildCardHandlers();

  container.innerHTML = `
    <div class="section-head"><h2>▤ Music Memory Timeline & Analytics</h2></div>
    <div class="grid-wide" style="margin-bottom:22px;">
      <div class="stat-tile"><div class="stat-value">${st.totalPlays || 0}</div><div class="stat-label">Total Logged Plays</div></div>
      <div class="stat-tile"><div class="stat-value">${st.uniqueArtists || 0}</div><div class="stat-label">Artists Discovered</div></div>
      <div class="stat-tile"><div class="stat-value">${(st.topGenres || [])[0]?.genre || '—'}</div><div class="stat-label">Top Genre</div></div>
    </div>
    <div class="grid-2" style="margin-bottom:24px;">
      <div class="glass-card">
        <h3 style="margin-top:0;">Top Artists</h3>
        ${(st.topArtists || []).length ? st.topArtists.map(a => `<div class="bar-row"><span style="width:130px;font-size:0.84rem;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${esc(a.artistName)}</span><div class="bar-track"><div class="bar-fill" style="width:${(a.plays / maxArtist) * 100}%"></div></div><span>${a.plays}</span></div>`).join('') : '<p style="color:var(--text-muted);">Play tracks to populate real analytics.</p>'}
      </div>
      <div class="glass-card">
        <h3 style="margin-top:0;">Top Genres & Monthly Activity</h3>
        ${(st.topGenres || []).map(g => `<div class="bar-row"><span style="width:130px;font-size:0.84rem;">${esc(g.genre)}</span><div class="bar-track"><div class="bar-fill" style="width:${(g.plays / maxGenre) * 100}%"></div></div><span>${g.plays}</span></div>`).join('')}
        ${(st.monthlyActivity || []).map(m => `<div style="font-size:0.82rem;color:var(--text-muted);margin-top:6px;">${esc(m.month)}: ${m.plays} plays (${Math.round(m.seconds / 60)}m)</div>`).join('')}
      </div>
    </div>
    <div class="section-head"><h3>Recently Played Tracks</h3></div>
    <div class="grid-cards" id="tlRecent"></div>
  `;
  (st.recentTracks || []).forEach((s, i) => container.querySelector('#tlRecent').appendChild(createSongCard(s, st.recentTracks, i, handlers)));
}

export async function renderLifeSound(container) {
  const activities = ['Travelling', 'Walking', 'Reading', 'Cooking', 'Cleaning', 'Relaxing', 'Exercising', 'Getting ready'];
  let active = 'Walking';
  container.innerHTML = `
    <div class="hero-banner">
      <div class="hero-eyebrow">⚡ LIFESOUND · ACTIVITY SOUNDTRACKS</div>
      <h1 class="hero-title">Soundtracks Tuned to What You're Doing</h1>
      <p class="hero-subtitle">Pick your current activity for instant matching previews.</p>
    </div>
    <div class="pill-tabs" id="lsTabs"></div>
    <div class="grid-cards" id="lsGrid"></div>
  `;
  const loadAct = async (act) => {
    active = act;
    container.querySelectorAll('#lsTabs .pill-tab').forEach(b => b.classList.toggle('active', b.dataset.act === act));
    const res = await api(`/api/lifesound?activity=${encodeURIComponent(act)}`);
    const grid = container.querySelector('#lsGrid');
    grid.innerHTML = '';
    const handlers = buildCardHandlers();
    (res.songs || []).forEach((s, i) => grid.appendChild(createSongCard(s, res.songs, i, handlers)));
  };
  const tabs = container.querySelector('#lsTabs');
  activities.forEach(a => {
    const b = document.createElement('button');
    b.className = 'pill-tab' + (a === active ? ' active' : '');
    b.dataset.act = a;
    b.textContent = a;
    b.onclick = () => loadAct(a);
    tabs.appendChild(b);
  });
  await loadAct(active);
}
