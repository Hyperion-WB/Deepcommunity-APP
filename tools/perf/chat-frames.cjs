#!/usr/bin/env node
'use strict';
// Read-only lab tool. No APK changes, network calls, chat text, logs, screenshots
// or serial numbers written. Only timing distributions leave the parser.
const { execFileSync } = require('node:child_process');

function frameRows(raw) {
  const rows = [];
  let window = '', section = false, cols = null;
  for (const line of raw.split(/\r?\n/)) {
    const t = line.trim();
    if (t.startsWith('Window:')) { window = t.slice(7).trim(); continue; }
    if (t === '---PROFILEDATA---') { section = !section; cols = null; continue; }
    if (!section) continue;
    const v = t.split(',');
    if (v[0] === 'Flags') { cols = Object.fromEntries(v.map((k, i) => [k.trim(), i])); continue; }
    if (!cols || v[cols.Flags] !== '0') continue;
    const ns = name => {
      const str = v[cols[name]];
      if (!str || !/^\d+$/.test(str)) return null;
      const n = BigInt(str);
      return n > 0n && n < 9223372036854775807n ? n : null;
    };
    const start = ns('IntendedVsync'), end = ns('FrameCompleted'), deadline = ns('FrameDeadline');
    if (!start || !end || end <= start) continue;
    rows.push({ window, start, end, deadline: deadline && deadline > start ? deadline : null });
  }
  return rows;
}

function sampler(before) {
  const historical = new Map();
  for (const row of frameRows(before))
    if (!historical.has(row.window) || row.start > historical.get(row.window)) historical.set(row.window, row.start);
  const frames = new Map();
  return {
    add(raw) {
      for (const r of frameRows(raw)) {
        if (r.start <= (historical.get(r.window) || 0n)) continue;
        frames.set(r.window + ':' + r.start, r);
      }
    },
    summary() {
      const all = Array.from(frames.values());
      const ms = all.map(r => Number(r.end - r.start) / 1e6).sort((a, b) => a - b);
      const percentile = n => ms.length ? Number(ms[Math.ceil(ms.length * n) - 1].toFixed(2)) : null;
      const known = all.filter(r => r.deadline !== null);
      return { sampledWindowFrames: ms.length, p50_ms: percentile(.5), p95_ms: percentile(.95),
        p99_ms: percentile(.99), max_ms: ms.length ? Number(ms[ms.length - 1].toFixed(2)) : null,
        framesWithPlatformDeadline: known.length,
        missedPlatformDeadline: known.length ? known.filter(r => r.end > r.deadline).length : null };
    }
  };
}

function selfTest() {
  const assert = require('node:assert/strict');
  const make = (rows, header = 'Flags,IntendedVsync,FrameDeadline,FrameCompleted,') =>
    'Window: test\n---PROFILEDATA---\n' + header + '\n' + rows.join('\n') + '\n---PROFILEDATA---';
  const before = make(['0,1000000,2000000,3000000,']);
  const fixture = make(['0,1000000,2000000,3000000,','0,4000000,7000000,6000000,',
    '0,8000000,9000000,11000000,','1,12000000,13000000,14000000,','0,15000000,16000000,0,',
    '0,17000000,18000000,9223372036854775807,']);
  const probe = sampler(before); probe.add(fixture); probe.add(fixture);
  assert.deepEqual(probe.summary(), { sampledWindowFrames:2, p50_ms:2, p95_ms:3, p99_ms:3, max_ms:3,
    framesWithPlatformDeadline:2, missedPlatformDeadline:1 });
  const old = sampler('');
  old.add(make(['0,300,1000300,'], 'Flags,IntendedVsync,FrameCompleted,'));
  assert.equal(old.summary().missedPlatformDeadline,null);
  assert.equal(sampler('').summary().p95_ms,null);
}

async function main(argv) {
  if (argv.includes('--self-test')) { selfTest(); console.log('frame parser: ok'); return; }
  const [scenario, length='12', variant='installed'] = argv;
  const allowed = ['chat-fling','chat-ime','landscape-split','tablet-split'];
  if (!allowed.includes(scenario) || !/^\d+$/.test(length) || +length < 3 || +length > 60 ||
      !['installed','preview'].includes(variant) || argv.length > 3)
    throw Error('Usage: node tools/perf/chat-frames.cjs chat-fling|chat-ime|landscape-split|tablet-split [3..60 seconds] [installed|preview]');
  const pkg = 'top.deepcommunity.app' + (variant === 'preview' ? '.preview' : '');
  const adb = (...args) => execFileSync('adb', args, { encoding:'utf8', timeout:8000,
    maxBuffer:8*1024*1024, stdio:['ignore','pipe','pipe'] }).trim();
  if (adb('get-state') !== 'device') throw Error('No authorized lab device.');
  const emulated = adb('shell','getprop','ro.kernel.qemu') === '1' ||
    adb('shell','getprop','ro.boot.qemu') === '1';
  const pid = () => adb('shell','pidof','-s',pkg);
  const expectedPid = pid();
  if (!expectedPid) throw Error('Open the app and navigate to the test conversation first.');
  const capture = () => adb('shell','dumpsys','gfxinfo',pkg,'framestats');
  const probe = sampler(capture());
  console.error('开始采样：请在已打开的测试会话执行本次操作。');
  const begin = Date.now(), until = begin + (+length * 1000);
  while (Date.now() < until) {
    await new Promise(resolve => setTimeout(resolve, Math.min(450, Math.max(0, until-Date.now()))));
    probe.add(capture());
  }
  if (pid() !== expectedPid) throw Error('App process changed; sample discarded.');
  const result = probe.summary();
  if (!result.sampledWindowFrames) throw Error('No complete new UI frames; no performance result.');
  console.log(JSON.stringify({ scenario, device: emulated ? 'emulator' : 'adb-device',
    elapsed_ms: Date.now()-begin, ...result }, null, 2));
}

module.exports = { frameRows, sampler, selfTest, main };
if (require.main === module) main(process.argv.slice(2)).catch(e => {
  // An ADB error might include raw process output: never print it.
  console.error(e.code || e.cmd || 'status' in e ? 'ADB sample unavailable; no valid result.' : e.message);
  process.exitCode = 1;
});
