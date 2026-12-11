const $ = (id) => document.getElementById(id);
const diagnostics = [
  ["ESP32 Controller & Serial Link", "LINK OK"],
  ["DHT22 Climate Sensor · GPIO 15", "READY"],
  ["MQ Gas Sensor · GPIO 34 / ADC", "ONLINE"],
  ["Door Magnetic Sensor · GPIO 4", "ARMED"],
  ["Green LED · GPIO 2 & Buzzer · GPIO 18", "VERIFIED"]
];

const state = {
  temperature: 4.2,
  humidity: 48,
  gas: 320,
  baseTemperature: 4,
  baseHumidity: 48,
  baseGas: 320,
  doorOpen: false,
  doorOpenedAt: 0,
  history: [],
  log: []
};

function clamp(value, min, max) {
  return Math.min(max, Math.max(min, value));
}

function timeString() {
  return new Date().toLocaleTimeString("en-GB", { hour12: false });
}

function addLog(lines) {
  state.log.push(...lines);
  state.log = state.log.slice(-100);
  $("serial-log").textContent = state.log.join("\n");
  $("serial-log").scrollTop = $("serial-log").scrollHeight;
}

function updateMeter(id, percentage, tone) {
  const bar = $(id);
  bar.style.width = `${clamp(percentage, 0, 100)}%`;
  bar.className = `meter-${tone}`;
}

function updateChart() {
  const values = state.history;
  const points = values.map((value, index) => {
    const x = values.length < 2 ? 700 : index * 700 / (values.length - 1);
    const y = 170 - clamp(value, 0, 12) / 12 * 150;
    return [x, y];
  });
  const line = points.map(([x, y], index) => `${index ? "L" : "M"}${x.toFixed(1)} ${y.toFixed(1)}`).join(" ");
  $("chart-line").setAttribute("d", line);
  $("chart-area").setAttribute("d", points.length ? `${line} L700 170 L0 170 Z` : "");
  const last = points[points.length - 1] || [700, 120];
  $("chart-point").setAttribute("cx", last[0]);
  $("chart-point").setAttribute("cy", last[1]);
}

function updateDashboard() {
  const tempTone = state.temperature > 10 ? "amber" : "cyan";
  $("temperature").textContent = `${state.temperature.toFixed(1)} °C`;
  $("temperature").className = `metric-value ${tempTone}`;
  updateMeter("temperature-meter", state.temperature / 50 * 100, tempTone);

  $("humidity").textContent = `${state.humidity.toFixed(1)} %`;
  updateMeter("humidity-meter", state.humidity, "blue");

  const gasTone = state.gas >= 1800 ? "red" : state.gas >= 900 ? "amber" : "green";
  const gasStatus = state.gas >= 1800 ? "HIGH GAS!" : state.gas >= 900 ? "ELEVATED" : "AIR CLEAN";
  $("gas-level").textContent = String(state.gas);
  $("gas-level").className = `metric-value ${gasTone}`;
  $("gas-status").textContent = gasStatus;
  updateMeter("gas-meter", state.gas / 4095 * 100, gasTone);

  const openSeconds = state.doorOpen ? Math.floor((Date.now() - state.doorOpenedAt) / 1000) : 0;
  const alarm = state.doorOpen && openSeconds >= 10;
  const led = state.doorOpen && !alarm;
  const buzzer = alarm;

  $("door-value").textContent = state.doorOpen ? `OPEN (${openSeconds}s)` : "CLOSED";
  $("door-value").className = `metric-value ${alarm ? "red" : state.doorOpen ? "amber" : "green"}`;
  $("door-detail").textContent = state.doorOpen ? (alarm ? "ALARM ACTIVE" : `Open ${openSeconds} / 10 sec`) : "Secured";
  updateMeter("door-meter", Math.min(openSeconds, 10) * 10, alarm ? "red" : "green");

  $("led-state").classList.toggle("active-green", led);
  $("buzzer-state").classList.toggle("active-red", buzzer);
  $("led-state").querySelector(".led").classList.toggle("on", led);
  $("buzzer-state").querySelector(".led").classList.toggle("on", buzzer);
  $("led-level").textContent = led ? "[HIGH]" : "[LOW]";
  $("buzzer-level").textContent = buzzer ? "[HIGH]" : "[LOW]";

  const banner = $("alarm-banner");
  const systemState = $("system-state");
  banner.classList.toggle("alarm", alarm);
  banner.classList.toggle("warning", state.doorOpen && !alarm);
  systemState.classList.toggle("alarm", alarm);
  if (alarm) {
    banner.textContent = "ALARM: DOOR OPEN MORE THAN 10 SECONDS · BUZZER GPIO 18 ACTIVE";
    systemState.textContent = "ALARM ACTIVE";
  } else if (state.doorOpen) {
    banner.textContent = "DOOR OPEN < 10s · GREEN LED GPIO 2 HIGH";
    systemState.textContent = "DOOR OPEN";
  } else {
    banner.textContent = "SYSTEM NORMAL — DOOR CLOSED, LED & BUZZER LOW";
    systemState.textContent = "SYSTEM NORMAL";
  }

  $("door-toggle").textContent = state.doorOpen ? "CLOSE DOOR" : "OPEN DOOR · TEST 10s ALARM";
  $("door-toggle").classList.toggle("open", state.doorOpen);
  $("last-update").textContent = timeString();
  state.history.push(state.temperature);
  state.history = state.history.slice(-36);
  updateChart();
}

function tick() {
  state.temperature = clamp(state.baseTemperature + (Math.random() - .5) * .25, 0, 45);
  state.humidity = clamp(state.baseHumidity + (Math.random() - .5) * .8, 5, 99);
  state.gas = clamp(Math.round(state.baseGas + (Math.random() - .5) * 18), 0, 4095);
  updateDashboard();

  const openSeconds = state.doorOpen ? Math.floor((Date.now() - state.doorOpenedAt) / 1000) : 0;
  const lines = [
    "================================",
    `Temperature: ${state.temperature.toFixed(2)} C`,
    `Humidity: ${state.humidity.toFixed(2)} %`,
    `Gas Level: ${state.gas}`,
    state.doorOpen ? "Door Status: OPEN" : "Door Status: CLOSED"
  ];
  if (state.doorOpen) {
    lines.push(openSeconds >= 10 ? "ALARM: Door Open More Than 10 Seconds" : `Open Time: ${openSeconds} sec`);
  }
  lines.push("================================");
  addLog([`[${timeString()}] TELEMETRY UPDATE`, ...lines]);
}

function setBaseValue(key, value, outputId) {
  state[key] = Number(value);
  $(outputId).value = value;
}

$("temp-control").addEventListener("input", (event) => setBaseValue("baseTemperature", event.target.value, "temp-output"));
$("humidity-control").addEventListener("input", (event) => setBaseValue("baseHumidity", event.target.value, "humidity-output"));
$("gas-control").addEventListener("input", (event) => setBaseValue("baseGas", event.target.value, "gas-output"));
$("door-toggle").addEventListener("click", () => {
  state.doorOpen = !state.doorOpen;
  state.doorOpenedAt = state.doorOpen ? Date.now() : 0;
  addLog([`[${timeString()}] Door sensor: ${state.doorOpen ? "OPEN" : "CLOSED"}`]);
  updateDashboard();
});

const overlay = $("intro-overlay");
let introTimer;
function replayStartup() {
  window.clearInterval(introTimer);
  overlay.hidden = false;
  $("diagnostics").innerHTML = diagnostics.map(([label, status]) =>
    `<div class="diagnostic-row"><span>${label}</span><strong>${status}</strong></div>`
  ).join("");
  const rows = [...$("diagnostics").children];
  const startedAt = Date.now();
  introTimer = window.setInterval(() => {
    const elapsed = Date.now() - startedAt;
    const progress = clamp(elapsed / 5200 * 100, 0, 100);
    $("intro-progress").style.width = `${progress}%`;
    $("intro-percent").textContent = `${Math.round(progress)}% · ${progress >= 100 ? "READY" : "RUNNING DIAGNOSTICS"}`;
    rows.forEach((row, index) => row.classList.toggle("done", progress >= (index + 1) * 20));
    if (progress >= 100) finishStartup();
  }, 50);
}

function finishStartup() {
  window.clearInterval(introTimer);
  overlay.hidden = true;
}

$("replay-intro").addEventListener("click", replayStartup);
$("skip-intro").addEventListener("click", finishStartup);

addLog(["MEDI TRACK AI STARTED [BROWSER SIMULATION]", `[${timeString()}] Waiting for sensor telemetry...`]);
tick();
window.setInterval(tick, 1000);
