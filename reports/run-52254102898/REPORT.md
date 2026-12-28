# Emulator test run 52254102898

- label: cashier-maestro-discovery
- apk: https://raw.githubusercontent.com/eldabaa015-cpu/eldabaa-ci/main/apks/cashier-4.30.45.apk
- sha256: 32994961cec9cc0d67924cc01891b2ea04f50cddd6ecdb9866347e78f5e93242
- package: com.eldabaa.cashier
- minSdk: 21 · targetSdk: 37
- matrix: api [30,33,34,35,36] x shard [1,2,3,4] = 20 jobs

| api | shard | check | result | evidence |
|-----|-------|-------|--------|----------|
| 30 | 1 | maestro | SKIP |  |
| 33 | 1 | maestro-install | PASS | ![maestro-install](artifacts/evidence-api33-shard1/s0-installed.png) |
| 33 | 1 | maestro-flow | PASS | ![maestro-flow](artifacts/evidence-api33-shard1/maestro-final.png) |
| 34 | 1 | maestro | SKIP |  |
| 35 | 1 | maestro | SKIP |  |
| 36 | 1 | maestro | SKIP |  |

Screenshots and logs are committed under `reports/run-52254102898/artifacts/`.
