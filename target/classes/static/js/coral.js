// ═══════════════════════════════════════════════════════════════
//  CORAL SPACE — Frontend Application
// ═══════════════════════════════════════════════════════════════

const API = '';
let ME = null;
let TOKEN = null;
let STOMP = null;
let SUBS = {};
let wsConnected = false;
let wsQueue = [];

let activeReef = null;
let activeChannel = null;
let activeDmUser = null;
let myReefs = [];
let allUsers = [];
let pendingOtpEmail = '';
let lastSenderId = null;
let lastMsgTime = null;

// ═══ BOOT ═══
window.addEventListener('DOMContentLoaded', () => {
    const saved = localStorage.getItem('cs_user');
    const token = localStorage.getItem('cs_token');
    if (saved && token) {
        try { ME = JSON.parse(saved); TOKEN = token; bootApp(); }
        catch (_) { clearSession(); }
    }
});

// ═══ AUTH HELPERS ═══
function show(showId, hideId) {
    document.getElementById(hideId).classList.add('hidden');
    document.getElementById(showId).classList.remove('hidden');
}
function togglePw(id, btn) {
    const el = document.getElementById(id);
    el.type = el.type === 'password' ? 'text' : 'password';
    btn.textContent = el.type === 'password' ? '👁' : '🙈';
}
function setLoading(cardId, loading) {
    const btn = document.querySelector('#' + cardId + ' .btn-primary');
    if (!btn) return;
    btn.disabled = loading;
    btn.querySelector('.btn-label').classList.toggle('hidden', loading);
    btn.querySelector('.btn-spin').classList.toggle('hidden', !loading);
}
function showErr(id, msg) {
    const el = document.getElementById(id);
    if (!el) return;
    el.textContent = msg;
    el.classList.remove('hidden');
    setTimeout(() => el.classList.add('hidden'), 5000);
}
function clearErr(id) { document.getElementById(id)?.classList.add('hidden'); }

// ═══ REGISTER ═══
async function register() {
    clearErr('reg-err');
    const email    = document.getElementById('r-email').value.trim();
    const username = document.getElementById('r-user').value.trim();
    const password = document.getElementById('r-pass').value;
    if (!email || !username || !password) return showErr('reg-err', 'Please fill in all fields.');
    if (username.length < 3) return showErr('reg-err', 'Username must be at least 3 characters.');
    if (password.length < 6) return showErr('reg-err', 'Password must be at least 6 characters.');
    setLoading('register-card', true);
    try {
        const res = await api('/api/auth/register', 'POST', { email, username, password });
        const data = await res.json();
        if (!res.ok) return showErr('reg-err', data.message || 'Registration failed');
        pendingOtpEmail = email;
        document.getElementById('otp-email-display').textContent = email;
        show('otp-card', 'register-card');
        document.querySelector('.otp-digit').focus();
    } catch (e) { showErr('reg-err', 'Network error. Is the server running?'); }
    finally { setLoading('register-card', false); }
}

// ═══ OTP ═══
function otpMove(el, idx) {
    el.value = el.value.replace(/\D/g, '');
    const digits = document.querySelectorAll('.otp-digit');
    if (el.value && idx < 5) digits[idx + 1].focus();
    if (getOtpValue().length === 6) verifyOtp();
}
function getOtpValue() {
    return [...document.querySelectorAll('.otp-digit')].map(d => d.value).join('');
}
async function verifyOtp() {
    clearErr('otp-err');
    const otp = getOtpValue();
    if (otp.length !== 6) return showErr('otp-err', 'Enter the full 6-digit code.');
    setLoading('otp-card', true);
    try {
        const res = await api('/api/auth/verify-otp', 'POST', { email: pendingOtpEmail, otp });
        const data = await res.json();
        if (!res.ok) return showErr('otp-err', data.message || 'Invalid code. Try again.');
        handleAuthSuccess(data);
    } catch (e) { showErr('otp-err', 'Network error.'); }
    finally { setLoading('otp-card', false); }
}
async function resendOtp() {
    try {
        await api('/api/auth/resend-otp', 'POST', { email: pendingOtpEmail });
        showErr('otp-err', '✅ New code sent! Check your email.');
    } catch (e) { showErr('otp-err', 'Could not resend.'); }
}

// ═══ LOGIN ═══
async function login() {
    clearErr('login-err');
    const username = document.getElementById('l-user').value.trim();
    const password = document.getElementById('l-pass').value;
    if (!username || !password) return showErr('login-err', 'Please fill in all fields.');
    setLoading('login-card', true);
    try {
        const res = await api('/api/auth/login', 'POST', { username, password });
        const data = await res.json();
        if (!res.ok) {
            if (data.message && data.message.startsWith('VERIFY_EMAIL:')) {
                pendingOtpEmail = data.message.split(':')[1];
                document.getElementById('otp-email-display').textContent = pendingOtpEmail;
                show('otp-card', 'login-card');
            } else {
                showErr('login-err', data.message || 'Login failed');
            }
            return;
        }
        handleAuthSuccess(data);
    } catch (e) { showErr('login-err', 'Network error.'); }
    finally { setLoading('login-card', false); }
}

// ═══ AUTH SUCCESS ═══
function handleAuthSuccess(data) {
    ME = data; TOKEN = data.token;
    localStorage.setItem('cs_token', TOKEN);
    localStorage.setItem('cs_user', JSON.stringify(ME));
    bootApp();
}

function bootApp() {
    document.getElementById('auth-screen').classList.add('hidden');
    document.getElementById('app').classList.remove('hidden');
    renderMyAvatar();
    connectWS();
    loadMyReefs();
    loadUsers();
    showHome();
}

// ═══ LOGOUT ═══
async function logout() {
    try { await api('/api/auth/logout', 'POST'); } catch (_) {}
    if (STOMP) { try { STOMP.disconnect(); } catch (_) {} STOMP = null; }
    clearSession();
    document.getElementById('app').classList.add('hidden');
    document.getElementById('auth-screen').classList.remove('hidden');
    show('login-card', 'otp-card');
}
function clearSession() {
    ME = null; TOKEN = null; STOMP = null; SUBS = {}; wsConnected = false; wsQueue = [];
    localStorage.removeItem('cs_token'); localStorage.removeItem('cs_user');
}

// ═══ WEBSOCKET ═══
function connectWS() {
    const sock = new SockJS(API + '/ws');
    STOMP = Stomp.over(sock);
    STOMP.debug = null;
    STOMP.connect(
        { 'Authorization': 'Bearer ' + TOKEN },
        function() {
            console.log('🪸 WebSocket connected');
            wsConnected = true;
            wsQueue.forEach(function(cb) { cb(); });
            wsQueue = [];
        },
        function(err) {
            console.error('WS error:', err);
            wsConnected = false;
            setTimeout(connectWS, 3000);
        }
    );
}

function whenConnected(cb) {
    if (wsConnected && STOMP && STOMP.connected) cb();
    else wsQueue.push(cb);
}

function subReefChannel(reefId, channel) {
    whenConnected(function() {
        const key = 'reef-' + reefId + '-' + channel;
        if (SUBS[key]) return;

        SUBS[key] = STOMP.subscribe('/topic/reef/' + reefId + '/' + channel, function(msg) {
            const data = JSON.parse(msg.body);
            if (activeReef && activeReef.id === reefId && activeChannel === channel) {
                appendMessage(data);
            }
            if (data.heatScore !== undefined) updateChannelHeat(channel, data.heatScore);
        });

        const heatKey = 'heat-' + reefId;
        if (!SUBS[heatKey]) {
            SUBS[heatKey] = STOMP.subscribe('/topic/reef/' + reefId + '/heat', function(msg) {
                const data = JSON.parse(msg.body);
                if (activeReef && activeReef.id === reefId) {
                    activeReef.heatScore = data.heatScore;
                    updateHeatBadge(data.heatScore);
                    updateReefIconHeat(reefId, data.heatScore);
                }
            });
        }

        const evKey = 'events-' + reefId;
        if (!SUBS[evKey]) {
            SUBS[evKey] = STOMP.subscribe('/topic/reef/' + reefId + '/events', function(msg) {
                const data = JSON.parse(msg.body);
                if (data.type === 'JOIN' && data.username !== ME.username) {
                    appendSystemMsg(data.username + ' swam in 🌊');
                }
            });
        }

        STOMP.send('/app/reef/' + reefId + '/join',
            { 'Authorization': 'Bearer ' + TOKEN }, JSON.stringify({}));
    });
}

function subDm(otherId) {
    whenConnected(function() {
        const key = 'dm-' + ME.userId + '-' + otherId;
        if (SUBS[key]) return;
        SUBS[key] = STOMP.subscribe('/topic/dm/' + ME.userId + '/' + otherId, function(msg) {
            const data = JSON.parse(msg.body);
            if (activeDmUser && activeDmUser.id === otherId) appendMessage(data);
        });
    });
}

// ═══ REEFS ═══
async function loadMyReefs() {
    try {
        const res = await api('/api/reefs/my');
        if (!res.ok) return;
        myReefs = await res.json();
        renderReefStrip();
        renderHomeStats();
    } catch (e) { console.error('Failed to load reefs:', e); }
}

function renderReefStrip() {
    const strip = document.getElementById('reef-icons');
    strip.innerHTML = '';
    myReefs.forEach(function(r) {
        const el = document.createElement('div');
        el.className = 'reef-icon ' + heatClass(r.heatScore);
        el.id = 'reef-icon-' + r.id;
        el.title = r.name;
        el.textContent = r.iconEmoji;
        el.style.background = r.bannerColor;
        el.onclick = function() { openReef(r); };
        strip.appendChild(el);
    });
}

function updateReefIconHeat(reefId, score) {
    const el = document.getElementById('reef-icon-' + reefId);
    if (el) el.className = 'reef-icon ' + heatClass(score);
}

function heatClass(score) {
    if (score >= 80) return 'heat-hot';
    if (score >= 50) return 'heat-high';
    if (score >= 20) return 'heat-med';
    return 'heat-low';
}

async function openReef(reef) {
    activeReef = reef;
    activeDmUser = null;
    activeChannel = 'general';
    lastSenderId = null; lastMsgTime = null;

    document.querySelectorAll('.reef-icon').forEach(function(e) { e.classList.remove('active'); });
    document.querySelectorAll('.reef-home-btn').forEach(function(e) { e.classList.remove('active'); });
    const icon = document.getElementById('reef-icon-' + reef.id);
    if (icon) icon.classList.add('active');

    document.getElementById('home-sidebar').classList.add('hidden');
    document.getElementById('reef-sidebar').classList.remove('hidden');
    document.getElementById('sidebar-reef-name').textContent = reef.iconEmoji + ' ' + reef.name;
    document.getElementById('sidebar-code-btn').style.display = 'flex';

    renderChannelList();
    loadReefMembers(reef.id);
    showChatView();
    switchChannel('general');
}

function renderChannelList() {
    const list = document.getElementById('channel-list');
    const channels = ['general', 'announcements', 'off-topic'];
    list.innerHTML = '';
    channels.forEach(function(ch) {
        const el = document.createElement('div');
        el.className = 'channel-item ' + (ch === activeChannel ? 'active' : '');
        el.id = 'ch-item-' + ch;
        el.innerHTML = '<span style="color:var(--text-dim);font-size:18px">#</span>' + ch +
            '<span class="channel-heat heat-0" id="ch-heat-' + ch + '"></span>';
        el.onclick = function() { switchChannel(ch); };
        list.appendChild(el);
    });
}

async function switchChannel(channel) {
    activeChannel = channel;
    activeDmUser = null;
    lastSenderId = null; lastMsgTime = null;

    document.querySelectorAll('.channel-item').forEach(function(e) { e.classList.remove('active'); });
    const chEl = document.getElementById('ch-item-' + channel);
    if (chEl) chEl.classList.add('active');

    document.getElementById('ch-prefix').textContent = '#';
    document.getElementById('ch-name').textContent = channel;
    document.getElementById('msg-input').placeholder = 'Message #' + channel;

    clearMessages();
    showChatView();

    subReefChannel(activeReef.id, channel);
    await loadReefHistory(activeReef.id, channel);
    updateHeatBadge(activeReef.heatScore || 0);
}

async function loadReefHistory(reefId, channel) {
    try {
        const res = await api('/api/chat/reef/' + reefId + '/' + channel);
        if (!res.ok) return;
        const msgs = await res.json();
        lastSenderId = null; lastMsgTime = null;
        msgs.forEach(function(m) { appendMessage(m, true); });
        scrollBottom();
    } catch (e) { console.error('History error:', e); }
}

async function loadReefMembers(reefId) {
    try {
        const res = await api('/api/reefs/' + reefId + '/members');
        if (!res.ok) return;
        const members = await res.json();
        renderMembersPanel(members);
        renderMembersSidebar(members);
    } catch (e) {}
}

function renderMembersPanel(members) {
    const panel = document.getElementById('members-panel-list');
    const online  = members.filter(function(m) { return m.online; });
    const offline = members.filter(function(m) { return !m.online; });
    panel.innerHTML = '';
    if (online.length) {
        panel.innerHTML += '<div class="members-group-label">ONLINE — ' + online.length + '</div>';
        online.forEach(function(m) { panel.appendChild(makeMemberEl(m)); });
    }
    if (offline.length) {
        panel.innerHTML += '<div class="members-group-label" style="margin-top:12px">OFFLINE — ' + offline.length + '</div>';
        offline.forEach(function(m) { panel.appendChild(makeMemberEl(m)); });
    }
}

function renderMembersSidebar(members) {
    const el = document.getElementById('member-list-sidebar');
    el.innerHTML = '';
    members.slice(0, 8).forEach(function(m) {
        const div = document.createElement('div');
        div.className = 'dm-item';
        div.innerHTML = '<div class="dm-avatar ' + (m.online ? 'online' : '') + '" style="background:' + m.avatarColor + '">' +
            m.username[0].toUpperCase() + '</div><span class="dm-name">' + m.username + '</span>';
        div.onclick = function() { openDm(m); };
        el.appendChild(div);
    });
}

function makeMemberEl(m) {
    const div = document.createElement('div');
    div.className = 'member-item';
    div.innerHTML = '<div class="member-ava ' + (m.online ? 'online' : 'offline') + '" style="background:' + m.avatarColor + '">' +
        m.username[0].toUpperCase() + '</div>' +
        '<div><div class="member-name">' + m.username + '</div>' +
        '<div class="role-tag role-' + m.role + '" style="margin-top:2px">' + m.role.toLowerCase() + '</div></div>';
    div.onclick = function() { openDm(m); };
    return div;
}

// ═══ DIRECT MESSAGES ═══
async function loadUsers() {
    try {
        const res = await api('/api/chat/users');
        if (!res.ok) return;
        allUsers = await res.json();
        renderDmList();
    } catch (e) {}
}

function renderDmList() {
    const list = document.getElementById('dm-list');
    list.innerHTML = '';
    allUsers.slice(0, 12).forEach(function(u) {
        const div = document.createElement('div');
        div.className = 'dm-item';
        div.innerHTML = '<div class="dm-avatar ' + (u.online ? 'online' : '') + '" style="background:' + u.avatarColor + '">' +
            u.username[0].toUpperCase() + '</div><span class="dm-name">' + u.username + '</span>';
        div.onclick = function() { openDm(u); };
        list.appendChild(div);
    });
}

async function openDm(user) {
    activeDmUser = user;
    activeReef = null;
    activeChannel = null;
    lastSenderId = null; lastMsgTime = null;

    document.getElementById('ch-prefix').textContent = '@';
    document.getElementById('ch-name').textContent = user.username;
    document.getElementById('msg-input').placeholder = 'Message @' + user.username;
    document.getElementById('sidebar-code-btn').style.display = 'none';
    document.getElementById('members-panel').style.display = 'none';

    clearMessages();
    showChatView();
    subDm(user.id);

    try {
        const res = await api('/api/chat/dm/' + user.id);
        if (!res.ok) return;
        const msgs = await res.json();
        lastSenderId = null; lastMsgTime = null;
        msgs.forEach(function(m) { appendMessage(m, true); });
        scrollBottom();
    } catch (e) {}

    document.getElementById('heat-badge').className = 'heat-badge';
}

// ═══ SEND MESSAGE ═══
// Uses REST to save + broadcast, then echoes locally immediately.
// WebSocket subscription picks up messages from OTHER users in real time.
async function sendMsg() {
    const input = document.getElementById('msg-input');
    const content = input.value.trim();
    if (!content) return;

    // Clear input and echo immediately so it feels instant
    input.value = '';
    input.style.height = 'auto';

    const fakeMsg = {
        content: content,
        senderId: ME.userId,
        senderUsername: ME.username,
        senderAvatarColor: ME.avatarColor,
        senderRole: ME.role,
        timestamp: new Date().toISOString()
    };
    appendMessage(fakeMsg, false);

    try {
        if (activeDmUser) {
            await api('/api/chat/dm/' + activeDmUser.id, 'POST', { content: content });
        } else if (activeReef && activeChannel) {
            await api('/api/chat/reef/' + activeReef.id + '/' + activeChannel, 'POST', { content: content });
        }
    } catch (e) {
        console.error('Failed to send message:', e);
    }
}

function handleKey(e) {
    if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); sendMsg(); }
}
function autoResize(el) {
    el.style.height = 'auto';
    el.style.height = Math.min(el.scrollHeight, 120) + 'px';
}

// ═══ MESSAGE RENDERING ═══
function appendMessage(msg, isHistory) {
    const container = document.getElementById('messages');
    const welcome = container.querySelector('.msg-welcome');
    if (welcome) welcome.remove();

    const ts = new Date(msg.timestamp);
    const isContinued = lastSenderId === msg.senderId &&
        lastMsgTime && (ts - lastMsgTime) < 5 * 60 * 1000;

    const group = document.createElement('div');
    group.className = 'msg-group' + (isContinued ? ' continued' : '');

    const ava = document.createElement('div');
    ava.className = 'msg-ava';
    ava.style.background = msg.senderAvatarColor || '#ff6b4a';
    ava.textContent = (msg.senderUsername || '?')[0].toUpperCase();

    const body = document.createElement('div');
    body.className = 'msg-body';

    if (!isContinued) {
        const meta = document.createElement('div');
        meta.className = 'msg-meta';
        const role = msg.senderRole || 'EXPLORER';
        meta.innerHTML = '<span class="msg-author">' + (msg.senderUsername || 'Unknown') + '</span>' +
            '<span class="role-tag role-' + role + '">' + role.toLowerCase() + '</span>' +
            '<span class="msg-time">' + fmtTime(ts) + '</span>';
        body.appendChild(meta);
    }

    const text = document.createElement('div');
    text.className = 'msg-text';
    text.textContent = msg.content;
    body.appendChild(text);

    group.appendChild(ava);
    group.appendChild(body);
    container.appendChild(group);

    lastSenderId = msg.senderId;
    lastMsgTime = ts;

    if (!isHistory) scrollBottom();
}

function appendSystemMsg(text) {
    const div = document.createElement('div');
    div.className = 'system-msg';
    div.textContent = '— ' + text;
    document.getElementById('messages').appendChild(div);
    scrollBottom();
    lastSenderId = null;
}

function clearMessages() {
    const c = document.getElementById('messages');
    const emoji = activeReef ? activeReef.iconEmoji : '💬';
    const title = activeDmUser ? '@' + activeDmUser.username : '#' + (activeChannel || 'general');
    const sub   = activeDmUser ? 'Start a private conversation.' : 'The beginning of this channel. Say something!';
    c.innerHTML = '<div class="msg-welcome"><div class="welcome-emoji">' + emoji + '</div>' +
        '<h3>' + title + '</h3><p>' + sub + '</p></div>';
    lastSenderId = null; lastMsgTime = null;
}

function scrollBottom() {
    const c = document.getElementById('messages');
    c.scrollTop = c.scrollHeight;
}

// ═══ HEAT SYSTEM ═══
function updateHeatBadge(score) {
    const badge = document.getElementById('heat-badge');
    badge.className = 'heat-badge ' + heatBadgeClass(score);
    badge.title = 'Activity: ' + Math.round(score) + '%';
}
function heatBadgeClass(score) {
    if (score >= 80) return 'heat-hot';
    if (score >= 50) return 'heat-high';
    if (score >= 20) return 'heat-med';
    return '';
}
function updateChannelHeat(channel, score) {
    const dot = document.getElementById('ch-heat-' + channel);
    if (!dot) return;
    if (score >= 80)      dot.className = 'channel-heat heat-3';
    else if (score >= 50) dot.className = 'channel-heat heat-2';
    else if (score >= 20) dot.className = 'channel-heat heat-1';
    else                  dot.className = 'channel-heat heat-0';
}

// ═══ CREATE / JOIN REEF ═══
function openJoinModal()   { document.getElementById('join-modal').classList.remove('hidden'); }
function openCreateModal() { document.getElementById('create-modal').classList.remove('hidden'); }
function closeModal(id)    { document.getElementById(id).classList.add('hidden'); }

function formatCode(input) {
    let v = input.value.toUpperCase().replace(/[^A-Z0-9]/g, '');
    if (v.length > 4) v = v.slice(0,4) + '-' + v.slice(4,8);
    input.value = v;
}

async function joinReef() {
    clearErr('join-err');
    const code = document.getElementById('join-code').value.trim();
    if (!code) return showErr('join-err', 'Enter a reef code.');
    try {
        const res = await api('/api/reefs/join', 'POST', { code: code });
        const data = await res.json();
        if (!res.ok) return showErr('join-err', data.message || 'Invalid code.');
        closeModal('join-modal');
        document.getElementById('join-code').value = '';
        myReefs.push(data);
        renderReefStrip();
        openReef(data);
    } catch (e) { showErr('join-err', 'Network error.'); }
}

async function createReef() {
    clearErr('create-err');
    const name  = document.getElementById('cr-name').value.trim();
    const desc  = document.getElementById('cr-desc').value.trim();
    const emoji = document.getElementById('cr-emoji').value.trim() || '🪸';
    const color = document.getElementById('cr-color').value;
    const pub   = document.getElementById('cr-public').checked;
    if (!name) return showErr('create-err', 'Give your reef a name.');
    try {
        const res = await api('/api/reefs/create', 'POST',
            { name: name, description: desc, emoji: emoji, bannerColor: color, isPublic: pub });
        const data = await res.json();
        if (!res.ok) return showErr('create-err', data.message || 'Could not create reef.');
        closeModal('create-modal');
        ['cr-name','cr-desc','cr-emoji'].forEach(function(id) { document.getElementById(id).value = ''; });
        myReefs.push(data);
        renderReefStrip();
        openReef(data);
    } catch (e) { showErr('create-err', 'Network error.'); }
}

function copyJoinCode() {
    if (!activeReef) return;
    navigator.clipboard.writeText(activeReef.joinCode).then(function() {
        const btn = document.getElementById('sidebar-code-btn');
        btn.textContent = '✅';
        setTimeout(function() { btn.textContent = '🔗'; }, 2000);
    });
}

// ═══ HOME VIEW ═══
function showHome() {
    activeReef = null; activeDmUser = null; activeChannel = null;
    document.getElementById('home-view').classList.remove('hidden');
    document.getElementById('chat-view').classList.add('hidden');
    document.getElementById('members-panel').style.display = 'none';
    document.getElementById('home-sidebar').classList.remove('hidden');
    document.getElementById('reef-sidebar').classList.add('hidden');
    document.getElementById('sidebar-reef-name').textContent = '🌊 Coral Space';
    document.getElementById('sidebar-code-btn').style.display = 'none';
    document.querySelectorAll('.reef-icon').forEach(function(e) { e.classList.remove('active'); });
    document.querySelectorAll('.reef-home-btn').forEach(function(e) { e.classList.add('active'); });
    loadPublicReefs();
    loadUsers();
    renderHomeStats();
}

async function loadPublicReefs() {
    try {
        const res = await api('/api/reefs/public');
        if (!res.ok) return;
        const reefs = await res.json();
        const list = document.getElementById('public-reef-list');
        list.innerHTML = '';
        reefs.forEach(function(r) {
            const div = document.createElement('div');
            div.className = 'public-reef-item';
            div.innerHTML = '<span class="pub-reef-icon">' + r.iconEmoji + '</span>' +
                '<span class="pub-reef-name">' + r.name + '</span>' +
                '<span class="pub-reef-count">' + r.memberCount + ' 👥</span>';
            div.onclick = function() {
                if (r.isMember) openReef(r);
                else { document.getElementById('join-code').value = r.joinCode; openJoinModal(); }
            };
            list.appendChild(div);
        });
    } catch (e) {}
}

function renderHomeStats() {
    const el = document.getElementById('home-stats');
    el.innerHTML = '<div class="stat-card"><div class="stat-num">' + myReefs.length + '</div><div class="stat-label">Your Reefs</div></div>' +
        '<div class="stat-card"><div class="stat-num">' + allUsers.filter(function(u){return u.online;}).length + '</div><div class="stat-label">Online Now</div></div>' +
        '<div class="stat-card"><div class="stat-num">30</div><div class="stat-label">Days History</div></div>';
}

// ═══ PROFILE ═══
function openProfileModal() {
    document.getElementById('pm-username').textContent = ME.username;
    document.getElementById('pm-bio').value = ME.bio || '';
    document.getElementById('pm-color').value = ME.avatarColor || '#ff6b4a';
    const ava = document.getElementById('pm-avatar');
    ava.textContent = ME.username[0].toUpperCase();
    ava.style.background = ME.avatarColor;
    const roleEl = document.getElementById('pm-role');
    roleEl.textContent = ME.role;
    roleEl.className = 'role-badge role-' + ME.role;
    document.getElementById('profile-modal').classList.remove('hidden');
}
async function saveProfile() {
    ME.bio   = document.getElementById('pm-bio').value.trim();
    ME.avatarColor = document.getElementById('pm-color').value;
    localStorage.setItem('cs_user', JSON.stringify(ME));
    renderMyAvatar();
    closeModal('profile-modal');
}

// ═══ UI HELPERS ═══
function renderMyAvatar() {
    const letter = ME.username[0].toUpperCase();
    const color  = ME.avatarColor;
    const strip  = document.getElementById('strip-avatar');
    strip.textContent = letter; strip.style.background = color;
    const ub = document.getElementById('ub-avatar');
    ub.textContent = letter; ub.style.background = color;
    document.getElementById('ub-name').textContent = ME.username;
    const roleEl = document.getElementById('ub-role');
    roleEl.textContent = ME.role;
    roleEl.className = 'user-bar-role role-tag role-' + ME.role;
}

function showChatView() {
    document.getElementById('home-view').classList.add('hidden');
    const cv = document.getElementById('chat-view');
    cv.classList.remove('hidden');
    cv.style.display = 'flex';
    document.getElementById('members-panel').style.display = activeReef ? '' : 'none';
}

function fmtTime(date) {
    const now = new Date();
    const isToday = date.toDateString() === now.toDateString();
    if (isToday) return date.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
    return date.toLocaleDateString([], { month: 'short', day: 'numeric' }) + ' ' +
           date.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
}

// ═══ API ═══
function api(url, method, body) {
    method = method || 'GET';
    const opts = { method: method, headers: { 'Content-Type': 'application/json' } };
    if (TOKEN) opts.headers['Authorization'] = 'Bearer ' + TOKEN;
    if (body)  opts.body = JSON.stringify(body);
    return fetch(API + url, opts);
}

// ═══ REFRESH LOOP ═══
setInterval(function() {
    if (!ME) return;
    loadUsers();
    if (activeReef) loadReefMembers(activeReef.id);
}, 30000);
