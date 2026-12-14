import { api, state, toast, esc, createSongCard, openModal, closeModal, setAuth } from '../api.js';
import { player } from '../player.js';

export function buildCardHandlers(onRefresh) {
  return {
    onPlay: (song, queue, idx) => player.playTrack(song, queue, idx),
    onFavourite: async (song) => {
      if (!state.token) { openAuthModal('login'); return toast('Sign in to save favourite tracks.'); }
      try {
        const existing = state.favourites.find(f => f.externalTrackId === song.externalTrackId || (song.id && f.id === song.id));
        if (existing) {
          const res = await api(`/api/library/favourites/${existing.id}`, { method: 'DELETE' });
          state.favourites = res.songs || [];
          toast(`Removed "${song.title}" from favourites.`);
        } else {
          const res = await api('/api/library/favourites', { method: 'POST', body: JSON.stringify(song) });
          state.favourites = res.songs || [];
          toast(`Saved "${song.title}" to favourites ♥`);
        }
        onRefresh?.();
      } catch (e) { toast(e.message, true); }
    },
    onAddToPlaylist: (song) => {
      if (!state.token) { openAuthModal('login'); return toast('Sign in to manage playlists.'); }
      openPlaylistPicker(song, onRefresh);
    }
  };
}

export function openPlaylistPicker(song, onDone) {
  const options = state.playlists.map(p => `<option value="${p.id}">${esc(p.name)} (${p.songCount} songs)</option>`).join('');
  openModal(`
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px;">
      <h3 style="margin:0;">Add to Playlist</h3>
      <button class="icon-btn" id="mClose">✕</button>
    </div>
    <p style="color:var(--text-muted);font-size:0.86rem;margin-top:0;">${esc(song.title)} — ${esc(song.artistName)}</p>
    ${state.playlists.length ? `
      <div class="form-stack" style="margin-bottom:16px;">
        <select class="input-field" id="pickPlSelect">${options}</select>
        <button class="btn-primary" id="pickPlBtn">Add to Selected Playlist</button>
      </div>
    ` : ''}
    <div style="border-top:1px solid rgba(255,255,255,0.08);padding-top:14px;">
      <div style="font-size:0.82rem;color:var(--text-muted);margin-bottom:8px;">Or create a new playlist with this song:</div>
      <div class="form-row">
        <input class="input-field" id="newPlName" placeholder="Playlist name..." style="flex:1;" />
        <button class="btn-secondary" id="newPlBtn">Create & Add</button>
      </div>
    </div>
  `);
  document.getElementById('mClose').onclick = closeModal;
  document.getElementById('pickPlBtn')?.addEventListener('click', async () => {
    try {
      const pid = document.getElementById('pickPlSelect').value;
      await api(`/api/playlists/${pid}/songs`, { method: 'POST', body: JSON.stringify(song) });
      const pls = await api('/api/playlists');
      state.playlists = pls.playlists || [];
      toast('Song added to playlist.');
      closeModal();
      onDone?.();
    } catch (e) { toast(e.message, true); }
  });
  document.getElementById('newPlBtn').addEventListener('click', async () => {
    try {
      const name = document.getElementById('newPlName').value.trim();
      if (!name) return toast('Enter a playlist name.', true);
      await api('/api/playlists', { method: 'POST', body: JSON.stringify({ name, category: 'Personal', songs: [song] }) });
      const pls = await api('/api/playlists');
      state.playlists = pls.playlists || [];
      toast(`Created "${name}" with "${song.title}".`);
      closeModal();
      onDone?.();
    } catch (e) { toast(e.message, true); }
  });
}

export function openAuthModal(defaultTab = 'login', onSuccess) {
  let mode = defaultTab;
  const render = () => {
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px;">
        <h3 style="margin:0;">${mode === 'login' ? 'Welcome back to SONORA' : 'Create your SONORA Account'}</h3>
        <button class="icon-btn" id="authClose">✕</button>
      </div>
      <div class="pill-tabs">
        <button class="pill-tab ${mode === 'login' ? 'active' : ''}" id="tabLogin">Sign In</button>
        <button class="pill-tab ${mode === 'register' ? 'active' : ''}" id="tabRegister">Register</button>
      </div>
      <form id="authForm" class="form-stack">
        ${mode === 'register' ? `
          <input class="input-field" name="username" placeholder="Username (e.g. aria_beats)" required />
          <input class="input-field" name="displayName" placeholder="Display Name (e.g. Aria)" required />
          <input class="input-field" name="email" type="email" placeholder="Email address" required />
        ` : `
          <input class="input-field" name="identifier" placeholder="Username or email" required />
        `}
        <input class="input-field" name="password" type="password" placeholder="Password (min 6 chars)" minlength="6" required />
        <button class="btn-primary" type="submit">${mode === 'login' ? 'Sign In' : 'Create Account'}</button>
      </form>
    `);
    document.getElementById('authClose').onclick = closeModal;
    document.getElementById('tabLogin').onclick = () => { mode = 'login'; render(); };
    document.getElementById('tabRegister').onclick = () => { mode = 'register'; render(); };
    document.getElementById('authForm').onsubmit = async (e) => {
      e.preventDefault();
      const fd = Object.fromEntries(new FormData(e.target).entries());
      try {
        const res = await api(mode === 'login' ? '/api/auth/login' : '/api/auth/register', {
          method: 'POST',
          body: JSON.stringify(fd)
        });
        setAuth(res.token, res.user);
        closeModal();
        toast(`Welcome, ${res.user.displayName}!`);
        await onSuccess?.();
      } catch (err) {
        toast(err.message, true);
      }
    };
  };
  render();
}

export async function renderHome(container, navigate, refreshAuth) {
  container.innerHTML = `<div class="hero-banner"><div class="skeleton" style="height:130px;"></div></div><div class="grid-cards">${'<div class="skeleton"></div>'.repeat(6)}</div>`;
  try {
    const data = await api('/api/home');
    const handlers = buildCardHandlers(() => renderHome(container, navigate, refreshAuth));
    const userName = state.user ? state.user.displayName : 'Explorer';

    container.innerHTML = `
      <section class="hero-banner">
        <div class="hero-eyebrow">✦ SONORA ECOSYSTEM · REAL 30s PREVIEWS</div>
        <h1 class="hero-title">Good evening, ${esc(userName)}.<br/>Music That Understands You.</h1>
        <p class="hero-subtitle">Stream real previews, turn formulas into rhythm with LearnBeats, master languages, mix custom ambient SoundWorlds, and preserve musical memories.</p>
        <div class="form-row">
          <button class="btn-primary" id="heroMoodBtn">◈ Explore MoodSync</button>
          <button class="btn-secondary" id="heroLearnBtn">♫ Open LearnBeats</button>
          <button class="btn-secondary" id="heroWheelBtn">☸ What Should I Listen To?</button>
        </div>
      </section>

      <div class="grid-wide" style="margin-bottom:26px;">
        <div class="glass-card" style="cursor:pointer;" data-go="studybeat">
          <span class="tag-pill cyan">Productivity</span>
          <h3 style="margin:10px 0 4px;">StudyBeat & Deep Focus</h3>
          <p style="margin:0;color:var(--text-muted);font-size:0.86rem;">Pomodoro timer, procedural ambient layers, and real session analytics.</p>
        </div>
        <div class="glass-card" style="cursor:pointer;" data-go="quiztune">
          <span class="tag-pill">Games</span>
          <h3 style="margin:10px 0 4px;">QuizTune & MysteryTrack</h3>
          <p style="margin:0;color:var(--text-muted);font-size:0.86rem;">Guess real song previews, complete science formulas, and climb leaderboards.</p>
        </div>
        <div class="glass-card" style="cursor:pointer;" data-go="soundworld">
          <span class="tag-pill green">Creative Audio</span>
          <h3 style="margin:10px 0 4px;">SoundWorld & SoundCanvas</h3>
          <p style="margin:0;color:var(--text-muted);font-size:0.86rem;">Mix rain, fireplace, space & ocean in real time with reactive visuals.</p>
        </div>
      </div>

      ${data.recentlyPlayed?.length ? `
        <div class="section-head"><h2>Recently Played</h2><button class="btn-chip subtle" data-go="timeline">View Timeline →</button></div>
        <div class="grid-cards" id="homeRecent"></div>
      ` : ''}

      <div class="section-head"><h2>Featured Soundtracks</h2><button class="btn-chip subtle" data-go="search">Explore More →</button></div>
      <div class="grid-cards" id="homeFeatured"></div>

      <div class="section-head"><h2>Trending Now</h2></div>
      <div class="grid-cards" id="homeTrending"></div>

      <div class="section-head"><h2>MoodSync Collections</h2><button class="btn-chip subtle" data-go="moodsync">All 9 Moods →</button></div>
      <div class="grid-cards" id="homeMoods"></div>

      <div class="section-head"><h2>LearnBeats Spotlight</h2><button class="btn-chip subtle" data-go="learnbeats">All 10 Subjects →</button></div>
      <div class="grid-wide" id="homeLearn"></div>

      <div class="section-head"><h2>Popular Albums</h2></div>
      <div class="grid-cards" id="homeAlbums"></div>

      <div class="section-head"><h2>Recommended Artists</h2></div>
      <div class="grid-cards" id="homeArtists"></div>
    `;

    container.querySelector('#heroMoodBtn').onclick = () => navigate('moodsync');
    container.querySelector('#heroLearnBtn').onclick = () => navigate('learnbeats');
    container.querySelector('#heroWheelBtn').onclick = () => navigate('wheel');
    container.querySelectorAll('[data-go]').forEach(el => el.addEventListener('click', () => navigate(el.dataset.go)));

    const fillSongs = (elId, songs) => {
      const el = container.querySelector(elId);
      if (!el) return;
      songs.forEach((s, i) => el.appendChild(createSongCard(s, songs, i, handlers)));
    };
    if (data.recentlyPlayed?.length) fillSongs('#homeRecent', data.recentlyPlayed.slice(0, 6));
    fillSongs('#homeFeatured', data.featured || []);
    fillSongs('#homeTrending', data.trending || []);

    const moodsEl = container.querySelector('#homeMoods');
    (data.moods || []).slice(0, 6).forEach(m => {
      const mc = document.createElement('div');
      mc.className = 'mood-card glass-card';
      mc.style.borderColor = m.accent;
      mc.style.background = `linear-gradient(145deg, ${m.accent}28, rgba(16,14,32,0.88))`;
      mc.innerHTML = `<div style="font-weight:700;font-size:1.05rem;">${esc(m.name)}</div><div style="font-size:0.8rem;color:var(--text-muted);margin-top:4px;">${esc(m.playlistTitle)}</div>`;
      mc.onclick = () => navigate('moodsync', { mood: m.name });
      moodsEl.appendChild(mc);
    });

    const learnEl = container.querySelector('#homeLearn');
    (data.learnSpotlight || []).forEach(l => {
      const lc = document.createElement('div');
      lc.className = 'glass-card';
      lc.style.cursor = 'pointer';
      lc.innerHTML = `<span class="tag-pill cyan">${esc(l.subject)}</span><h4 style="margin:8px 0 4px;">${esc(l.title)}</h4><p style="margin:0;color:var(--text-muted);font-size:0.82rem;">${esc(l.lyrics)}</p>`;
      lc.onclick = () => navigate('learnbeats', { subject: l.subject });
      learnEl.appendChild(lc);
    });

    const albumsEl = container.querySelector('#homeAlbums');
    (data.popularAlbums || []).forEach(a => {
      const ac = document.createElement('div');
      ac.className = 'glass-card song-card';
      ac.innerHTML = `
        <div class="art-wrap"><img src="${esc(a.artworkUrl)}" alt="${esc(a.collectionName)}" loading="lazy"/></div>
        <div class="song-title">${esc(a.collectionName)}</div>
        <div class="song-artist">${esc(a.artistName)}</div>
        <span class="tag-pill">${esc(a.primaryGenreName || 'Album')}</span>
      `;
      ac.onclick = () => navigate('search', { q: a.collectionName + ' ' + a.artistName });
      albumsEl.appendChild(ac);
    });

    const artistsEl = container.querySelector('#homeArtists');
    (data.recommendedArtists || []).forEach(ar => {
      const card = document.createElement('div');
      card.className = 'glass-card';
      card.style.cursor = 'pointer';
      card.innerHTML = `<div style="font-weight:700;">${esc(ar.artistName)}</div><div style="font-size:0.8rem;color:var(--text-muted);margin-top:4px;">${esc(ar.primaryGenreName || 'Artist')}</div><div style="margin-top:10px;"><span class="tag-pill cyan">Explore Tracks →</span></div>`;
      card.onclick = () => navigate('search', { q: ar.artistName });
      artistsEl.appendChild(card);
    });
  } catch (e) {
    container.innerHTML = `<div class="glass-card"><h3>Unable to load Home Dashboard</h3><p style="color:var(--text-muted);">${esc(e.message)}</p></div>`;
  }
}

export async function renderSearch(container, params = {}) {
  const initialQ = params.q || state.searchQuery || 'Coldplay';
  state.searchQuery = initialQ;
  container.innerHTML = `
    <div class="section-head"><h2>Search Music, Artists & Albums</h2><span class="tag-pill cyan">Apple iTunes Search API</span></div>
    <form id="searchPageForm" class="form-row" style="margin-bottom:20px;">
      <input class="input-field" id="searchPageInput" value="${esc(initialQ)}" placeholder="Search any song, artist, or album..." style="flex:1;min-width:240px;" />
      <button class="btn-primary" type="submit">Search</button>
    </form>
    <div id="searchResultsArea"><div class="grid-cards">${'<div class="skeleton"></div>'.repeat(6)}</div></div>
  `;

  const runSearch = async (q) => {
    const area = container.querySelector('#searchResultsArea');
    area.innerHTML = `<div class="grid-cards">${'<div class="skeleton"></div>'.repeat(6)}</div>`;
    try {
      const data = await api(`/api/music/search?q=${encodeURIComponent(q)}&type=all`);
      const handlers = buildCardHandlers(() => runSearch(q));
      area.innerHTML = `
        <div class="section-head"><h3>Songs (${(data.songs || []).length})</h3></div>
        <div class="grid-cards" id="resSongs"></div>
        <div class="section-head"><h3>Artists (${(data.artists || []).length})</h3></div>
        <div class="grid-cards" id="resArtists"></div>
        <div class="section-head"><h3>Albums (${(data.albums || []).length})</h3></div>
        <div class="grid-cards" id="resAlbums"></div>
      `;
      const sEl = area.querySelector('#resSongs');
      if (!data.songs?.length) sEl.innerHTML = '<p style="color:var(--text-muted);">No songs found.</p>';
      (data.songs || []).forEach((s, i) => sEl.appendChild(createSongCard(s, data.songs, i, handlers)));

      const arEl = area.querySelector('#resArtists');
      (data.artists || []).forEach(a => {
        const d = document.createElement('div');
        d.className = 'glass-card';
        d.style.cursor = 'pointer';
        d.innerHTML = `<div style="font-weight:700;">${esc(a.artistName)}</div><div style="font-size:0.8rem;color:var(--text-muted);">${esc(a.primaryGenreName || 'Artist')}</div>`;
        d.onclick = () => { container.querySelector('#searchPageInput').value = a.artistName; runSearch(a.artistName); };
        arEl.appendChild(d);
      });

      const alEl = area.querySelector('#resAlbums');
      (data.albums || []).forEach(al => {
        const d = document.createElement('div');
        d.className = 'glass-card song-card';
        d.innerHTML = `<div class="art-wrap"><img src="${esc(al.artworkUrl)}" alt="${esc(al.collectionName)}"/></div><div class="song-title">${esc(al.collectionName)}</div><div class="song-artist">${esc(al.artistName)}</div>`;
        d.onclick = () => { container.querySelector('#searchPageInput').value = al.collectionName; runSearch(al.collectionName); };
        alEl.appendChild(d);
      });
    } catch (e) {
      area.innerHTML = `<div class="glass-card"><p style="color:var(--rose);">${esc(e.message)}</p></div>`;
    }
  };

  container.querySelector('#searchPageForm').onsubmit = (e) => {
    e.preventDefault();
    const q = container.querySelector('#searchPageInput').value.trim();
    if (q) { state.searchQuery = q; runSearch(q); }
  };
  await runSearch(initialQ);
}

export async function renderLibrary(container) {
  if (!state.token) {
    container.innerHTML = `<div class="glass-card"><h2>Your Library & Playlists</h2><p style="color:var(--text-muted);">Sign in to save favourite songs and build persistent MySQL playlists.</p><button class="btn-primary" id="libAuthBtn">Sign In / Register</button></div>`;
    container.querySelector('#libAuthBtn').onclick = () => openAuthModal('login', () => renderLibrary(container));
    return;
  }
  const [favRes, plRes] = await Promise.all([api('/api/library/favourites'), api('/api/playlists')]);
  state.favourites = favRes.songs || [];
  state.playlists = plRes.playlists || [];
  const handlers = buildCardHandlers(() => renderLibrary(container));

  container.innerHTML = `
    <div class="section-head">
      <h2>Library & Playlists</h2>
      <form id="createPlForm" class="form-row">
        <input class="input-field" id="plNameInput" placeholder="New playlist name..." required style="width:220px;" />
        <button class="btn-primary" type="submit">+ Create Playlist</button>
      </form>
    </div>

    <div class="section-head"><h3>Your Playlists (${state.playlists.length})</h3></div>
    <div class="grid-wide" id="plGrid"></div>

    <div class="section-head"><h3>Favourite Songs (${state.favourites.length})</h3></div>
    <div class="grid-cards" id="favGrid"></div>
  `;

  container.querySelector('#createPlForm').onsubmit = async (e) => {
    e.preventDefault();
    try {
      const name = container.querySelector('#plNameInput').value.trim();
      await api('/api/playlists', { method: 'POST', body: JSON.stringify({ name, category: 'Personal' }) });
      toast(`Playlist "${name}" created.`);
      renderLibrary(container);
    } catch (err) { toast(err.message, true); }
  };

  const plGrid = container.querySelector('#plGrid');
  if (!state.playlists.length) {
    plGrid.innerHTML = '<div class="glass-card" style="color:var(--text-muted);">No playlists yet. Create one above or click ＋ on any song card!</div>';
  }
  state.playlists.forEach(pl => {
    const card = document.createElement('div');
    card.className = 'glass-card';
    card.innerHTML = `
      <div style="display:flex;justify-content:space-between;align-items:start;gap:8px;">
        <div>
          <span class="tag-pill">${esc(pl.category)}</span>
          <h3 style="margin:8px 0 4px;">${esc(pl.name)}</h3>
          <div style="font-size:0.8rem;color:var(--text-muted);">${pl.songs?.length || 0} songs</div>
        </div>
        <div style="display:flex;gap:4px;">
          <button class="btn-chip subtle play-pl-btn">▶ Play</button>
          <button class="icon-btn del-pl-btn" title="Delete Playlist">🗑</button>
        </div>
      </div>
      <div class="pl-songs" style="margin-top:12px;display:flex;flex-direction:column;gap:6px;"></div>
    `;
    card.querySelector('.play-pl-btn').onclick = () => {
      const playable = (pl.songs || []).filter(s => s.previewUrl);
      if (!playable.length) return toast('No playable previews in this playlist yet.', true);
      player.playTrack(playable[0], playable, 0);
    };
    card.querySelector('.del-pl-btn').onclick = async () => {
      await api(`/api/playlists/${pl.id}`, { method: 'DELETE' });
      toast('Playlist deleted.');
      renderLibrary(container);
    };
    const list = card.querySelector('.pl-songs');
    (pl.songs || []).forEach((s, idx) => {
      const row = document.createElement('div');
      row.style.cssText = 'display:flex;align-items:center;justify-content:space-between;gap:8px;padding:6px 8px;background:rgba(255,255,255,0.03);border-radius:8px;';
      row.innerHTML = `
        <span style="font-size:0.83rem;cursor:pointer;flex:1;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">▶ ${esc(s.title)} — <span style="color:var(--text-muted);">${esc(s.artistName)}</span></span>
        <button class="icon-btn rm-song" title="Remove">✕</button>
      `;
      row.querySelector('span').onclick = () => player.playTrack(s, pl.songs, idx);
      row.querySelector('.rm-song').onclick = async () => {
        await api(`/api/playlists/${pl.id}/songs/${s.id}`, { method: 'DELETE' });
        toast('Removed song from playlist.');
        renderLibrary(container);
      };
      list.appendChild(row);
    });
    plGrid.appendChild(card);
  });

  const favGrid = container.querySelector('#favGrid');
  if (!state.favourites.length) {
    favGrid.innerHTML = '<div class="glass-card" style="color:var(--text-muted);">No favourite tracks yet. Tap ♡ on any song!</div>';
  }
  state.favourites.forEach((s, i) => favGrid.appendChild(createSongCard(s, state.favourites, i, handlers)));
}

export async function renderProfile(container, refreshAuth) {
  if (!state.token) {
    container.innerHTML = `<div class="glass-card"><h2>Your SONORA Profile</h2><p style="color:var(--text-muted);">Sign in to personalize your profile, favourite genres, and artists.</p><button class="btn-primary" id="profAuthBtn">Sign In / Register</button></div>`;
    container.querySelector('#profAuthBtn').onclick = () => openAuthModal('login', () => refreshAuth());
    return;
  }
  const u = state.user;
  container.innerHTML = `
    <div class="glass-card" style="max-width:680px;">
      <div style="display:flex;align-items:center;gap:16px;margin-bottom:20px;">
        <img src="${esc(u.avatarUrl)}" alt="avatar" style="width:74px;height:74px;border-radius:50%;border:2px solid var(--violet);background:#1b0f36;" />
        <div>
          <h2 style="margin:0;">${esc(u.displayName)}</h2>
          <div style="color:var(--text-muted);">@${esc(u.username)} · ${esc(u.email)}</div>
        </div>
      </div>
      <form id="profileForm" class="form-stack">
        <label>Display Name <input class="input-field" name="displayName" value="${esc(u.displayName)}" required /></label>
        <label>Bio <textarea class="input-field" name="bio" rows="2">${esc(u.bio)}</textarea></label>
        <label>Favourite Genres (comma-separated) <input class="input-field" name="favouriteGenres" value="${esc(u.favouriteGenres)}" /></label>
        <label>Favourite Artists (comma-separated) <input class="input-field" name="favouriteArtists" value="${esc(u.favouriteArtists)}" /></label>
        <label>Avatar URL <input class="input-field" name="avatarUrl" value="${esc(u.avatarUrl)}" /></label>
        <div class="form-row">
          <button class="btn-primary" type="submit">Save Profile</button>
          <button class="btn-secondary" type="button" id="logoutBtn">Sign Out</button>
        </div>
      </form>
    </div>
  `;
  container.querySelector('#profileForm').onsubmit = async (e) => {
    e.preventDefault();
    try {
      const body = Object.fromEntries(new FormData(e.target).entries());
      const res = await api('/api/profile', { method: 'PUT', body: JSON.stringify(body) });
      state.user = res.user;
      toast('Profile updated in MySQL!');
      refreshAuth();
    } catch (err) { toast(err.message, true); }
  };
  container.querySelector('#logoutBtn').onclick = async () => {
    await api('/api/auth/logout', { method: 'POST' }).catch(() => {});
    setAuth('', null);
    state.favourites = [];
    state.playlists = [];
    toast('Signed out.');
    refreshAuth();
  };
}
