import {defineConfig} from "vite";
export default defineConfig({
  base:"./",
  server:{proxy:{
    "/api/monitor":"http://127.0.0.1:8082",
    "/api":"http://127.0.0.1:8081"
  }},
  build:{target:"es2022"}
});
