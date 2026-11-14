// End-to-end check through the gateway: auth, follow, post, feed, like, comment,
// live notification + DM over STOMP WebSocket.
// Usage: node scripts/e2e.mjs [baseUrl]   (default http://localhost:8080 = gateway)
const BASE = process.argv[2] ?? 'http://localhost:8080';
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const suffix = Date.now().toString(36);
let failures = 0;
const check = (ok, msg) => { console.log(`${ok ? 'PASS' : 'FAIL'}  ${msg}`); if (!ok) failures++; };

async function call(method, path, { token, body, cookie } = {}) {
  const headers = { 'Content-Type': 'application/json' };
  if (token) headers.Authorization = `Bearer ${token}`;
  if (cookie) headers.Cookie = cookie;
  const res = await fetch(BASE + path, { method, headers, body: body ? JSON.stringify(body) : undefined });
  const text = await res.text();
  let json = null;
  try { json = text ? JSON.parse(text) : null; } catch {}
  return { status: res.status, json, text, setCookie: res.headers.get('set-cookie') };
}

async function register(name) {
  const r = await call('POST', '/api/auth/register', {
    body: { username: `${name}_${suffix}`, email: `${name}_${suffix}@example.com`, password: 'password123', displayName: name },
  });
  check(r.status === 201, `register ${name} -> ${r.status} ${r.status !== 201 ? r.text : ''}`);
  return { id: r.json.user.id, token: r.json.accessToken, cookie: r.setCookie.split(';')[0] };
}

// Minimal STOMP client over the built-in WebSocket
function stomp(token) {
  const ws = new WebSocket(BASE.replace(/^http/, 'ws') + '/ws', ['v12.stomp']);
  const frames = [];
  ws.onmessage = (e) => frames.push(String(e.data));
  const send = (cmd, headers, body = '') =>
    ws.send(`${cmd}\n${Object.entries(headers).map(([k, v]) => `${k}:${v}`).join('\n')}\n\n${body}\0`);
  const ready = new Promise((resolve, reject) => {
    ws.onopen = () => send('CONNECT', { 'accept-version': '1.2', host: 'localhost', Authorization: `Bearer ${token}` });
    ws.onerror = (e) => reject(new Error('ws error'));
    const t = setInterval(() => {
      if (frames.some((f) => f.startsWith('CONNECTED'))) { clearInterval(t); resolve(); }
      if (frames.some((f) => f.startsWith('ERROR'))) { clearInterval(t); reject(new Error(frames.join('|'))); }
    }, 50);
  });
  return { ws, frames, send, ready };
}

const alice = await register('alice');
const bob = await register('bob');

check((await call('GET', '/api/users/me')).status === 401, 'no token -> 401 at gateway');
const forged = await call('GET', '/api/users/me', { token: alice.token + 'x' });
check(forged.status === 401, 'tampered token -> 401');

// Bob listens on the WebSocket
const bobWs = stomp(bob.token);
await bobWs.ready;
bobWs.send('SUBSCRIBE', { id: 'n', destination: '/user/queue/notifications' });
bobWs.send('SUBSCRIBE', { id: 'm', destination: '/user/queue/messages' });
check(true, 'bob connected to /ws with STOMP');
await sleep(300);

check((await call('POST', `/api/users/${bob.id}/follow`, { token: alice.token })).status === 204, 'alice follows bob');
await sleep(2000); // let user.followed reach postservice

const post = await call('POST', '/api/posts', { token: bob.token, body: { text: 'Hello from bob!' } });
check(post.status === 201, `bob creates a post -> ${post.status} ${post.status !== 201 ? post.text : ''}`);
check(post.json?.author?.username === `bob_${suffix}`, 'post shows author from replicated user data');
await sleep(2000); // fan-out via post.created

const feed = await call('GET', '/api/feed', { token: alice.token });
check(feed.status === 200 && feed.json.items.some((p) => p.id === post.json.id), "bob's post is in alice's feed");

check((await call('POST', `/api/posts/${post.json.id}/like`, { token: alice.token })).status === 204, 'alice likes the post');
const comment = await call('POST', `/api/posts/${post.json.id}/comments`, { token: alice.token, body: { text: 'Nice post' } });
check(comment.status === 201, 'alice comments');
const reloaded = await call('GET', `/api/posts/${post.json.id}`, { token: alice.token });
check(reloaded.json.likeCount === 1 && reloaded.json.commentCount === 1 && reloaded.json.likedByMe, 'counters and likedByMe updated');

const dm = await call('POST', '/api/messages', { token: alice.token, body: { recipientId: bob.id, text: 'Hi bob' } });
check(dm.status === 201, `alice sends bob a DM -> ${dm.status} ${dm.status !== 201 ? dm.text : ''}`);
await sleep(2500);

const notes = await call('GET', '/api/notifications', { token: bob.token });
const types = (notes.json?.items ?? []).map((n) => n.type).sort().join(',');
check(types === 'COMMENT,FOLLOW,LIKE', `bob's notifications: ${types}`);
const unread = await call('GET', '/api/notifications/unread-count', { token: bob.token });
check(unread.json?.count === 3, `unread count = ${unread.json?.count}`);

const live = bobWs.frames.filter((f) => f.startsWith('MESSAGE'));
check(live.filter((f) => f.includes('/user/queue/notifications') || f.includes('"type"')).length >= 3, `live notifications pushed over WebSocket (${live.length} frames total)`);
check(live.some((f) => f.includes('Hi bob')), 'DM pushed live over WebSocket');

const convs = await call('GET', '/api/messages/conversations', { token: bob.token });
check(convs.json?.[0]?.unread === 1 && convs.json[0].other.id === alice.id, 'bob sees conversation with 1 unread');

// Refresh token rotation through the gateway
const r1 = await call('POST', '/api/auth/refresh', { cookie: alice.cookie });
check(r1.status === 200, 'refresh with cookie -> 200');
const r2 = await call('POST', '/api/auth/refresh', { cookie: alice.cookie });
check(r2.status === 401, 'reusing old refresh token -> 401');

check((await call('DELETE', `/api/posts/${post.json.id}`, { token: alice.token })).status === 403, "alice can't delete bob's post");

bobWs.ws.close();
console.log(failures === 0 ? '\nALL PASSED' : `\n${failures} FAILED`);
process.exit(failures ? 1 : 0);
