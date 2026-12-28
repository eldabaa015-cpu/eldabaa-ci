# Emulator test run 52296459647

- label: oproom-1.3.0-clean
- apk: https://github.com/eldabaa015-cpu/eldabaa-ci/releases/download/oproom-diag/oproom-1.3.0.apk
- sha256: 4ce58a04d4a7c7cb267f81c8a3eb5883f287edcd185dd24287bd43194c42c835
- package: com.eldabaa.oproom
- minSdk: 21 · targetSdk: 34
- matrix: api [30,33,34,35,36] x shard [1,2,3,4] = 20 jobs

| api | shard | check | result | evidence |
|-----|-------|-------|--------|----------|
| 30 | 1 | startup | SKIP |  |
| 33 | 1 | startup-cold-5x | PASS | ![startup-cold-5x](artifacts/evidence-api33-shard1/run5-t15.png) |
| 34 | 1 | startup | SKIP |  |
| 35 | 1 | startup | SKIP |  |
| 36 | 1 | startup | SKIP |  |

Screenshots and logs are committed under `reports/run-52296459647/artifacts/`.
