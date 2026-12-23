import { defineConfig } from "cf/config";

export default defineConfig({
  worker: {
    name: "showvie-website",
    compatibilityDate: "2026-12-23",
    domains: ["showvie.ricardoamaral.dev"],
  },
});
