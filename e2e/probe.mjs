const base = 'http://localhost:8081';
async function get(path) {
  try {
    const r = await fetch(base + path);
    const t = await r.text();
    return r.status + ' ' + path + ' -> ' + t.slice(0, 140);
  } catch (e) {
    return path + ' ERR ' + e.message;
  }
}
console.log(await get('/api/plugin/sdtd/info'));
console.log(await get('/api/plugin/sdtd/players/bans'));
console.log(await get('/api/plugin/sdtd/wallets'));
console.log(await get('/api/standalone/instances'));
console.log(await get('/ui/'));
