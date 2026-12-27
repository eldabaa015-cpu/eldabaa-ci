# Emulator test run 52030867743

- label: demo-apk
- apk: https://github.com/appium/android-apidemos/releases/download/v3.1.0/ApiDemos-debug.apk
- sha256: b13059630dfea8ec2828797911e4ce1893be3adac5cc9db61421434f7987f2d3
- package: io.appium.android.apis
- minSdk: 21 · targetSdk: 28
- matrix: api [30,33,34,35,36] x shard [1,2,3,4] = 20 jobs

| api | shard | check | result | evidence |
|-----|-------|-------|--------|----------|
| 30 | 1 | install | PASS |  |
| 30 | 1 | cold-launch | PASS |  |
| 30 | 1 | no-crash-on-launch | PASS |  |
| 30 | 2 | install | PASS |  |
| 30 | 2 | ui-tree | PASS |  |
| 30 | 2 | scroll | PASS |  |
| 30 | 2 | no-crash-ui | PASS |  |
| 30 | 3 | install | PASS |  |
| 30 | 3 | background-resume | PASS |  |
| 30 | 3 | rotation | PASS |  |
| 30 | 3 | no-crash-lifecycle | PASS |  |
| 30 | 4 | install | PASS |  |
| 30 | 4 | three-relaunches | PASS |  |
| 30 | 4 | no-crash-stability | PASS |  |
| 30 | 4 | no-anr | PASS |  |
| 33 | 1 | install | PASS |  |
| 33 | 1 | cold-launch | PASS |  |
| 33 | 1 | no-crash-on-launch | PASS |  |
| 33 | 2 | install | PASS |  |
| 33 | 2 | ui-tree | PASS |  |
| 33 | 2 | scroll | PASS |  |
| 33 | 2 | no-crash-ui | PASS |  |
| 33 | 3 | install | PASS |  |
| 33 | 3 | background-resume | PASS |  |
| 33 | 3 | rotation | PASS |  |
| 33 | 3 | no-crash-lifecycle | PASS |  |
| 33 | 4 | install | PASS |  |
| 33 | 4 | three-relaunches | PASS |  |
| 33 | 4 | no-crash-stability | PASS |  |
| 33 | 4 | no-anr | PASS |  |
| 34 | 1 | install | PASS |  |
| 34 | 1 | cold-launch | PASS |  |
| 34 | 1 | no-crash-on-launch | PASS |  |
| 34 | 2 | install | PASS |  |
| 34 | 2 | ui-tree | PASS |  |
| 34 | 2 | scroll | PASS |  |
| 34 | 2 | no-crash-ui | PASS |  |
| 34 | 3 | install | PASS |  |
| 34 | 3 | background-resume | PASS |  |
| 34 | 3 | rotation | PASS |  |
| 34 | 3 | no-crash-lifecycle | PASS |  |
| 34 | 4 | install | PASS |  |
| 34 | 4 | three-relaunches | PASS |  |
| 34 | 4 | no-crash-stability | PASS |  |
| 34 | 4 | no-anr | PASS |  |
| 35 | 1 | install | PASS |  |
| 35 | 1 | cold-launch | PASS |  |
| 35 | 1 | no-crash-on-launch | PASS |  |
| 35 | 2 | install | PASS |  |
| 35 | 2 | ui-tree | PASS |  |
| 35 | 2 | scroll | PASS |  |
| 35 | 2 | no-crash-ui | PASS |  |
| 35 | 3 | install | PASS |  |
| 35 | 3 | background-resume | PASS |  |
| 35 | 3 | rotation | PASS |  |
| 35 | 3 | no-crash-lifecycle | PASS |  |
| 35 | 4 | install | PASS |  |
| 35 | 4 | three-relaunches | PASS |  |
| 35 | 4 | no-crash-stability | PASS |  |
| 35 | 4 | no-anr | PASS |  |
| 36 | 1 | install | PASS |  |
| 36 | 1 | cold-launch | PASS |  |
| 36 | 1 | no-crash-on-launch | PASS |  |
| 36 | 2 | install | PASS |  |
| 36 | 2 | ui-tree | PASS |  |
| 36 | 2 | scroll | PASS |  |
| 36 | 2 | no-crash-ui | PASS |  |
| 36 | 3 | install | PASS |  |
| 36 | 3 | background-resume | PASS |  |
| 36 | 3 | rotation | PASS |  |
| 36 | 3 | no-crash-lifecycle | PASS |  |
| 36 | 4 | install | PASS |  |
| 36 | 4 | three-relaunches | PASS |  |
| 36 | 4 | no-crash-stability | PASS |  |
| 36 | 4 | no-anr | PASS |  |

Screenshots and logs are committed under `reports/run-52030867743/artifacts/`.
