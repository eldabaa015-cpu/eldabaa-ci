# Emulator test run 52209582651

- label: oproom 1.5.0 vc7 loading-timeout
- apk: https://mold-chicken-physically-yarn.z1.trycloudflare.com/apk/oproom-1.5.0.apk
- sha256: f1c4fbc35269a3e5ff05c5d26e49956337d90a13463a2c347a235d355c4841b7
- package: com.eldabaa.oproom
- minSdk: 21 · targetSdk: 34
- matrix: api [30,33,34,35,36] x shard [1,2,3,4] = 20 jobs

| api | shard | check | result | evidence |
|-----|-------|-------|--------|----------|
| 30 | 1 | install | PASS | ![install](artifacts/evidence-api30-shard1/s0-installed.png) |
| 30 | 1 | cold-launch | PASS | ![cold-launch](artifacts/evidence-api30-shard1/s1-launch.png) |
| 30 | 1 | no-crash-on-launch | PASS | ![no-crash-on-launch](artifacts/evidence-api30-shard1/s1-launch.png) |
| 30 | 1 | foreground-after-30s | PASS | ![foreground-after-30s](artifacts/evidence-api30-shard1/s1-diag-30s.png) |
| 30 | 1 | first-screen-settled | PASS | ![first-screen-settled](artifacts/evidence-api30-shard1/s1-settled.png) |
| 30 | 1 | in-app-version-text | SKIP |  |
| 30 | 1 | soak-60s | PASS | ![soak-60s](artifacts/evidence-api30-shard1/s1-after-60s.png) |
| 30 | 1 | no-crash-after-60s | PASS | ![no-crash-after-60s](artifacts/evidence-api30-shard1/s1-after-60s.png) |
| 30 | 1 | page-hit-server | PASS | ![page-hit-server](artifacts/evidence-api30-shard1/s1-page-after-30s.png) |
| 30 | 1 | foreground-after-page | PASS | ![foreground-after-page](artifacts/evidence-api30-shard1/s1-page-after-30s.png) |
| 30 | 1 | foreground-after-server-died | PASS | ![foreground-after-server-died](artifacts/evidence-api30-shard1/s1-serverdied-30s.png) |
| 30 | 1 | page-loaded-before-kill | PASS | ![page-loaded-before-kill](artifacts/evidence-api30-shard1/s1-c-loaded.png) |
| 30 | 1 | error-screen-after-failed-refresh | PASS | ![error-screen-after-failed-refresh](artifacts/evidence-api30-shard1/s1-c-refresh-failed.png) |
| 30 | 1 | foreground-after-refresh-fails | PASS | ![foreground-after-refresh-fails](artifacts/evidence-api30-shard1/s1-c-refresh-failed.png) |
| 33 | 1 | install | PASS | ![install](artifacts/evidence-api33-shard1/s0-installed.png) |
| 33 | 1 | cold-launch | PASS | ![cold-launch](artifacts/evidence-api33-shard1/s1-launch.png) |
| 33 | 1 | no-crash-on-launch | PASS | ![no-crash-on-launch](artifacts/evidence-api33-shard1/s1-launch.png) |
| 33 | 1 | foreground-after-30s | PASS | ![foreground-after-30s](artifacts/evidence-api33-shard1/s1-diag-30s.png) |
| 33 | 1 | first-screen-settled | PASS | ![first-screen-settled](artifacts/evidence-api33-shard1/s1-settled.png) |
| 33 | 1 | in-app-version-text | SKIP |  |
| 33 | 1 | soak-60s | PASS | ![soak-60s](artifacts/evidence-api33-shard1/s1-after-60s.png) |
| 33 | 1 | no-crash-after-60s | PASS | ![no-crash-after-60s](artifacts/evidence-api33-shard1/s1-after-60s.png) |
| 33 | 1 | page-hit-server | PASS | ![page-hit-server](artifacts/evidence-api33-shard1/s1-page-after-30s.png) |
| 33 | 1 | foreground-after-page | PASS | ![foreground-after-page](artifacts/evidence-api33-shard1/s1-page-after-30s.png) |
| 33 | 1 | foreground-after-server-died | PASS | ![foreground-after-server-died](artifacts/evidence-api33-shard1/s1-serverdied-30s.png) |
| 33 | 1 | page-loaded-before-kill | PASS | ![page-loaded-before-kill](artifacts/evidence-api33-shard1/s1-c-loaded.png) |
| 33 | 1 | error-screen-after-failed-refresh | PASS | ![error-screen-after-failed-refresh](artifacts/evidence-api33-shard1/s1-c-refresh-failed.png) |
| 33 | 1 | foreground-after-refresh-fails | PASS | ![foreground-after-refresh-fails](artifacts/evidence-api33-shard1/s1-c-refresh-failed.png) |
| 34 | 1 | install | PASS | ![install](artifacts/evidence-api34-shard1/s0-installed.png) |
| 34 | 1 | cold-launch | PASS | ![cold-launch](artifacts/evidence-api34-shard1/s1-launch.png) |
| 34 | 1 | no-crash-on-launch | PASS | ![no-crash-on-launch](artifacts/evidence-api34-shard1/s1-launch.png) |
| 34 | 1 | foreground-after-30s | PASS | ![foreground-after-30s](artifacts/evidence-api34-shard1/s1-diag-30s.png) |
| 34 | 1 | first-screen-settled | PASS | ![first-screen-settled](artifacts/evidence-api34-shard1/s1-settled.png) |
| 34 | 1 | in-app-version-text | SKIP |  |
| 34 | 1 | soak-60s | PASS | ![soak-60s](artifacts/evidence-api34-shard1/s1-after-60s.png) |
| 34 | 1 | no-crash-after-60s | PASS | ![no-crash-after-60s](artifacts/evidence-api34-shard1/s1-after-60s.png) |
| 34 | 1 | page-hit-server | PASS | ![page-hit-server](artifacts/evidence-api34-shard1/s1-page-after-30s.png) |
| 34 | 1 | foreground-after-page | PASS | ![foreground-after-page](artifacts/evidence-api34-shard1/s1-page-after-30s.png) |
| 34 | 1 | foreground-after-server-died | PASS | ![foreground-after-server-died](artifacts/evidence-api34-shard1/s1-serverdied-30s.png) |
| 34 | 1 | page-loaded-before-kill | PASS | ![page-loaded-before-kill](artifacts/evidence-api34-shard1/s1-c-loaded.png) |
| 34 | 1 | error-screen-after-failed-refresh | PASS | ![error-screen-after-failed-refresh](artifacts/evidence-api34-shard1/s1-c-refresh-failed.png) |
| 34 | 1 | foreground-after-refresh-fails | PASS | ![foreground-after-refresh-fails](artifacts/evidence-api34-shard1/s1-c-refresh-failed.png) |
| 35 | 1 | install | PASS | ![install](artifacts/evidence-api35-shard1/s0-installed.png) |
| 35 | 1 | cold-launch | PASS | ![cold-launch](artifacts/evidence-api35-shard1/s1-launch.png) |
| 35 | 1 | no-crash-on-launch | PASS | ![no-crash-on-launch](artifacts/evidence-api35-shard1/s1-launch.png) |
| 35 | 1 | foreground-after-30s | PASS | ![foreground-after-30s](artifacts/evidence-api35-shard1/s1-diag-30s.png) |
| 35 | 1 | first-screen-settled | PASS | ![first-screen-settled](artifacts/evidence-api35-shard1/s1-settled.png) |
| 35 | 1 | in-app-version-text | SKIP |  |
| 35 | 1 | soak-60s | PASS | ![soak-60s](artifacts/evidence-api35-shard1/s1-after-60s.png) |
| 35 | 1 | no-crash-after-60s | PASS | ![no-crash-after-60s](artifacts/evidence-api35-shard1/s1-after-60s.png) |
| 35 | 1 | page-hit-server | PASS | ![page-hit-server](artifacts/evidence-api35-shard1/s1-page-after-30s.png) |
| 35 | 1 | foreground-after-page | PASS | ![foreground-after-page](artifacts/evidence-api35-shard1/s1-page-after-30s.png) |
| 35 | 1 | foreground-after-server-died | PASS | ![foreground-after-server-died](artifacts/evidence-api35-shard1/s1-serverdied-30s.png) |
| 35 | 1 | page-loaded-before-kill | PASS | ![page-loaded-before-kill](artifacts/evidence-api35-shard1/s1-c-loaded.png) |
| 35 | 1 | error-screen-after-failed-refresh | PASS | ![error-screen-after-failed-refresh](artifacts/evidence-api35-shard1/s1-c-refresh-failed.png) |
| 35 | 1 | foreground-after-refresh-fails | PASS | ![foreground-after-refresh-fails](artifacts/evidence-api35-shard1/s1-c-refresh-failed.png) |
| 36 | 1 | install | PASS | ![install](artifacts/evidence-api36-shard1/s0-installed.png) |
| 36 | 1 | cold-launch | PASS | ![cold-launch](artifacts/evidence-api36-shard1/s1-launch.png) |
| 36 | 1 | no-crash-on-launch | PASS | ![no-crash-on-launch](artifacts/evidence-api36-shard1/s1-launch.png) |
| 36 | 1 | foreground-after-30s | PASS | ![foreground-after-30s](artifacts/evidence-api36-shard1/s1-diag-30s.png) |
| 36 | 1 | first-screen-settled | PASS | ![first-screen-settled](artifacts/evidence-api36-shard1/s1-settled.png) |
| 36 | 1 | in-app-version-text | SKIP |  |
| 36 | 1 | soak-60s | PASS | ![soak-60s](artifacts/evidence-api36-shard1/s1-after-60s.png) |
| 36 | 1 | no-crash-after-60s | PASS | ![no-crash-after-60s](artifacts/evidence-api36-shard1/s1-after-60s.png) |
| 36 | 1 | page-hit-server | PASS | ![page-hit-server](artifacts/evidence-api36-shard1/s1-page-after-30s.png) |
| 36 | 1 | foreground-after-page | PASS | ![foreground-after-page](artifacts/evidence-api36-shard1/s1-page-after-30s.png) |
| 36 | 1 | foreground-after-server-died | PASS | ![foreground-after-server-died](artifacts/evidence-api36-shard1/s1-serverdied-30s.png) |
| 36 | 1 | page-loaded-before-kill | PASS | ![page-loaded-before-kill](artifacts/evidence-api36-shard1/s1-c-loaded.png) |
| 36 | 1 | error-screen-after-failed-refresh | PASS | ![error-screen-after-failed-refresh](artifacts/evidence-api36-shard1/s1-c-refresh-failed.png) |
| 36 | 1 | foreground-after-refresh-fails | PASS | ![foreground-after-refresh-fails](artifacts/evidence-api36-shard1/s1-c-refresh-failed.png) |

Screenshots and logs are committed under `reports/run-52209582651/artifacts/`.
