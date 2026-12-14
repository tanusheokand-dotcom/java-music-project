export const state = {
  token: localStorage.getItem('sonora_token') || '',
  user: null,
  favourites: [],
  playlists: [],
  activeRoute: 'home',
  searchQuery: '',
  homeCache: null,
  soundMix: {
    rain: 0, ocean: 0, forest: 0, birds: 0, thunder: 0,
    library: 0, space: 0, fireplace: 0, nature: 0
  }
};

export function setAuth(token, user) {
  state.token = token || '';
  state.user = user || null;
  if (token) localStorage.setItem('sonora_token', token);
  else localStorage.removeItem('sonora_token');
}

export function toast(message, isError = false) {
  const stack = document.getElementById('toastStack');
  if (!stack) return;
  const el = document.createElement('div');
  el.className = 'toast' + (isError ? ' error' : '');
  el.textContent = message;
  stack.appendChild(el);
  setTimeout(() => el.remove(), 3500);
}

export async function api(path, options = {}) {
  const headers = { 'Content-Type': 'application/json', ...(options.headers || {}) };
  if (state.token) headers['Authorization'] = `Bearer ${state.token}`;
  const res = await fetch(path, { ...options, headers });
  const data = await res.json().catch(() => ({ ok: false, error: 'Invalid server response' }));
  if (!res.ok || data.ok === false) {
    throw new Error(data.error || `Request failed (${res.status})`);
  }
  return data;
}

export function openModal(html) {
  const backdrop = document.getElementById('modalBackdrop');
  const card = document.getElementById('modalCard');
  card.innerHTML = html;
  backdrop.classList.remove('hidden');
}

export function closeModal() {
  document.getElementById('modalBackdrop').classList.add('hidden');
}

export function esc(str) {
  return String(str ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

export function formatMs(ms) {
  if (!ms || ms <= 0) return '0:30';
  const totalSec = Math.round(ms / 1000);
  const m = Math.floor(totalSec / 60);
  const s = totalSec % 60;
  return `${m}:${String(s).padStart(2, '0')}`;
}

export function isFavourited(track) {
  return state.favourites.some(f => f.externalTrackId === track.externalTrackId || (track.id && f.id === track.id));
}

export function createSongCard(song, queue = [], index = 0, handlers = {}) {
  const card = document.createElement('div');
  card.className = 'glass-card song-card';
  const hasPrev = Boolean(song.previewUrl);
  const favActive = isFavourited(song);

  card.innerHTML = `
    <div class="art-wrap">
      <img src="${esc(song.artworkUrl || 'https://placehold.co/400x400/1b0f36/a78bfa?text=SONORA')}" alt="${esc(song.title)}" loading="lazy" />
      <div class="play-overlay">
        <span class="tag-pill ${hasPrev ? 'cyan' : 'warn'}">${hasPrev ? '30s Preview' : 'No Preview'}</span>
        <button class="play-fab" ${hasPrev ? '' : 'disabled'} title="${hasPrev ? 'Play 30s preview' : 'Preview unavailable'}">▶</button>
      </div>
    </div>
    <div class="song-title" title="${esc(song.title)}">${esc(song.title)}</div>
    <div class="song-artist" title="${esc(song.artistName)}">${esc(song.artistName)}</div>
    <div class="song-footer">
      <span class="tag-pill">${esc(song.genre || 'Music')} · ${formatMs(song.durationMs)}</span>
      <div style="display:flex;gap:2px;">
        <button class="icon-btn card-fav ${favActive ? 'active' : ''}" title="Favourite">${favActive ? '♥' : '♡'}</button>
        <button class="icon-btn card-pl" title="Add to Playlist">＋</button>
      </div>
    </div>
  `;

  const playBtn = card.querySelector('.play-fab');
  if (hasPrev) {
    playBtn.addEventListener('click', (e) => {
      e.stopPropagation();
      handlers.onPlay?.(song, queue, index);
    });
    card.addEventListener('click', () => handlers.onPlay?.(song, queue, index));
  } else {
    card.addEventListener('click', () => toast('Audio preview is unavailable for this track from iTunes.', true));
  }

  card.querySelector('.card-fav').addEventListener('click', (e) => {
    e.stopPropagation();
    handlers.onFavourite?.(song);
  });

  card.querySelector('.card-pl').addEventListener('click', (e) => {
    e.stopPropagation();
    handlers.onAddToPlaylist?.(song);
  });

  return card;
}
