import { hasKernelSuBridge, runConfig } from "./bridge.js";

const $ = (selector) => document.querySelector(selector);
const targetList = $("#target-list");
const targetLoading = $("#targets-loading");
const emptyState = $("#empty-state");
const enabledCount = $("#enabled-count");
const refreshTargetsButton = $("#refresh-targets");
const diagnostics = $("#diagnostics");
const deviceLog = $("#device-log");
const refreshLogButton = $("#refresh-log");
const toast = $("#toast");

let toastTimer = 0;
let deviceLogLoading = false;
let lastCommandFailure = "";

async function configCommand(operation, ...args) {
  const result = await runConfig(operation, ...args);
  if (Number(result.errno) !== 0) {
    lastCommandFailure = `${operation}: exit ${Number(result.errno)}`;
    throw new Error("配置操作失败");
  }
  return result.stdout;
}

function showToast(message, isError = false) {
  clearTimeout(toastTimer);
  toast.textContent = message;
  toast.classList.toggle("error", isError);
  toast.classList.add("visible");
  toastTimer = setTimeout(
    () => toast.classList.remove("visible"),
    isError ? 8000 : 2800,
  );
}

async function loadDeviceLog() {
  if (deviceLogLoading) return;
  deviceLogLoading = true;
  refreshLogButton.disabled = true;
  try {
    deviceLog.textContent = (await configCommand("log")).trim() || "暂无模块日志";
  } catch (_) {
    deviceLog.textContent = lastCommandFailure || "无法读取模块日志";
  } finally {
    refreshLogButton.disabled = false;
    deviceLogLoading = false;
  }
}

async function showCommandFailure(error, fallback) {
  const message = error?.message || fallback;
  showToast(`${message}，详见 WebUI 日志`, true);
  diagnostics.open = true;
  await loadDeviceLog();
}

function parseTargets(stdout) {
  return stdout
    .split("\n")
    .map((line) => line.trim())
    .filter(Boolean)
    .map((line) => {
      const [userId, packageName, enabled] = line.split("\t");
      return { userId, packageName, enabled };
    })
    .filter(
      (entry) =>
        /^\d+$/.test(entry.userId) &&
        entry.packageName &&
        (entry.enabled === "0" || entry.enabled === "1"),
    )
    .map((entry) => ({ ...entry, enabled: entry.enabled === "1" }));
}

function createTargetRow(entry) {
  const row = document.createElement("article");
  row.className = "target-row";

  const main = document.createElement("div");
  main.className = "target-main";
  const packageName = document.createElement("div");
  packageName.className = "package-name";
  packageName.textContent = entry.packageName;
  packageName.title = entry.packageName;
  const userName = document.createElement("div");
  userName.className = "user-name";
  userName.textContent = "Android 用户 " + entry.userId;
  main.append(packageName, userName);

  const label = document.createElement("label");
  label.className = "switch";
  label.title = entry.enabled ? "已启用" : "已关闭";
  const toggle = document.createElement("input");
  toggle.type = "checkbox";
  toggle.checked = entry.enabled;
  toggle.setAttribute("role", "switch");
  toggle.setAttribute(
    "aria-label",
    entry.packageName + "，Android 用户 " + entry.userId,
  );
  const track = document.createElement("span");
  track.className = "switch-track";
  label.append(toggle, track);

  toggle.addEventListener("change", async () => {
    const requested = toggle.checked;
    toggle.disabled = true;
    try {
      await configCommand(
        "set",
        entry.userId,
        entry.packageName,
        requested ? "1" : "0",
      );
      label.title = requested ? "已启用" : "已关闭";
      showToast(requested ? "已启用，下次启动生效" : "已关闭，下次启动生效");
      await loadTargets();
    } catch (error) {
      toggle.checked = !requested;
      await showCommandFailure(error, "更新失败");
    } finally {
      toggle.disabled = false;
    }
  });

  row.append(main, label);
  return row;
}

function renderTargets(targets) {
  targetList.replaceChildren(...targets.map(createTargetRow));
  targetList.hidden = targets.length === 0;
  emptyState.hidden = targets.length !== 0;
  enabledCount.textContent = String(
    targets.filter((entry) => entry.enabled).length,
  );
}

async function loadTargets() {
  targetLoading.hidden = false;
  targetList.hidden = true;
  emptyState.hidden = true;
  try {
    renderTargets(parseTargets(await configCommand("list")));
    return true;
  } catch (error) {
    renderTargets([]);
    await showCommandFailure(error, "无法读取目标");
    return false;
  } finally {
    targetLoading.hidden = true;
  }
}

async function refreshTargets() {
  refreshTargetsButton.disabled = true;
  try {
    await configCommand("refresh");
    if (await loadTargets()) {
      showToast("已重新扫描微信应用");
    }
  } catch (error) {
    await showCommandFailure(error, "刷新失败");
  } finally {
    refreshTargetsButton.disabled = false;
  }
}

refreshTargetsButton.addEventListener("click", refreshTargets);
refreshLogButton.addEventListener("click", loadDeviceLog);
diagnostics.addEventListener("toggle", () => {
  if (diagnostics.open) loadDeviceLog();
});

if (!hasKernelSuBridge()) {
  targetLoading.textContent = "请在 KernelSU 管理器中打开此页面";
  refreshTargetsButton.disabled = true;
} else {
  void refreshTargets();
}
