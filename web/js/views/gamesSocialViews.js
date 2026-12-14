import { api, state, toast, esc, createSongCard } from '../api.js';
import { buildCardHandlers, openAuthModal } from './coreViews.js';
import { ambientEngine } from '../audioEngine.js';
import { player } from '../player.js';

export async function renderQuizTune(container) {
  let category = 'all';
  let difficulty = 'all';

  container.innerHTML = `
    <div class="hero-banner">
      <div class="hero-eyebrow">◆ QUIZTUNE · EDUCATIONAL MUSIC GAMES</div>
      <h1 class="hero-title">QuizTune Challenge Arena</h1>
      <p class="hero-subtitle">Complete formulas, guess missing lyrics, identify singers & genres, and climb the live MySQL leaderboard.</p>
    </div>
    <div class="glass-card" style="margin-bottom:20px;">
      <div class="form-row">
        <select class="input-field" id="qtCat" style="width:210px;">
          <option value="all">All Categories</option>
          <option value="missing_word">Guess Missing Word</option>
          <option value="formula">Complete the Formula</option>
          <option value="singer">Identify Singer</option>
          <option value="genre">Identify Genre</option>
          <option value="gk">Music General Knowledge</option>
        </select>
        <select class="input-field" id="qtDiff" style="width:170px;">
          <option value="all">All Difficulties</option>
          <option value="easy">Easy</option>
          <option value="medium">Medium</option>
          <option value="hard">Hard</option>
        </select>
        <button class="btn-primary" id="qtStartBtn">Start Quiz Round</button>
        <button class="btn-secondary" id="qtDailyBtn">★ Daily Challenge</button>
      </div>
    </div>
    <div class="grid-2">
      <div class="glass-card" id="qtPlayArea"></div>
      <div class="glass-card" id="qtBoardArea"></div>
    </div>
  `;

  const loadQuiz = async (daily = false) => {
    category = container.querySelector('#qtCat').value;
    difficulty = container.querySelector('#qtDiff').value;
    const data = await api(`/api/quiz/questions?category=${category}&difficulty=${difficulty}`);
    const qs = data.questions || [];
    renderBoard(data.leaderboard || []);
    let idx = 0;
    let score = 0;

    const showQ = () => {
      const area = container.querySelector('#qtPlayArea');
      if (idx >= qs.length) {
        area.innerHTML = `
          <h3>Round Complete!</h3>
          <div class="stat-value" style="margin:10px 0;">${score} / ${qs.length}</div>
          <button class="btn-primary" id="qtRetry">Play Again</button>
        `;
        area.querySelector('#qtRetry').onclick = () => loadQuiz(false);
        if (state.token) {
          api('/api/games/score', {
            method: 'POST',
            body: JSON.stringify({ gameType: 'quiztune', difficulty, score: score * 20, totalQuestions: qs.length, daily })
          }).then(res => renderBoard(res.leaderboard || [])).catch(() => {});
        } else {
          toast('Sign in to save your score to the leaderboard.');
        }
        return;
      }
      const q = qs[idx];
      area.innerHTML = `
        <div style="display:flex;justify-content:space-between;margin-bottom:10px;">
          <span class="tag-pill">${esc(q.category)} · ${esc(q.difficulty)}</span>
          <span class="tag-pill cyan">Question ${idx + 1} / ${qs.length} · Score: ${score}</span>
        </div>
        <h3 style="margin-top:0;">${esc(q.prompt)}</h3>
        <div class="form-stack">
          ${q.options.map((o, i) => `<button class="btn-secondary qt-opt" data-idx="${i}" style="text-align:left;">${esc(o)}</button>`).join('')}
        </div>
        <div id="qtFeedback" style="margin-top:12px;font-size:0.88rem;color:var(--text-muted);"></div>
      `;
      area.querySelectorAll('.qt-opt').forEach(btn => {
        btn.onclick = () => {
          const picked = Number(btn.dataset.idx);
          if (picked === q.answerIndex) {
            score++;
            toast('Correct! +20 pts');
          } else {
            toast(`Incorrect — ${q.options[q.answerIndex]}`, true);
          }
          idx++;
          showQ();
        };
      });
    };
    showQ();
  };

  const renderBoard = (rows) => {
    const el = container.querySelector('#qtBoardArea');
    el.innerHTML = `<h3 style="margin-top:0;">QuizTune Leaderboard</h3>` + (rows.length
      ? rows.map((r, i) => `<div style="display:flex;justify-content:space-between;padding:8px 0;border-bottom:1px solid rgba(255,255,255,0.06);"><span>#${i + 1} ${esc(r.displayName)}</span><strong>${r.bestScore} pts</strong></div>`).join('')
      : '<p style="color:var(--text-muted);">No scores recorded yet — be the first!</p>');
  };

  container.querySelector('#qtStartBtn').onclick = () => loadQuiz(false);
  container.querySelector('#qtDailyBtn').onclick = () => loadQuiz(true);
  await loadQuiz(false);
}

export async function renderMysteryTrack(container) {
  container.innerHTML = `
    <div class="hero-banner">
      <div class="hero-eyebrow">? MYSTERYTRACK · AUDIO PREVIEW CHALLENGE</div>
      <h1 class="hero-title">Guess the Song & Artist From Live 30s Previews</h1>
      <p class="hero-subtitle">Listen closely to real iTunes audio previews without seeing the title first.</p>
    </div>
    <div class="glass-card" style="margin-bottom:20px;">
      <div class="form-row">
        <select class="input-field" id="mtDiff" style="width:180px;">
          <option value="easy">Easy</option>
          <option value="medium" selected>Medium</option>
          <option value="hard">Hard</option>
        </select>
        <button class="btn-primary" id="mtStartBtn">Launch 5-Round Challenge</button>
      </div>
    </div>
    <div class="grid-2">
      <div class="glass-card" id="mtStage"></div>
      <div class="glass-card" id="mtBoard"></div>
    </div>
  `;

  let previewAudio = new Audio();
  const startGame = async () => {
    previewAudio.pause();
    const diff = container.querySelector('#mtDiff').value;
    const data = await api(`/api/mystery/challenge?difficulty=${diff}`);
    const rounds = data.rounds || [];
    const board = container.querySelector('#mtBoard');
    const renderBoard = (rows) => {
      board.innerHTML = `<h3 style="margin-top:0;">MysteryTrack Leaderboard</h3>` + (rows.length
        ? rows.map((r, i) => `<div style="display:flex;justify-content:space-between;padding:8px 0;border-bottom:1px solid rgba(255,255,255,0.06);"><span>#${i + 1} ${esc(r.displayName)}</span><strong>${r.bestScore} pts</strong></div>`).join('')
        : '<p style="color:var(--text-muted);">Play a round to set the first high score!</p>');
    };
    renderBoard(data.leaderboard || []);

    let idx = 0;
    let score = 0;
    const renderRound = () => {
      const stage = container.querySelector('#mtStage');
      if (idx >= rounds.length) {
        previewAudio.pause();
        stage.innerHTML = `<h3>Challenge Complete!</h3><div class="stat-value" style="margin:10px 0;">${score} pts</div><button class="btn-primary" id="mtAgain">New Challenge</button>`;
        stage.querySelector('#mtAgain').onclick = startGame;
        if (state.token) {
          api('/api/games/score', { method: 'POST', body: JSON.stringify({ gameType: 'mysterytrack', difficulty: diff, score, totalQuestions: rounds.length }) })
            .then(r => renderBoard(r.leaderboard || [])).catch(() => {});
        }
        return;
      }
      const r = rounds[idx];
      previewAudio.src = r.previewUrl;
      stage.innerHTML = `
        <div style="display:flex;justify-content:space-between;margin-bottom:12px;">
          <span class="tag-pill cyan">Round ${r.round} / ${rounds.length}</span>
          <span class="tag-pill">Score: ${score}</span>
        </div>
        <div class="form-row" style="margin-bottom:14px;">
          <button class="btn-primary" id="mtPlay">▶ Play 30s Mystery Clip</button>
          <button class="btn-secondary" id="mtStop">⏹ Stop</button>
          <span class="tag-pill">${esc(r.correctGenre)} · ${esc(r.country)}</span>
        </div>
        <div style="margin-bottom:12px;">
          <label style="font-size:0.84rem;color:var(--text-muted);">1. Guess Song Title</label>
          <select class="input-field" id="mtPickTitle">${r.titleOptions.map(t => `<option value="${esc(t)}">${esc(t)}</option>`).join('')}</select>
        </div>
        <div style="margin-bottom:14px;">
          <label style="font-size:0.84rem;color:var(--text-muted);">2. Guess Artist / Singer</label>
          <select class="input-field" id="mtPickArtist">${r.artistOptions.map(a => `<option value="${esc(a)}">${esc(a)}</option>`).join('')}</select>
        </div>
        <button class="btn-primary" id="mtSubmit">Submit Guess</button>
      `;
      stage.querySelector('#mtPlay').onclick = () => previewAudio.play().catch(() => {});
      stage.querySelector('#mtStop').onclick = () => { previewAudio.pause(); previewAudio.currentTime = 0; };
      stage.querySelector('#mtSubmit').onclick = () => {
        const t = stage.querySelector('#mtPickTitle').value;
        const a = stage.querySelector('#mtPickArtist').value;
        let pts = 0;
        if (t === r.correctTitle) pts += 15;
        if (a === r.correctArtist) pts += 15;
        score += pts;
        toast(pts > 0 ? `+${pts} pts! It was "${r.correctTitle}" by ${r.correctArtist}.` : `Missed! Answer: "${r.correctTitle}" by ${r.correctArtist}.`, pts === 0);
        idx++;
        renderRound();
      };
    };
    renderRound();
  };

  container.querySelector('#mtStartBtn').onclick = startGame;
  await startGame();
}

export async function renderStoryTune(container) {
  const data = await api('/api/stories');
  const stories = data.stories || [];
  let favKeys = new Set(data.favouriteKeys || []);

  container.innerHTML = `
    <div class="hero-banner">
      <div class="hero-eyebrow">✵ STORYTUNE · IMMERSIVE MUSIC STORYTELLING</div>
      <h1 class="hero-title">Choose a Story World</h1>
      <p class="hero-subtitle">Each theme pairs narrative chapters with layered Web Audio soundscapes and curated music previews.</p>
    </div>
    <div class="grid-wide" id="storyCards" style="margin-bottom:24px;"></div>
    <div id="storyStage"></div>
  `;

  const grid = container.querySelector('#storyCards');
  stories.forEach(st => {
    const card = document.createElement('div');
    card.className = 'glass-card';
    const isFav = favKeys.has(st.storyKey);
    card.innerHTML = `
      <div style="display:flex;justify-content:space-between;align-items:center;">
        <span class="tag-pill cyan">${esc(st.theme)}</span>
        <button class="icon-btn fav-st ${isFav ? 'active' : ''}">${isFav ? '♥' : '♡'}</button>
      </div>
      <h3 style="margin:10px 0 6px;">${esc(st.title)}</h3>
      <p style="color:var(--text-muted);font-size:0.86rem;">${esc(st.narration)}</p>
      <div class="form-row" style="margin-top:12px;">
        <button class="btn-primary launch-st">▶ Launch Experience</button>
      </div>
    `;
    card.querySelector('.fav-st').onclick = async (e) => {
      e.stopPropagation();
      if (!state.token) { openAuthModal('login'); return toast('Sign in to save favourite stories.'); }
      const res = await api('/api/stories/favourite', { method: 'POST', body: JSON.stringify({ storyKey: st.storyKey, storyTitle: st.title, theme: st.theme }) });
      favKeys = new Set(res.favouriteKeys || []);
      renderStoryTune(container);
    };
    card.querySelector('.launch-st').onclick = async () => {
      ambientEngine.stopAll();
      (st.ambientLayers || []).forEach(layer => ambientEngine.setChannelVolume(layer, 0.55));
      const music = await api(`/api/music/search?q=${encodeURIComponent(st.searchTerm)}&type=songs`);
      const tracks = (music.songs || []).filter(s => s.previewUrl);
      if (tracks.length) player.playTrack(tracks[0], tracks, 0);
      const stage = container.querySelector('#storyStage');
      stage.innerHTML = `
        <div class="glass-card" style="border-color:var(--violet);">
          <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;">
            <div>
              <span class="tag-pill">Active Story Experience</span>
              <h2 style="margin:6px 0;">${esc(st.title)}</h2>
              <p style="color:var(--text-muted);">${esc(st.narration)}</p>
              <div style="font-size:0.82rem;color:var(--cyan);">Active Ambient Layers: ${(st.ambientLayers || []).join(', ')}</div>
            </div>
            <button class="btn-secondary" id="stopStoryAmb">Stop Ambient Soundscape</button>
          </div>
          <div class="grid-cards" id="storyTracks" style="margin-top:16px;"></div>
        </div>
      `;
      stage.querySelector('#stopStoryAmb').onclick = () => { ambientEngine.stopAll(); toast('Story soundscape stopped.'); };
      const handlers = buildCardHandlers();
      tracks.slice(0, 6).forEach((s, i) => stage.querySelector('#storyTracks').appendChild(createSongCard(s, tracks, i, handlers)));
    };
    grid.appendChild(card);
  });
}

export async function renderPassport(container) {
  const data = await api('/api/passport/countries');
  const countries = data.countries || [];
  let stamps = data.stamps || [];

  const renderPassportUI = () => {
    const stampMap = new Map(stamps.map(s => [s.countryCode, s]));
    container.innerHTML = `
      <div class="hero-banner">
        <div class="hero-eyebrow">◎ MUSIC PASSPORT · GLOBAL DISCOVERY</div>
        <h1 class="hero-title">Digital World Music Passport</h1>
        <p class="hero-subtitle">Explore global regions, discover regional artists and cultural genres, and unlock explorer badges.</p>
        <div style="margin-top:10px;"><span class="tag-pill green">${stamps.length} / ${countries.length} Countries Unlocked</span></div>
      </div>
      <div class="grid-wide" id="passportCountries" style="margin-bottom:24px;"></div>
      <div id="passportDetail"></div>
    `;
    const grid = container.querySelector('#passportCountries');
    countries.forEach(c => {
      const st = stampMap.get(c.code);
      const card = document.createElement('div');
      card.className = 'glass-card';
      card.style.cursor = 'pointer';
      card.innerHTML = `
        <div style="display:flex;justify-content:space-between;align-items:center;">
          <span class="tag-pill cyan">${esc(c.code)}</span>
          <span class="tag-pill ${st ? 'green' : ''}">${st ? `★ ${esc(st.badge)}` : 'Unexplored'}</span>
        </div>
        <h3 style="margin:10px 0 4px;">${esc(c.name)}</h3>
        <div style="font-size:0.82rem;color:var(--text-muted);">${esc(c.genres)}</div>
      `;
      card.onclick = async () => {
        const res = await api(`/api/passport/explore/${encodeURIComponent(c.code)}`);
        stamps = res.stamps || stamps;
        const det = container.querySelector('#passportDetail');
        const handlers = buildCardHandlers();
        det.innerHTML = `
          <div class="section-head"><h2>Exploring ${esc(res.country.name)}</h2><span class="tag-pill green">${esc(res.country.genres)}</span></div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;margin-bottom:14px;">${(res.artists || []).map(a => `<span class="tag-pill">${esc(a)}</span>`).join('')}</div>
          <div class="grid-cards" id="passSongs"></div>
        `;
        (res.songs || []).forEach((s, i) => det.querySelector('#passSongs').appendChild(createSongCard(s, res.songs, i, handlers)));
      };
      grid.appendChild(card);
    });
  };
  renderPassportUI();
}

export async function renderFriendship(container) {
  if (!state.token) {
    container.innerHTML = `<div class="glass-card"><h2>∞ Friendship Frequency</h2><p style="color:var(--text-muted);">Sign in to connect with friends, compare music taste, and generate blended playlists.</p><button class="btn-primary" id="frAuth">Sign In</button></div>`;
    container.querySelector('#frAuth').onclick = () => openAuthModal('login', () => renderFriendship(container));
    return;
  }
  const data = await api('/api/friends/discover');
  container.innerHTML = `
    <div class="hero-banner">
      <div class="hero-eyebrow">∞ FRIENDSHIP FREQUENCY · SOCIAL COMPATIBILITY</div>
      <h1 class="hero-title">Compare Music Taste & Blend Playlists</h1>
      <p class="hero-subtitle">Select any registered SONORA user to compute compatibility across favourite songs, artists, and genres.</p>
    </div>
    <div class="grid-2" style="margin-bottom:24px;">
      <div class="glass-card">
        <h3 style="margin-top:0;">Discover Listeners</h3>
        <div class="form-stack" id="frCandidates"></div>
      </div>
      <div class="glass-card">
        <h3 style="margin-top:0;">Saved Connections</h3>
        <div class="form-stack" id="frSaved"></div>
      </div>
    </div>
    <div id="frReportArea"></div>
  `;

  const compare = async (friendId) => {
    const rep = await api('/api/friends/compare', { method: 'POST', body: JSON.stringify({ friendId }) });
    const area = container.querySelector('#frReportArea');
    const handlers = buildCardHandlers();
    area.innerHTML = `
      <div class="glass-card" style="border-color:var(--cyan);">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:14px;">
          <div>
            <span class="tag-pill cyan">Compatibility Report</span>
            <h2 style="margin:8px 0;">You & ${esc(rep.friend.displayName)}: ${rep.compatibilityScore}% Match</h2>
            <div style="color:var(--text-muted);font-size:0.88rem;">
              Shared Genres: ${(rep.sharedGenres || []).join(', ') || 'Complementary mix'} ·
              Shared Artists: ${(rep.sharedArtists || []).join(', ') || 'Fresh discoveries'}
            </div>
          </div>
          <button class="btn-primary" id="saveBlendPl">Save Combined Playlist</button>
        </div>
        <div class="grid-cards" id="blendSongs" style="margin-top:16px;"></div>
      </div>
    `;
    (rep.combinedPlaylist || []).forEach((s, i) => area.querySelector('#blendSongs').appendChild(createSongCard(s, rep.combinedPlaylist, i, handlers)));
    area.querySelector('#saveBlendPl').onclick = async () => {
      await api('/api/playlists', {
        method: 'POST',
        body: JSON.stringify({ name: `Blend: ${state.user.displayName} × ${rep.friend.displayName}`, category: 'Friendship', songs: rep.combinedPlaylist || [] })
      });
      toast('Combined playlist saved!');
    };
  };

  const candEl = container.querySelector('#frCandidates');
  if (!data.candidates?.length) candEl.innerHTML = '<p style="color:var(--text-muted);">No other registered users yet. Register a second account to test live compatibility!</p>';
  (data.candidates || []).forEach(u => {
    const row = document.createElement('div');
    row.style.cssText = 'display:flex;justify-content:space-between;align-items:center;padding:8px;background:rgba(255,255,255,0.03);border-radius:10px;';
    row.innerHTML = `<div><strong>${esc(u.displayName)}</strong> <span style="color:var(--text-muted);">@${esc(u.username)}</span></div><button class="btn-chip">Compare</button>`;
    row.querySelector('button').onclick = () => compare(u.id);
    candEl.appendChild(row);
  });

  const savedEl = container.querySelector('#frSaved');
  if (!data.friends?.length) savedEl.innerHTML = '<p style="color:var(--text-muted);">No comparisons saved yet.</p>';
  (data.friends || []).forEach(f => {
    const row = document.createElement('div');
    row.style.cssText = 'display:flex;justify-content:space-between;align-items:center;padding:8px;background:rgba(255,255,255,0.03);border-radius:10px;';
    row.innerHTML = `<div><strong>${esc(f.displayName)}</strong><div style="font-size:0.78rem;color:var(--text-muted);">${esc(f.sharedGenres || 'Unique mix')}</div></div><span class="tag-pill green">${f.compatibilityScore}%</span>`;
    savedEl.appendChild(row);
  });
}

export async function renderBattle(container) {
  const data = await api('/api/battle');
  const handlers = buildCardHandlers();
  container.innerHTML = `
    <div class="hero-banner">
      <div class="hero-eyebrow">⚔ SONG BATTLE · COMMUNITY FACE-OFF</div>
      <h1 class="hero-title">Daily Song Showdown</h1>
      <p class="hero-subtitle">Preview both tracks and cast your vote to shape the live community rankings.</p>
    </div>
    <div class="grid-2" id="battleArena" style="margin-bottom:24px;"></div>
    <div class="grid-2">
      <div class="glass-card" id="battleResults"></div>
      <div class="glass-card" id="battleRankings"></div>
    </div>
  `;

  const renderResults = (results, rankings) => {
    container.querySelector('#battleResults').innerHTML = `<h3 style="margin-top:0;">Today's Battle Votes</h3>` + (results.length
      ? results.map(r => `<div style="display:flex;justify-content:space-between;padding:8px 0;"><span>${esc(r.title)}</span><strong>${r.votes} votes</strong></div>`).join('')
      : '<p style="color:var(--text-muted);">No votes cast yet today.</p>');
    container.querySelector('#battleRankings').innerHTML = `<h3 style="margin-top:0;">Community Rankings</h3>` + (rankings.length
      ? rankings.map((r, i) => `<div style="display:flex;justify-content:space-between;padding:8px 0;"><span>#${i + 1} ${esc(r.title)} — ${esc(r.artist)}</span><strong>${r.votes}</strong></div>`).join('')
      : '<p style="color:var(--text-muted);">Community leaderboard will populate as votes arrive.</p>');
  };
  renderResults(data.results || [], data.rankings || []);

  const arena = container.querySelector('#battleArena');
  [data.songA, data.songB].forEach((song, idx) => {
    if (!song || !song.title) return;
    const wrap = document.createElement('div');
    wrap.className = 'glass-card';
    wrap.innerHTML = `<span class="tag-pill cyan">Contender ${idx === 0 ? 'A' : 'B'}</span><div class="slot" style="margin:12px 0;"></div><button class="btn-primary" style="width:100%;">Vote for ${esc(song.title)}</button>`;
    wrap.querySelector('.slot').appendChild(createSongCard(song, [song], 0, handlers));
    wrap.querySelector('button').onclick = async () => {
      if (!state.token) { openAuthModal('login'); return toast('Sign in to cast your vote.'); }
      const res = await api('/api/battle/vote', {
        method: 'POST',
        body: JSON.stringify({ battleKey: data.battleKey, trackId: song.externalTrackId, title: song.title, artist: song.artistName })
      });
      toast(`Voted for "${song.title}"!`);
      renderResults(res.results || [], res.rankings || []);
    };
    arena.appendChild(wrap);
  });
}

export async function renderPersonality(container) {
  if (!state.token) {
    container.innerHTML = `<div class="glass-card"><h2>❖ Music Personality Test</h2><p style="color:var(--text-muted);">Sign in to save your musical personality archetype and receive tailored tracks.</p><button class="btn-primary" id="persAuth">Sign In</button></div>`;
    container.querySelector('#persAuth').onclick = () => openAuthModal('login', () => renderPersonality(container));
    return;
  }
  const hist = await api('/api/personality/history');
  const questions = [
    { q: 'When do you feel most connected to music?', opts: [['dreamer', 'Late night headphones & glowing city lights'], ['kinetic', 'Moving fast, dancing, or high-energy workouts'], ['scholar', 'Deep study sessions and quiet mornings'], ['curator', 'Digging through global genres & hidden gems']] },
    { q: 'What draws you into a song first?', opts: [['dreamer', 'Emotional lyrics & atmospheric chords'], ['kinetic', 'Heavy basslines & unstoppable rhythm'], ['scholar', 'Intricate instrumentation & harmonic focus'], ['curator', 'Unique cultural instruments & story']] },
    { q: 'Your ideal weekend playlist vibe?', opts: [['dreamer', 'Nostalgic indie & dream pop'], ['kinetic', 'Festival anthems & synth drops'], ['scholar', 'Ambient piano & neo-classical'], ['curator', 'City Pop, Bossa Nova & World Jazz']] }
  ];

  container.innerHTML = `
    <div class="hero-banner">
      <div class="hero-eyebrow">❖ SONORA PERSONALITY ENGINE</div>
      <h1 class="hero-title">Discover Your Music Personality</h1>
      <p class="hero-subtitle">Answer 3 quick questions to reveal your listening archetype and unlock tailored tracks.</p>
    </div>
    <div class="grid-2">
      <form class="glass-card form-stack" id="persForm">
        ${questions.map((item, idx) => `
          <div>
            <div style="font-weight:700;margin-bottom:6px;">${idx + 1}. ${esc(item.q)}</div>
            ${item.opts.map(([val, lbl], oi) => `
              <label style="display:block;padding:6px 0;font-size:0.88rem;color:var(--text-muted);cursor:pointer;">
                <input type="radio" name="q${idx}" value="${val}" ${oi === 0 ? 'checked' : ''} /> ${esc(lbl)}
              </label>
            `).join('')}
          </div>
        `).join('')}
        <button class="btn-primary" type="submit">Reveal My Archetype</button>
      </form>
      <div class="glass-card" id="persResult">
        <h3 style="margin-top:0;">Saved Personality History</h3>
        ${(hist.history || []).length ? hist.history.map(h => `<div style="padding:10px 0;border-bottom:1px solid rgba(255,255,255,0.06);"><strong>${esc(h.archetype)}</strong><div style="font-size:0.82rem;color:var(--text-muted);">${esc(h.summary)}</div></div>`).join('') : '<p style="color:var(--text-muted);">Take the quiz to save your first result.</p>'}
      </div>
    </div>
  `;

  container.querySelector('#persForm').onsubmit = async (e) => {
    e.preventDefault();
    const fd = new FormData(e.target);
    const answers = [fd.get('q0'), fd.get('q1'), fd.get('q2')];
    const res = await api('/api/personality/evaluate', { method: 'POST', body: JSON.stringify({ answers }) });
    const box = container.querySelector('#persResult');
    const handlers = buildCardHandlers();
    box.innerHTML = `
      <span class="tag-pill cyan">Your Archetype</span>
      <h2 style="margin:8px 0;">${esc(res.archetype)}</h2>
      <p style="color:var(--text-muted);">${esc(res.summary)}</p>
      <div class="grid-cards" id="persRecs" style="margin-top:14px;"></div>
    `;
    (res.recommendations || []).slice(0, 4).forEach((s, i) => box.querySelector('#persRecs').appendChild(createSongCard(s, res.recommendations, i, handlers)));
    toast(`You are "${res.archetype}"!`);
  };
}

export async function renderWheel(container) {
  let rotation = 0;
  container.innerHTML = `
    <div class="hero-banner">
      <div class="hero-eyebrow">☸ DISCOVERY WHEEL · SERENDIPITY</div>
      <h1 class="hero-title">What Should I Listen To?</h1>
      <p class="hero-subtitle">Spin the genre & decade wheel to discover unfamiliar artists and surprise tracks.</p>
    </div>
    <div class="grid-2" style="margin-bottom:24px;">
      <div class="glass-card" style="text-align:center;">
        <div class="wheel-visual" id="wheelEl"><div class="wheel-inner" id="wheelLabel">Spin Me!</div></div>
        <div class="form-row" style="justify-content:center;margin-top:18px;">
          <select class="input-field" id="wheelGenre" style="width:160px;">
            <option value="Surprise">Surprise Genre</option>
            <option value="Jazz">Jazz</option>
            <option value="Synthwave">Synthwave</option>
            <option value="City Pop">City Pop</option>
            <option value="Afrobeats">Afrobeats</option>
            <option value="Bossa Nova">Bossa Nova</option>
            <option value="Indie Folk">Indie Folk</option>
          </select>
          <select class="input-field" id="wheelDecade" style="width:140px;">
            <option value="Any">Any Decade</option>
            <option value="1980s">1980s</option>
            <option value="1990s">1990s</option>
            <option value="2000s">2000s</option>
            <option value="2010s">2010s</option>
            <option value="2020s">2020s</option>
          </select>
          <button class="btn-primary" id="spinBtn">Spin Wheel</button>
        </div>
      </div>
      <div class="glass-card" id="wheelFeatured"><p style="color:var(--text-muted);">Spin the wheel to land on a surprise track.</p></div>
    </div>
    <div class="grid-cards" id="wheelSongs"></div>
  `;

  const spin = async () => {
    rotation += 720 + Math.floor(Math.random() * 360);
    container.querySelector('#wheelEl').style.transform = `rotate(${rotation}deg)`;
    const g = container.querySelector('#wheelGenre').value;
    const d = container.querySelector('#wheelDecade').value;
    const res = await api(`/api/discover/wheel?genre=${encodeURIComponent(g)}&decade=${encodeURIComponent(d)}`);
    container.querySelector('#wheelLabel').textContent = `${res.genre}\n${res.decade}`;
    const handlers = buildCardHandlers();
    const featBox = container.querySelector('#wheelFeatured');
    featBox.innerHTML = `<h3>Landed On: ${esc(res.genre)} (${esc(res.decade)})</h3><div id="featSlot"></div>`;
    if (res.featured?.title) {
      featBox.querySelector('#featSlot').appendChild(createSongCard(res.featured, res.songs, 0, handlers));
      player.playTrack(res.featured, res.songs, 0);
    }
    const grid = container.querySelector('#wheelSongs');
    grid.innerHTML = '';
    (res.songs || []).forEach((s, i) => grid.appendChild(createSongCard(s, res.songs, i, handlers)));
  };

  container.querySelector('#spinBtn').onclick = spin;
}
