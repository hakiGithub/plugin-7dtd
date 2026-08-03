<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { api } from '@/api';
import { getInitialProps } from '@/utils/runtime';

const props = getInitialProps();
const instanceId = ref<number | undefined>(props.instanceId);
const tab = ref('players');
const error = ref('');
const loading = ref(false);

function setError(e: unknown) {
  error.value = (e as Error).message || String(e);
}
async function guard(fn: () => Promise<void>) {
  if (!instanceId.value) { error.value = '请先指定实例 ID'; return; }
  loading.value = true; error.value = '';
  try { await fn(); } catch (e) { setError(e); } finally { loading.value = false; }
}

// ---- 在线玩家 + 传送 ----
const players = ref<any[]>([]);
const tp = ref({ playerName: '', x: '', y: '', z: '' });
async function loadPlayers() { players.value = await api.listPlayers(instanceId.value!); }
async function doTeleport() {
  await guard(async () => {
    await api.teleport(
      instanceId.value!,
      tp.value.playerName,
      Number(tp.value.x) || 0,
      Number(tp.value.y) || 0,
      Number(tp.value.z) || 0,
    );
    alert('传送指令已发送');
  });
}

// ---- 封禁 ----
const bans = ref<any[]>([]);
const banForm = ref({ steamId: '', playerName: '', minutes: 0, reason: '', apply: true });
async function loadBans() { bans.value = await api.listBans(); }
async function createBan() {
  await guard(async () => {
    await api.createBan({
      instanceId: instanceId.value!,
      apply: banForm.value.apply,
      spec: {
        targetType: 'STEAM_ID',
        targetValue: banForm.value.steamId,
        playerName: banForm.value.playerName,
        reason: banForm.value.reason,
        durationSeconds: banForm.value.minutes * 60,
      },
    });
    banForm.value = { steamId: '', playerName: '', minutes: 0, reason: '', apply: true };
    await loadBans();
  });
}
async function delBan(name: string, unban: boolean) {
  await guard(async () => { await api.deleteBan(name, unban, instanceId.value!); await loadBans(); });
}

// ---- 白名单 ----
const whitelist = ref<any[]>([]);
const wlForm = ref({ steamId: '', playerName: '', addToServer: true });
async function loadWl() { whitelist.value = await api.listWhitelist(); }
async function createWl() {
  await guard(async () => {
    await api.createWhitelist({
      instanceId: instanceId.value!,
      apply: wlForm.value.addToServer,
      spec: {
        steamId: wlForm.value.steamId,
        playerName: wlForm.value.playerName,
        addedAt: Date.now(),
      },
    });
    wlForm.value = { steamId: '', playerName: '', addToServer: true };
    await loadWl();
  });
}
async function delWl(name: string, removeFromServer: boolean) {
  await guard(async () => { await api.deleteWhitelist(name, removeFromServer, instanceId.value!); await loadWl(); });
}

// ---- 事件 ----
const eventType = ref<'chat' | 'join-leave' | 'kill-death'>('chat');
const eventPlayer = ref('');
const eventLimit = ref(50);
const events = ref<any[]>([]);
async function loadEvents() {
  const params: Record<string, unknown> = { limit: eventLimit.value };
  if (eventPlayer.value) params.playerId = eventPlayer.value;
  const fn = eventType.value === 'chat' ? api.queryChat
    : eventType.value === 'join-leave' ? api.queryJoinLeave : api.queryKillDeath;
  events.value = await fn(instanceId.value!, params);
}

// ---- 指令 ----
const commands = ref<any[]>([]);
const cmdForm = ref({ commandName: '', displayName: '', commandType: 'TELEPORT', cost: 0, cooldownSeconds: 0, requiredPermissionLevel: 0, rconCommandTemplate: '', enabled: true });
async function loadCommands() { commands.value = await api.listCommands(); }
async function createCmd() {
  await guard(async () => {
    await api.createCommand({ ...cmdForm.value, name: cmdForm.value.commandName });
    cmdForm.value = { commandName: '', displayName: '', commandType: 'TELEPORT', cost: 0, cooldownSeconds: 0, requiredPermissionLevel: 0, rconCommandTemplate: '', enabled: true };
    await loadCommands();
  });
}
async function delCmd(name: string) {
  await guard(async () => { await api.deleteCommand(name); await loadCommands(); });
}

// ---- 钱包 ----
const wallets = ref<any[]>([]);
const walletForm = ref({ steamId: '', amount: 0 });
async function loadWallets() { wallets.value = await api.listWallets(); }
async function doDeposit() {
  await guard(async () => { await api.deposit(walletForm.value.steamId, walletForm.value.amount); walletForm.value = { steamId: '', amount: 0 }; await loadWallets(); });
}
async function doDeduct() {
  await guard(async () => { await api.deduct(walletForm.value.steamId, walletForm.value.amount); walletForm.value = { steamId: '', amount: 0 }; await loadWallets(); });
}

function refresh() {
  if (tab.value === 'players') guard(loadPlayers);
  else if (tab.value === 'bans') guard(loadBans);
  else if (tab.value === 'whitelist') guard(loadWl);
  else if (tab.value === 'events') guard(loadEvents);
  else if (tab.value === 'commands') guard(loadCommands);
  else if (tab.value === 'wallets') guard(loadWallets);
}

onMounted(() => { if (instanceId.value) refresh(); });
</script>

<template>
  <div class="ps">
    <h2>玩家统计 / 玩家管理</h2>
    <div class="row">
      <label>实例 ID</label>
      <input v-model.number="instanceId" type="number" @change="refresh" />
      <button @click="refresh" :disabled="loading">刷新</button>
    </div>
    <div v-if="error" class="alert alert-error">{{ error }}</div>

    <div class="tabs">
      <button :class="{active:tab==='players'}" @click="tab='players';refresh()">在线/传送</button>
      <button :class="{active:tab==='bans'}" @click="tab='bans';refresh()">封禁</button>
      <button :class="{active:tab==='whitelist'}" @click="tab='whitelist';refresh()">白名单</button>
      <button :class="{active:tab==='events'}" @click="tab='events';refresh()">事件日志</button>
      <button :class="{active:tab==='commands'}" @click="tab='commands';refresh()">指令配置</button>
      <button :class="{active:tab==='wallets'}" @click="tab='wallets';refresh()">钱包</button>
    </div>

    <!-- 在线 + 传送 -->
    <div v-if="tab==='players'">
      <table v-if="players.length"><thead><tr><th>玩家</th><th>SteamID</th><th>坐标</th></tr></thead>
        <tbody><tr v-for="(p,i) in players" :key="i"><td>{{ p.playerName }}</td><td>{{ p.steamId }}</td><td>{{ p.position || '—' }}</td></tr></tbody></table>
      <p v-else class="empty">无在线玩家或列表为空。</p>
      <div class="card">
        <h4>传送玩家</h4>
        <div class="row">
          <input v-model="tp.playerName" placeholder="玩家名" />
          <input v-model="tp.x" type="number" placeholder="X" />
          <input v-model="tp.y" type="number" placeholder="Y" />
          <input v-model="tp.z" type="number" placeholder="Z" />
          <button @click="doTeleport">发送 tele</button>
        </div>
      </div>
    </div>

    <!-- 封禁 -->
    <div v-else-if="tab==='bans'">
      <div class="card">
        <h4>新增封禁</h4>
        <div class="row">
          <input v-model="banForm.steamId" placeholder="SteamID" />
          <input v-model="banForm.playerName" placeholder="玩家名" />
          <input v-model.number="banForm.minutes" type="number" placeholder="分钟(0=永久)" />
          <input v-model="banForm.reason" placeholder="原因" />
          <label><input type="checkbox" v-model="banForm.apply" /> 同时应用</label>
          <button @click="createBan">添加</button>
        </div>
      </div>
      <table v-if="bans.length"><thead><tr><th>标识</th><th>玩家</th><th>原因</th><th>操作</th></tr></thead>
        <tbody><tr v-for="b in bans" :key="(b.name as string)"><td>{{ b.name }}</td><td>{{ b.spec?.playerName }}</td><td>{{ b.spec?.reason }}</td>
          <td><button class="mini" @click="delBan(b.name as string, false)">删除</button><button class="mini danger" @click="delBan(b.name as string, true)">解封</button></td></tr></tbody></table>
      <p v-else class="empty">无封禁记录。</p>
    </div>

    <!-- 白名单 -->
    <div v-else-if="tab==='whitelist'">
      <div class="card">
        <h4>新增白名单</h4>
        <div class="row">
          <input v-model="wlForm.steamId" placeholder="SteamID" />
          <input v-model="wlForm.playerName" placeholder="玩家名" />
          <label><input type="checkbox" v-model="wlForm.addToServer" /> 同时应用</label>
          <button @click="createWl">添加</button>
        </div>
      </div>
      <table v-if="whitelist.length"><thead><tr><th>标识</th><th>玩家</th><th>操作</th></tr></thead>
        <tbody><tr v-for="w in whitelist" :key="(w.name as string)"><td>{{ w.name }}</td><td>{{ w.spec?.playerName }}</td>
          <td><button class="mini" @click="delWl(w.name as string, false)">删除</button><button class="mini danger" @click="delWl(w.name as string, true)">移除</button></td></tr></tbody></table>
      <p v-else class="empty">无白名单记录。</p>
    </div>

    <!-- 事件 -->
    <div v-else-if="tab==='events'">
      <div class="row">
        <select v-model="eventType"><option value="chat">聊天</option><option value="join-leave">进出</option><option value="kill-death">击杀/死亡</option></select>
        <input v-model="eventPlayer" placeholder="玩家ID过滤(可选)" />
        <input v-model.number="eventLimit" type="number" placeholder="条数" />
        <button @click="loadEvents">查询</button>
      </div>
      <pre class="events">{{ events.length ? JSON.stringify(events, null, 2) : '无数据' }}</pre>
    </div>

    <!-- 指令 -->
    <div v-else-if="tab==='commands'">
      <div class="card">
        <h4>新增指令</h4>
        <div class="row">
          <input v-model="cmdForm.commandName" placeholder="指令名(无!) " />
          <input v-model="cmdForm.displayName" placeholder="显示名" />
          <input v-model="cmdForm.rconCommandTemplate" placeholder="RCON 模板 {playerId}" />
          <input v-model.number="cmdForm.cost" type="number" placeholder="花费" />
          <input v-model.number="cmdForm.cooldownSeconds" type="number" placeholder="冷却秒" />
          <button @click="createCmd">添加</button>
        </div>
      </div>
      <table v-if="commands.length"><thead><tr><th>指令</th><th>类型</th><th>花费</th><th>冷却</th><th>操作</th></tr></thead>
        <tbody><tr v-for="c in commands" :key="(c.name as string)"><td>{{ c.name }}</td><td>{{ c.spec?.commandType }}</td><td>{{ c.spec?.cost }}</td><td>{{ c.spec?.cooldownSeconds }}</td>
          <td><button class="mini danger" @click="delCmd(c.name as string)">删除</button></td></tr></tbody></table>
      <p v-else class="empty">无指令配置。</p>
    </div>

    <!-- 钱包 -->
    <div v-else-if="tab==='wallets'">
      <div class="card">
        <h4>充值 / 扣费</h4>
        <div class="row">
          <input v-model="walletForm.steamId" placeholder="SteamID" />
          <input v-model.number="walletForm.amount" type="number" placeholder="金额" />
          <button @click="doDeposit">充值</button>
          <button class="danger" @click="doDeduct">扣费</button>
        </div>
      </div>
      <table v-if="wallets.length"><thead><tr><th>SteamID</th><th>余额</th><th>累计充值</th><th>累计消费</th></tr></thead>
        <tbody><tr v-for="w in wallets" :key="(w.name as string)"><td>{{ w.name }}</td><td>{{ w.spec?.balance }}</td><td>{{ w.spec?.totalDeposited }}</td><td>{{ w.spec?.totalSpent }}</td></tr></tbody></table>
      <p v-else class="empty">无钱包记录。</p>
    </div>
  </div>
</template>

<style scoped>
.ps { max-width: 1000px; }
.row { display: flex; gap: 8px; align-items: center; margin-bottom: 12px; flex-wrap: wrap; }
.row label { width: auto; color: #ccc; }
.row input, .row select { padding: 8px 10px; background: #1e1e1e; border: 1px solid #333; color: #eee; border-radius: 6px; }
.tabs button { margin-right: 6px; padding: 6px 14px; background: #222; color: #ccc; border: 1px solid #333; border-radius: 6px; cursor: pointer; }
.tabs button.active { background: #2d7d46; color: #fff; }
.card { border: 1px solid #2a2a2a; border-radius: 8px; padding: 12px; margin: 12px 0; background: #161616; }
.card h4 { margin: 0 0 10px; color: #ccc; }
table { width: 100%; border-collapse: collapse; }
th, td { text-align: left; padding: 8px 10px; border-bottom: 1px solid #2a2a2a; font-size: 13px; }
th { color: #999; }
button { padding: 8px 14px; background: #2d7d46; color: #fff; border: none; border-radius: 6px; cursor: pointer; }
button.danger { background: #7d2d2d; }
button:disabled { opacity: 0.5; }
.mini { padding: 4px 10px; font-size: 12px; margin-right: 4px; }
.empty { color: #777; padding: 20px; text-align: center; }
.events { background: #111; border: 1px solid #333; border-radius: 6px; padding: 12px; color: #aef0ae; white-space: pre-wrap; max-height: 400px; overflow: auto; }
.alert-error { background: #2a1a1a; border: 1px solid #6b2a2a; color: #ffb4b4; padding: 8px 12px; border-radius: 6px; margin-bottom: 12px; }
</style>
