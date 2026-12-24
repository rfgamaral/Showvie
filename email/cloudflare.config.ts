import { bindings, defineConfig } from "cf/config";

export default defineConfig({
  worker: {
    name: "showvie-email",
    compatibilityDate: "2026-12-23",
    entrypoint: "./src/index.js",
    workersDev: false,
    env: {
      INBOX: bindings.kv(),
    },
  },
});
