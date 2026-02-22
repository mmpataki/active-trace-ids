const form = document.getElementById("calc-form");
const leftInput = document.getElementById("left");
const operatorInput = document.getElementById("operator");
const rightInput = document.getElementById("right");
const traceBaseInput = document.getElementById("trace-base");
const flagLInput = document.getElementById("flag-l");
const flagDInput = document.getElementById("flag-d");
const tracePreview = document.getElementById("trace-preview");
const requestBox = document.getElementById("request-json");
const curlBox = document.getElementById("curl-preview");
const responseBox = document.getElementById("response-json");
const historyList = document.getElementById("history-list");
const newTraceButton = document.getElementById("new-trace");

function nextTraceBase() {
  if (window.crypto && typeof window.crypto.randomUUID === "function") {
    return window.crypto.randomUUID();
  }
  return String(Date.now());
}

function selectedFlags() {
  const flags = [];
  if (flagLInput.checked) flags.push("L");
  if (flagDInput.checked) flags.push("D");
  return flags;
}

function buildTraceId() {
  const base = traceBaseInput.value.trim();
  if (!base) return "";

  const flags = selectedFlags();
  if (flags.length === 0) return base;

  return `${base}-${flags.join("")}`;
}

function updateTracePreview() {
  tracePreview.textContent = buildTraceId() || "(empty)";
}

function addHistory(requestData, responseData) {
  const item = document.createElement("li");
  const ts = new Date().toLocaleTimeString();
  item.textContent = `${ts} | ${requestData.body.left} ${requestData.body.operator} ${requestData.body.right} | trace=${requestData.headers["X-Trace-Id"]} | result=${responseData.result}`;
  historyList.prepend(item);
}

async function submitCalculation(event) {
  event.preventDefault();

  const body = {
    left: Number(leftInput.value),
    right: Number(rightInput.value),
    operator: operatorInput.value
  };

  const traceId = buildTraceId();
  const requestData = {
    method: "POST",
    url: `${window.location.origin}/api/calculate`,
    headers: {
      "Content-Type": "application/json",
      "X-Trace-Id": traceId
    },
    body
  };

  requestBox.textContent = JSON.stringify(requestData, null, 2);

  const escapedBody = JSON.stringify(body).replace(/"/g, "\\\"");
  curlBox.textContent = `curl -X POST "${requestData.url}" -H "Content-Type: application/json" -H "X-Trace-Id: ${traceId}" -d "${escapedBody}"`;

  const response = await fetch("/api/calculate", {
    method: "POST",
    headers: requestData.headers,
    body: JSON.stringify(body)
  });

  const responseData = await response.json();
  responseBox.textContent = JSON.stringify({ status: response.status, body: responseData }, null, 2);

  if (response.ok) {
    addHistory(requestData, responseData);
  }
}

newTraceButton.addEventListener("click", () => {
  traceBaseInput.value = nextTraceBase();
  updateTracePreview();
});

traceBaseInput.addEventListener("input", updateTracePreview);
flagLInput.addEventListener("change", updateTracePreview);
flagDInput.addEventListener("change", updateTracePreview);
form.addEventListener("submit", submitCalculation);

traceBaseInput.value = nextTraceBase();
updateTracePreview();
