const targets = await (await fetch('http://127.0.0.1:9222/json')).json();
const page = targets.find((t) => t.type === 'page');
if (!page) throw new Error('No Chrome page target found');

const ws = new WebSocket(page.webSocketDebuggerUrl);
const pending = new Map();
const errors = [];
let seq = 0;

function send(method, params = {}) {
  return new Promise((resolve, reject) => {
    const id = ++seq;
    pending.set(id, { resolve, reject });
    ws.send(JSON.stringify({ id, method, params }));
  });
}

const opened = new Promise((resolve, reject) => {
  ws.onopen = resolve;
  ws.onerror = reject;
});

ws.onmessage = (event) => {
  const msg = JSON.parse(event.data);
  if (msg.id && pending.has(msg.id)) {
    const p = pending.get(msg.id);
    pending.delete(msg.id);
    if (msg.error) p.reject(new Error(JSON.stringify(msg.error)));
    else p.resolve(msg.result);
    return;
  }
  if (msg.method === 'Runtime.exceptionThrown') {
    errors.push(msg.params.exceptionDetails.exception?.description || msg.params.exceptionDetails.text);
  }
};

await opened;
await send('Page.enable');
await send('Runtime.enable');

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const BASE = 'http://127.0.0.1:4173/?smoke=' + Date.now() + '#';

async function evaluate(expression) {
  const r = await send('Runtime.evaluate', { expression, returnByValue: true, awaitPromise: true });
  if (r.exceptionDetails) throw new Error(r.exceptionDetails.exception?.description || r.exceptionDetails.text);
  return r.result.value;
}

async function clickText(text, selector = 'button') {
  const ok = await evaluate(`(() => {
    const el = [...document.querySelectorAll(${JSON.stringify(selector)})]
      .find((node) => (node.textContent || '').trim().includes(${JSON.stringify(text)}) && node.offsetParent !== null);
    if (!el) return false;
    el.click();
    return true;
  })()`);
  if (!ok) throw new Error(`找不到可点击元素: ${text}`);
  await sleep(500);
}

async function assertHash(expected, label) {
  const hash = await evaluate('location.hash');
  if (hash !== '#' + expected) throw new Error(`${label}: 期望 ${expected}，实际 ${hash}`);
  console.log(`PASS  ${label}  ->  ${hash}`);
}

async function go(path) {
  await evaluate(`location.hash = ${JSON.stringify('#' + path)}`);
  await sleep(900);
}

async function run() {
  await send('Emulation.setDeviceMetricsOverride', { width: 1440, height: 1000, deviceScaleFactor: 1, mobile: false });
  await send('Page.navigate', { url: BASE + '/' });
  await sleep(1600);

  await clickText('进入患者端');
  await assertHash('/patient/home', '入口进入患者端');

  await clickText('发起问诊');
  await assertHash('/patient/consult', '患者端发起问诊');

  await clickText('生成分析');
  await assertHash('/patient/result', '生成问诊建议');

  await clickText('提交医生复核');
  await sleep(300);
  await clickText('确认提交', '.modal .btn-primary');
  await sleep(900);
  await assertHash('/patient/history', '提交复核后进入记录');

  await go('/patient/health');
  await clickText('用药指导');
  const medicineText = await evaluate('document.body.innerText.includes("不给出个体化剂量")');
  if (!medicineText) throw new Error('用药指导页未展示安全提示');
  console.log('PASS  健康咨询切换用药指导');

  await go('/doctor/workbench');
  await assertHash('/doctor/workbench', '进入医生工作台');
  await clickText('接诊');
  await assertHash('/doctor/case', '医生接诊进入辅助诊断');

  await clickText('生成病历草稿');
  await assertHash('/doctor/record', '进入病历编辑');

  await clickText('保存病历并回复');
  await clickText('保存并回复');
  await sleep(1100);
  await assertHash('/doctor/workbench', '保存病历后回到工作台');

  await go('/admin/knowledge');
  await clickText('审核', '.table .btn');
  await sleep(300);
  await clickText('审核通过并发布', '.modal .btn-primary');
  const approved = await evaluate('document.body.innerText.includes("已发布")');
  if (!approved) throw new Error('知识审核后状态未更新');
  console.log('PASS  知识审核通过');

  await go('/admin/monitor');
  await clickText('演示模式', 'label');
  const demo = await evaluate('window.store.demoMode === true');
  if (!demo) throw new Error('演示模式开关未生效');
  console.log('PASS  演示模式开关');

  await go('/admin/dashboard');
  await clickText('30 天');
  const trend = await evaluate('document.body.innerText.includes("30 天")');
  if (!trend) throw new Error('看板时间范围切换失败');
  console.log('PASS  看板时间范围切换');

  if (errors.length) {
    console.error('浏览器异常:');
    errors.forEach((e) => console.error('  -', e));
    process.exitCode = 1;
  } else {
    console.log('全部点击链路通过，无浏览器异常');
  }
  ws.close();
}

run().catch((err) => {
  console.error('FAIL', err.message);
  if (errors.length) errors.forEach((e) => console.error('  -', e));
  ws.close();
  process.exitCode = 1;
});
