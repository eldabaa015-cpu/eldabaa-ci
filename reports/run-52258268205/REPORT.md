# Emulator test run 52258268205

- label: cashier-cold-start
- apk: https://raw.githubusercontent.com/eldabaa015-cpu/eldabaa-ci/main/apks/cashier-4.30.45.apk
- sha256: 32994961cec9cc0d67924cc01891b2ea04f50cddd6ecdb9866347e78f5e93242
- package: com.eldabaa.cashier
- minSdk: 21 · targetSdk: 37
- matrix: api [30,33,34,35,36] x shard [1,2,3,4] = 20 jobs

| api | shard | check | result | evidence |
|-----|-------|-------|--------|----------|
| 30 | 1 | startup | SKIP |  |
| 33 | 1 | startup-cold-5x | PASS | ![startup-cold-5x](artifacts/evidence-api33-shard1/start5-first.png) |
| 34 | 1 | startup | SKIP |  |
| 35 | 1 | startup | SKIP |  |
| 36 | 1 | startup | SKIP |  |

Screenshots and logs are committed under `reports/run-52258268205/artifacts/`.
