// KernelSU WebUI API 3.x, vendored from the official `kernelsu` package.
// Keeping this small local module makes the installed module self-contained.
let callbackCounter = 0;

function callbackName(prefix) {
  return `${prefix}_callback_${Date.now()}_${callbackCounter++}`;
}

function exec(command) {
  return new Promise((resolve, reject) => {
    const name = callbackName("exec");
    window[name] = (errno, stdout, stderr) => {
      resolve({ errno, stdout: stdout || "", stderr: stderr || "" });
      delete window[name];
    };
    try {
      if (typeof globalThis.ksu?.exec !== "function") {
        throw new Error("ksu.exec is not available");
      }
      globalThis.ksu.exec(command, "{}", name);
    } catch (error) {
      delete window[name];
      reject(error);
    }
  });
}

const CONFIG = "/data/adb/modules/escareal_wechat/config.sh";

export function hasKernelSuBridge() {
  return typeof globalThis.ksu?.exec === "function";
}

export function runConfig(operation, ...args) {
  switch (operation) {
    case "list":
    case "refresh":
    case "log":
      if (args.length === 0) return exec(`/system/bin/sh ${CONFIG} ${operation}`);
      break;
    case "set": {
      const [userId, packageName, enabled] = args;
      if (
        args.length === 3 &&
        typeof userId === "string" && !/\s/.test(userId) &&
        typeof packageName === "string" && !/\s/.test(packageName) &&
        /^[0-9]{1,5}$/.test(userId) &&
        packageName === "com.tencent.mm" &&
        (enabled === "0" || enabled === "1")
      ) {
        return exec(`/system/bin/sh ${CONFIG} set ${userId} ${packageName} ${enabled}`);
      }
      break;
    }
  }
  return Promise.reject(new Error("无效的配置操作"));
}
