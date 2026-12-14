import { api, state, toast, esc, createSongCard } from '../api.js';
import { buildCardHandlers, openAuthModal } from './coreViews.js';
import { ambientEngine } from '../audioEngine.js';
import { player } from '../player.js';

export async function renderMoodSync(container, params = {}) {
  const moodsRes = await api('/api/moods');
  const moods = moodsRes.moods || [];
  let selected = params.mood || 'Happy';

  container.innerHTML = `
    <div class="hero-banner">
      <div class="hero-eyebrow">◈ MOODSYNC · EMOTIONAL RESONANCE ENGINE</div>
      <h1 class="hero-title">How are you feeling right now?</h1>
      <p class="hero-subtitle">Pick a mood to unlock matching songs, artists, and one-click saveable mood playlists.</p>
    </div>
    <div class="grid-cards" id="moodCardsGrid" style="margin-bottom:24px;"></div>
    <div id="moodResultArea"></div>
  `;

  const grid = container.querySelector('#moodCardsGrid');
  const loadMood = async (moodName) => {
    selected = moodName;
    grid.querySelectorAll('.mood-card').forEach(el => el.style.outline = el.dataset.mood === moodName ? '2px solid #fff' : 'none');
    const area = container.querySelector('#moodResultArea');
    area.innerHTML = '<div class="skeleton"></div>';
    const data = await api(`/api/moods/${encodeURIComponent(moodName)}`);
    const handlers = buildCardHandlers(() => loadMood(moodName));
    area.innerHTML = `
      <div class="glass-card" style="margin-bottom:18px;border-color:${esc(data.accent)};">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
          <div>
            <span class="tag-pill" style="border-color:${esc(data.accent)};">${esc(data.mood)} Playlist</span>
            <h2 style="margin:8px 0 4px;">${esc(data.playlistTitle)}</h2>
            <p style="margin:0;color:var(--text-muted);font-size:0.88rem;">${esc(data.description)}</p>
            <div style="margin-top:10px;display:flex;gap:6px;flex-wrap:wrap;">
              ${(data.artists || []).map(a => `<span class="tag-pill cyan">${esc(a)}</span>`).join('')}
            </div>
          </div>
          <div class="form-row">
            <button class="btn-secondary" id="playMoodMix">▶ Play Mood Mix</button>
            <button class="btn-primary" id="saveMoodPl">Save as Playlist</button>
          </div>
        </div>
      </div>
      <div class="grid-cards" id="moodSongsGrid"></div>
    `;
    const sg = area.querySelector('#moodSongsGrid');
    (data.songs || []).forEach((s, i) => sg.appendChild(createSongCard(s, data.songs, i, handlers)));

    area.querySelector('#playMoodMix').onclick = () => {
      const playable = (data.songs || []).filter(s => s.previewUrl);
      if (playable.length) player.playTrack(playable[0], playable, 0);
    };
    area.querySelector('#saveMoodPl').onclick = async () => {
      if (!state.token) { openAuthModal('login'); return toast('Sign in to save mood playlists.'); }
      await api('/api/playlists', {
        method: 'POST',
        body: JSON.stringify({
          name: `${data.mood}: ${data.playlistTitle}`,
          description: data.description,
          category: 'MoodSync',
          songs: (data.songs || []).slice(0, 10)
        })
      });
      toast(`Saved "${data.playlistTitle}" to your Library!`);
    };
  };

  moods.forEach(m => {
    const mc = document.createElement('div');
    mc.className = 'mood-card glass-card';
    mc.dataset.mood = m.name;
    mc.style.background = `linear-gradient(145deg, ${m.accent}28, rgba(16,14,32,0.88))`;
    mc.style.borderColor = m.accent;
    mc.innerHTML = `<div style="font-weight:700;font-size:1.08rem;">${esc(m.name)}</div><div style="font-size:0.8rem;color:var(--text-muted);margin-top:4px;">${esc(m.playlistTitle)}</div>`;
    mc.onclick = () => loadMood(m.name);
    grid.appendChild(mc);
  });

  await loadMood(selected);
}

export async function renderLearnBeats(container, params = {}) {
  const subjects = ['All', 'Mathematics', 'Physics', 'Chemistry', 'Biology', 'Computer Science', 'English', 'History', 'General Knowledge', 'Nursery Rhymes', 'Kids Learning'];
  let activeSubject = params.subject || 'All';

  container.innerHTML = `
    <div class="hero-banner">
      <div class="hero-eyebrow">♫ LEARNBEATS · EDUCATION THROUGH RHYTHM</div>
      <h1 class="hero-title">Master Formulas, Science & Vocabulary Through Music</h1>
      <p class="hero-subtitle">Select any subject to explore rhythmic mnemonics, speak-aloud cadence, matching instrumental tracks, and save your learning progress.</p>
    </div>
    <div class="pill-tabs" id="learnSubjectTabs"></div>
    <div id="learnBody"></div>
  `;

  const tabsEl = container.querySelector('#learnSubjectTabs');
  const loadSubject = async (subj) => {
    activeSubject = subj;
    tabsEl.querySelectorAll('.pill-tab').forEach(b => b.classList.toggle('active', b.dataset.subj === subj));
    const data = await api(`/api/learn?subject=${encodeURIComponent(subj)}`);
    const progMap = new Map((data.progress || []).map(p => [p.trackKey, p]));
    const body = container.querySelector('#learnBody');
    const handlers = buildCardHandlers(() => loadSubject(subj));

    const completedCount = (data.progress || []).filter(p => p.completed).length;
    body.innerHTML = `
      <div class="glass-card" style="margin-bottom:18px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
        <div>
          <strong>Learning Progress:</strong> ${completedCount} lessons completed
        </div>
        <span class="tag-pill cyan">${(data.lessons || []).length} lessons in ${esc(subj)}</span>
      </div>
      <div class="grid-wide" id="learnLessonsGrid" style="margin-bottom:24px;"></div>
      <div class="section-head"><h3>Recommended Subject Backing Beats</h3></div>
      <div class="grid-cards" id="learnTracksGrid"></div>
    `;

    const lg = body.querySelector('#learnLessonsGrid');
    (data.lessons || []).forEach(l => {
      const p = progMap.get(l.trackKey) || { completed: false, favourite: false };
      const card = document.createElement('div');
      card.className = 'glass-card';
      card.innerHTML = `
        <div style="display:flex;justify-content:space-between;align-items:center;">
          <span class="tag-pill cyan">${esc(l.subject)} · ${esc(l.tempo)}</span>
          <span class="tag-pill ${p.completed ? 'green' : ''}">${p.completed ? '✓ Completed' : esc(l.topic)}</span>
        </div>
        <h3 style="margin:10px 0 6px;">${esc(l.title)}</h3>
        <p style="color:var(--text-muted);font-size:0.88rem;line-height:1.5;background:rgba(255,255,255,0.03);padding:10px;border-radius:10px;">“${esc(l.lyrics)}”</p>
        <div class="form-row" style="margin-top:10px;">
          <button class="btn-chip speak-btn">🔊 Recite Rhythm</button>
          <button class="btn-chip subtle done-btn">${p.completed ? '✓ Done' : 'Mark Complete'}</button>
          <button class="icon-btn fav-l-btn ${p.favourite ? 'active' : ''}">${p.favourite ? '♥' : '♡'}</button>
        </div>
      `;
      card.querySelector('.speak-btn').onclick = () => {
        if ('speechSynthesis' in window) {
          window.speechSynthesis.cancel();
          const u = new SpeechSynthesisUtterance(`${l.title}. ${l.lyrics}`);
          u.rate = 0.96;
          window.speechSynthesis.speak(u);
          toast('Playing rhythmic voice recitation.');
        }
      };
      const saveProg = async (comp, fav) => {
        if (!state.token) { openAuthModal('login'); return toast('Sign in to save learning progress.'); }
        await api('/api/learn/progress', {
          method: 'POST',
          body: JSON.stringify({ subject: l.subject, topic: l.topic, trackKey: l.trackKey, completed: comp, favourite: fav })
        });
        toast('Learning progress saved!');
        loadSubject(subj);
      };
      card.querySelector('.done-btn').onclick = () => saveProg(!p.completed, p.favourite);
      card.querySelector('.fav-l-btn').onclick = () => saveProg(p.completed, !p.favourite);
      lg.appendChild(card);
    });

    const tg = body.querySelector('#learnTracksGrid');
    (data.tracks || []).forEach((s, i) => tg.appendChild(createSongCard(s, data.tracks, i, handlers)));
  };

  subjects.forEach(s => {
    const b = document.createElement('button');
    b.className = 'pill-tab' + (s === activeSubject ? ' active' : '');
    b.dataset.subj = s;
    b.textContent = s;
    b.onclick = () => loadSubject(s);
    tabsEl.appendChild(b);
  });

  await loadSubject(activeSubject);
}

let studyInterval = null;

export async function renderStudyBeat(container, deepFocus = false) {
  let plannedMin = 25;
  let secondsLeft = 25 * 60;
  let isRunning = false;
  let mode = deepFocus ? 'deep_focus' : 'pomodoro';

  const statsPromise = state.token ? api('/api/study/stats').catch(() => ({ totalMinutes: 0, totalSessions: 0, history: [] })) : Promise.resolve({ totalMinutes: 0, totalSessions: 0, history: [] });
  const musicPromise = api('/api/music/search?q=lofi+study+instrumental&type=songs').catch(() => ({ songs: [] }));
  const [stats, music] = await Promise.all([statsPromise, musicPromise]);
  const handlers = buildCardHandlers();

  container.innerHTML = `
    <div class="hero-banner" style="background:linear-gradient(135deg, rgba(15,23,42,0.95), rgba(49,16,96,0.9));">
      <div class="hero-eyebrow">${deepFocus ? '◉ DEEP FOCUS SANCTUARY' : '◷ STUDYBEAT · STUDENT PRODUCTIVITY'}</div>
      <h1 class="hero-title">${deepFocus ? 'Distraction-Free Deep Focus Mode' : 'StudyBeat Pomodoro & Focus Studio'}</h1>
      <p class="hero-subtitle">Combine timed study sprints, calming nature soundscapes, and instrumental beats. Completed sessions persist to MySQL.</p>
    </div>

    <div class="grid-2" style="margin-bottom:24px;">
      <div class="glass-card">
        <div class="pill-tabs" id="studyPresetTabs">
          <button class="pill-tab active" data-min="25" data-mode="pomodoro">25m Pomodoro</button>
          <button class="pill-tab" data-min="5" data-mode="break">5m Break</button>
          <button class="pill-tab" data-min="45" data-mode="deep">45m Deep Work</button>
          <button class="pill-tab" data-min="15" data-mode="sprint">15m Sprint</button>
        </div>
        <div class="form-row" style="margin-bottom:10px;">
          <input class="input-field" id="studySubject" value="Algorithms & Calculus" placeholder="What are you studying?" style="flex:1;" />
          <input class="input-field" id="customMinInput" type="number" min="1" max="180" value="25" style="width:90px;" title="Custom minutes" />
          <button class="btn-secondary" id="applyCustomMin">Set</button>
        </div>
        <div class="timer-ring" id="timerDisplay">25:00</div>
        <div class="form-row" style="justify-content:center;">
          <button class="btn-primary" id="timerStartBtn">▶ Start Session</button>
          <button class="btn-secondary" id="timerPauseBtn">⏸ Pause</button>
          <button class="btn-secondary" id="timerResetBtn">↺ Reset</button>
          <button class="btn-secondary" id="timerCompleteBtn">✓ Log Session Now</button>
        </div>
      </div>

      <div class="glass-card">
        <h3 style="margin-top:0;">Quick Nature Soundscapes</h3>
        <p style="color:var(--text-muted);font-size:0.84rem;">Layer procedural Web Audio nature sounds while you study:</p>
        <div class="form-stack">
          ${['rain', 'forest', 'fireplace', 'library', 'ocean'].map(k => `
            <div style="display:flex;align-items:center;gap:12px;">
              <span style="width:95px;text-transform:capitalize;font-weight:600;">${k}</span>
              <input type="range" class="range-slider study-amb" data-key="${k}" min="0" max="1" step="0.05" value="${state.soundMix[k] || 0}" />
            </div>
          `).join('')}
        </div>
        <div class="grid-2" style="margin-top:18px;gap:10px;">
          <div class="stat-tile"><div class="stat-value" id="stMin">${stats.totalMinutes || 0}m</div><div class="stat-label">Total Focus Logged</div></div>
          <div class="stat-tile"><div class="stat-value" id="stCount">${stats.totalSessions || 0}</div><div class="stat-label">Completed Sessions</div></div>
        </div>
      </div>
    </div>

    <div class="section-head"><h2>Focus Instrumental Beats</h2></div>
    <div class="grid-cards" id="studyTracks" style="margin-bottom:24px;"></div>

    <div class="section-head"><h2>Recent Study History</h2></div>
    <div class="glass-card" id="studyHistoryBox"></div>
  `;

  const display = container.querySelector('#timerDisplay');
  const updateDisplay = () => {
    const m = Math.floor(secondsLeft / 60);
    const s = secondsLeft % 60;
    display.textContent = `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
  };

  const logStudySession = async (completedMin) => {
    if (!state.token) return toast('Sign in to save study sessions to your history.', true);
    const subject = container.querySelector('#studySubject').value.trim() || 'Focused Study';
    const activeAmb = Object.entries(state.soundMix).filter(([, v]) => v > 0).map(([k]) => k).join(', ') || 'None';
    const res = await api('/api/study/sessions', {
      method: 'POST',
      body: JSON.stringify({ mode, subject, plannedMinutes: plannedMin, completedMinutes: Math.max(1, completedMin), ambientPreset: activeAmb })
    });
    toast(`Logged ${completedMin}m study session for ${subject}!`);
    container.querySelector('#stMin').textContent = `${res.totalMinutes}m`;
    container.querySelector('#stCount').textContent = String(res.totalSessions);
    renderHistory(res.history || []);
  };

  container.querySelectorAll('#studyPresetTabs .pill-tab').forEach(btn => {
    btn.onclick = () => {
      container.querySelectorAll('#studyPresetTabs .pill-tab').forEach(b => b.classList.remove('active'));
      btn.classList.add('active');
      plannedMin = Number(btn.dataset.min);
      mode = btn.dataset.mode;
      secondsLeft = plannedMin * 60;
      clearInterval(studyInterval);
      isRunning = false;
      updateDisplay();
    };
  });

  container.querySelector('#applyCustomMin').onclick = () => {
    const val = Math.max(1, Math.min(180, Number(container.querySelector('#customMinInput').value) || 25));
    plannedMin = val;
    secondsLeft = val * 60;
    clearInterval(studyInterval);
    isRunning = false;
    updateDisplay();
  };

  container.querySelector('#timerStartBtn').onclick = () => {
    if (isRunning) return;
    isRunning = true;
    clearInterval(studyInterval);
    studyInterval = setInterval(() => {
      if (secondsLeft > 0) {
        secondsLeft--;
        updateDisplay();
      } else {
        clearInterval(studyInterval);
        isRunning = false;
        toast('Study timer complete!');
        logStudySession(plannedMin);
      }
    }, 1000);
  };
  container.querySelector('#timerPauseBtn').onclick = () => { clearInterval(studyInterval); isRunning = false; };
  container.querySelector('#timerResetBtn').onclick = () => { clearInterval(studyInterval); isRunning = false; secondsLeft = plannedMin * 60; updateDisplay(); };
  container.querySelector('#timerCompleteBtn').onclick = () => {
    const elapsed = Math.max(1, Math.round((plannedMin * 60 - secondsLeft) / 60) || plannedMin);
    logStudySession(elapsed);
  };

  container.querySelectorAll('.study-amb').forEach(sl => {
    sl.addEventListener('input', () => {
      const k = sl.dataset.key;
      const v = Number(sl.value);
      state.soundMix[k] = v;
      ambientEngine.setChannelVolume(k, v);
    });
  });

  const tg = container.querySelector('#studyTracks');
  (music.songs || []).slice(0, 8).forEach((s, i) => tg.appendChild(createSongCard(s, music.songs, i, handlers)));

  const renderHistory = (list) => {
    const box = container.querySelector('#studyHistoryBox');
    if (!list.length) {
      box.innerHTML = `<div style="color:var(--text-muted);">${state.token ? 'No sessions logged yet. Start or log a session above!' : 'Sign in to view your study statistics.'}</div>`;
      return;
    }
    box.innerHTML = list.map(h => `
      <div style="display:flex;justify-content:space-between;align-items:center;padding:8px 0;border-bottom:1px solid rgba(255,255,255,0.06);">
        <div><strong>${esc(h.subject)}</strong> <span class="tag-pill">${esc(h.mode)}</span></div>
        <div style="font-size:0.84rem;color:var(--text-muted);">${h.completedMinutes} min · Ambient: ${esc(h.ambientPreset)}</div>
      </div>
    `).join('');
  };
  renderHistory(stats.history || []);
}

export async function renderLanguageBeat(container) {
  const langs = ['English', 'French', 'Spanish', 'Korean', 'Japanese'];
  let active = 'Spanish';

  container.innerHTML = `
    <div class="hero-banner">
      <div class="hero-eyebrow">文 LANGUAGEBEAT · VOCABULARY & LISTENING</div>
      <h1 class="hero-title">Learn Languages Through Musical Storytelling</h1>
      <p class="hero-subtitle">Practice pronunciation, unlock word meanings, listen to native-language previews, and test comprehension.</p>
    </div>
    <div class="pill-tabs" id="langTabs"></div>
    <div id="langBody"></div>
  `;

  const tabs = container.querySelector('#langTabs');
  const loadLang = async (lang) => {
    active = lang;
    tabs.querySelectorAll('.pill-tab').forEach(b => b.classList.toggle('active', b.dataset.lang === lang));
    const data = await api(`/api/language/${encodeURIComponent(lang)}`);
    const handlers = buildCardHandlers(() => loadLang(lang));
    const progMap = new Map((data.progress || []).map(p => [p.wordKey, p.masteryScore]));
    const vocab = data.vocabulary || [];

    const body = container.querySelector('#langBody');
    body.innerHTML = `
      <div class="grid-2" style="margin-bottom:24px;">
        <div class="glass-card">
          <h3 style="margin-top:0;">${esc(lang)} Vocabulary Cards</h3>
          <div class="form-stack" id="vocabCards"></div>
        </div>
        <div class="glass-card">
          <h3 style="margin-top:0;">Listening & Meaning Quiz</h3>
          <div id="langQuizBox"></div>
        </div>
      </div>
      <div class="section-head"><h3>${esc(lang)} Music Collection</h3></div>
      <div class="grid-cards" id="langSongs"></div>
    `;

    const vc = body.querySelector('#vocabCards');
    vocab.forEach(w => {
      const score = progMap.get(w.wordKey) || 0;
      const row = document.createElement('div');
      row.style.cssText = 'padding:12px;border-radius:12px;background:rgba(255,255,255,0.03);border:1px solid rgba(255,255,255,0.07);';
      row.innerHTML = `
        <div style="display:flex;justify-content:space-between;align-items:center;">
          <div><strong>${esc(w.term)}</strong> <span style="color:var(--cyan);font-size:0.8rem;">${esc(w.phonetic)}</span></div>
          <div style="display:flex;gap:6px;align-items:center;">
            <span class="tag-pill ${score >= 100 ? 'green' : ''}">${score}%</span>
            <button class="btn-chip subtle say-btn">🔊 Speak</button>
          </div>
        </div>
        <div style="margin-top:6px;font-size:0.88rem;">Meaning: <strong>${esc(w.meaning)}</strong></div>
        <div style="margin-top:4px;font-size:0.8rem;color:var(--text-muted);">${esc(w.example)}</div>
      `;
      row.querySelector('.say-btn').onclick = () => {
        if ('speechSynthesis' in window) {
          window.speechSynthesis.cancel();
          const u = new SpeechSynthesisUtterance(w.term.replace(/\(.*?\)/g, ''));
          u.lang = lang === 'French' ? 'fr-FR' : lang === 'Spanish' ? 'es-ES' : lang === 'Korean' ? 'ko-KR' : lang === 'Japanese' ? 'ja-JP' : 'en-US';
          window.speechSynthesis.speak(u);
        }
      };
      vc.appendChild(row);
    });

    // Interactive quiz over the vocabulary items
    let qIdx = 0;
    const renderQuiz = () => {
      const item = vocab[qIdx % vocab.length];
      const opts = vocab.map(v => v.meaning);
      const qBox = body.querySelector('#langQuizBox');
      qBox.innerHTML = `
        <p style="font-size:1.05rem;">What does <strong>${esc(item.term)}</strong> mean?</p>
        <div class="form-stack">
          ${opts.map(o => `<button class="btn-secondary opt-btn" style="text-align:left;">${esc(o)}</button>`).join('')}
        </div>
      `;
      qBox.querySelectorAll('.opt-btn').forEach(btn => {
        btn.onclick = async () => {
          if (btn.textContent === item.meaning) {
            toast('Correct! Mastery recorded.');
            if (state.token) {
              await api('/api/language/progress', { method: 'POST', body: JSON.stringify({ language: lang, wordKey: item.wordKey, masteryScore: 100 }) });
            }
            qIdx++;
            if (qIdx < vocab.length) renderQuiz();
            else loadLang(lang);
          } else {
            toast('Not quite — try listening to the pronunciation!', true);
          }
        };
      });
    };
    if (vocab.length) renderQuiz();

    const sg = body.querySelector('#langSongs');
    (data.songs || []).forEach((s, i) => sg.appendChild(createSongCard(s, data.songs, i, handlers)));
  };

  langs.forEach(l => {
    const b = document.createElement('button');
    b.className = 'pill-tab' + (l === active ? ' active' : '');
    b.dataset.lang = l;
    b.textContent = l;
    b.onclick = () => loadLang(l);
    tabs.appendChild(b);
  });

  await loadLang(active);
}
