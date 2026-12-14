import { api, state, setAuth, toast, esc, closeModal } from './api.js';
import { player } from './player.js';
import { renderHome, renderSearch, renderLibrary, renderProfile, openAuthModal, buildCardHandlers } from './views/coreViews.js';
import { renderMoodSync, renderLearnBeats, renderStudyBeat, renderLanguageBeat } from './views/learnStudyViews.js';
import { renderQuizTune, renderMysteryTrack, renderStoryTune, renderPassport, renderFriendship, renderBattle, renderPersonality, renderWheel } from './views/gamesSocialViews.js';
import { renderSoundWorld, renderSoundCanvas, renderSongDiary, renderFutureBeats, renderSmartPlaylist, renderTimeline, renderLifeSound } from './views/creativeVaultViews.js';

const viewContainer = document.getElementById('viewContainer');

async function syncUserData() {
  if (!state.token) {
    state.user = null;
    state.favourites = [];
    state.playlists = [];
    renderAuthHeader();
    return;
  }
  try {
    const me = await api('/api/auth/me');
    state.user = me.user;
    const [favs, pls] = await Promise.all([
      api('/api/library/favourites').catch(() => ({ songs: [] })),
      api('/api/playlists').catch(() => ({ playlists: [] }))
    ]);
    state.favourites = favs.songs || [];
    state.playlists = pls.playlists || [];
  } catch {
    setAuth('', null);
  }
  renderAuthHeader();
}

function renderAuthHeader() {
  const slot = document.getElementById('authHeaderSlot');
  if (state.user) {
    slot.innerHTML = `
      <button class="btn-secondary" id="hdrProfileBtn" style="display:flex;align-items:center;gap:8px;padding:6px 12px;">
        <img src="${esc(state.user.avatarUrl)}" alt="" style="width:24px;height:24px;border-radius:50%;" />
        <span>${esc(state.user.displayName)}</span>
      </button>
    `;
    slot.querySelector('#hdrProfileBtn').onclick = () => navigate('profile');
  } else {
    slot.innerHTML = `
      <button class="btn-secondary" id="hdrLoginBtn">Sign In</button>
      <button class="btn-primary" id="hdrRegBtn">Join SONORA</button>
    `;
    slot.querySelector('#hdrLoginBtn').onclick = () => openAuthModal('login', async () => { await syncUserData(); navigate(state.activeRoute); });
    slot.querySelector('#hdrRegBtn').onclick = () => openAuthModal('register', async () => { await syncUserData(); navigate(state.activeRoute); });
  }
}

export async function navigate(route, params = {}) {
  state.activeRoute = route;
  document.querySelectorAll('.nav-item').forEach(btn => {
    btn.classList.toggle('active', btn.dataset.route === route);
  });
  document.getElementById('sidebar').classList.remove('open');

  try {
    switch (route) {
      case 'home': await renderHome(viewContainer, navigate, refreshAll); break;
      case 'search': await renderSearch(viewContainer, params); break;
      case 'moodsync': await renderMoodSync(viewContainer, params); break;
      case 'learnbeats': await renderLearnBeats(viewContainer, params); break;
      case 'studybeat': await renderStudyBeat(viewContainer, false); break;
      case 'deepfocus': await renderStudyBeat(viewContainer, true); break;
      case 'languagebeat': await renderLanguageBeat(viewContainer); break;
      case 'quiztune': await renderQuizTune(viewContainer); break;
      case 'mysterytrack': await renderMysteryTrack(viewContainer); break;
      case 'storytune': await renderStoryTune(viewContainer); break;
      case 'passport': await renderPassport(viewContainer); break;
      case 'friendship': await renderFriendship(viewContainer); break;
      case 'battle': await renderBattle(viewContainer); break;
      case 'personality': await renderPersonality(viewContainer); break;
      case 'wheel': await renderWheel(viewContainer); break;
      case 'soundworld': await renderSoundWorld(viewContainer); break;
      case 'soundcanvas': renderSoundCanvas(viewContainer); break;
      case 'diary': await renderSongDiary(viewContainer); break;
      case 'futurebeats': await renderFutureBeats(viewContainer); break;
      case 'library': await renderLibrary(viewContainer); break;
      case 'smartplaylist': await renderSmartPlaylist(viewContainer); break;
      case 'timeline': await renderTimeline(viewContainer); break;
      case 'lifesound': await renderLifeSound(viewContainer); break;
      case 'profile': await renderProfile(viewContainer, refreshAll); break;
      default: await renderHome(viewContainer, navigate, refreshAll);
    }
  } catch (err) {
    viewContainer.innerHTML = `<div class="glass-card"><h3>Something went wrong</h3><p style="color:var(--rose);">${esc(err.message)}</p></div>`;
  }
}

async function refreshAll() {
  await syncUserData();
  await navigate(state.activeRoute);
}

function updatePlayerFavIcon(song) {
  const btn = document.getElementById('playerFavBtn');
  if (!song) { btn.textContent = '♡'; btn.classList.remove('active'); return; }
  const fav = state.favourites.some(f => f.externalTrackId === song.externalTrackId);
  btn.textContent = fav ? '♥' : '♡';
  btn.classList.toggle('active', fav);
}

async function bootstrap() {
  player.init((song) => updatePlayerFavIcon(song));
  player.renderQueue();

  document.getElementById('playerFavBtn').addEventListener('click', async () => {
    if (!player.currentSong) return toast('No track selected.');
    const handlers = buildCardHandlers(() => updatePlayerFavIcon(player.currentSong));
    await handlers.onFavourite(player.currentSong);
  });

  document.getElementById('btnOpenCanvas').addEventListener('click', () => navigate('soundcanvas'));

  document.querySelectorAll('[data-route]').forEach(el => {
    el.addEventListener('click', () => navigate(el.dataset.route));
  });

  document.getElementById('globalSearchForm').addEventListener('submit', (e) => {
    e.preventDefault();
    const q = document.getElementById('globalSearchInput').value.trim();
    if (q) navigate('search', { q });
  });

  document.getElementById('mobileMenuBtn').addEventListener('click', () => {
    document.getElementById('sidebar').classList.toggle('open');
  });

  document.getElementById('modalBackdrop').addEventListener('click', (e) => {
    if (e.target.id === 'modalBackdrop') closeModal();
  });

  await syncUserData();
  await navigate('home');
}

bootstrap();
