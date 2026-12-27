# Emulator test run 52130380362

- label: oproom-1.2.1-diag-tap
- apk: https://raw.githubusercontent.com/eldabaa015-cpu/eldabaa-ci/main/apks/oproom-1.2.1-diag.apk
- sha256: fc719aae5d28d55091e3de2e474f14d5c3093831d17df646e2e019de7b2bd9dc
- package: com.eldabaa.oproom
- minSdk: 21 · targetSdk: 34
- matrix: api [30,33,34,35,36] x shard [1,2,3,4] = 20 jobs

| api | shard | check | result | evidence |
|-----|-------|-------|--------|----------|
| 30 | 1 | install | PASS | ![install](artifacts/evidence-api30-shard1/s0-installed.png) |
| 30 | 1 | cold-launch | PASS | ![cold-launch](artifacts/evidence-api30-shard1/s1-launch.png) |
| 30 | 1 | no-crash-on-launch | PASS | ![no-crash-on-launch](artifacts/evidence-api30-shard1/s1-launch.png) |
| 30 | 1 | foreground-after-30s | PASS | ![foreground-after-30s](artifacts/evidence-api30-shard1/s1-diag-30s.png) |
| 30 | 1 | foreground-after-tap | PASS | ![foreground-after-tap](artifacts/evidence-api30-shard1/s1-tap-after-30s.png) |
| 30 | 1 | first-screen-settled | PASS | ![first-screen-settled](artifacts/evidence-api30-shard1/s1-settled.png) |
| 30 | 1 | in-app-version-text | INCOMPLETE |  |
| 30 | 1 | soak-60s | INCOMPLETE |  |
| 30 | 1 | no-crash-after-60s | PASS | ![no-crash-after-60s](artifacts/evidence-api30-shard1/s1-after-60s.png) |
| 30 | 2 | install | PASS | ![install](artifacts/evidence-api30-shard2/s0-installed.png) |
| 30 | 2 | ui-tree | PASS | ![ui-tree](artifacts/evidence-api30-shard2/s2-home.png) |
| 30 | 2 | scroll | PASS | ![scroll](artifacts/evidence-api30-shard2/s2-scrolled.png) |
| 30 | 2 | no-crash-ui | PASS | ![no-crash-ui](artifacts/evidence-api30-shard2/s2-scrolled.png) |
| 30 | 3 | install | PASS | ![install](artifacts/evidence-api30-shard3/s0-installed.png) |
| 30 | 3 | background-resume | PASS | ![background-resume](artifacts/evidence-api30-shard3/s3-resume.png) |
| 30 | 3 | rotation | PASS | ![rotation](artifacts/evidence-api30-shard3/s3-landscape.png) |
| 30 | 3 | no-crash-lifecycle | PASS | ![no-crash-lifecycle](artifacts/evidence-api30-shard3/s3-portrait-again.png) |
| 30 | 4 | install | PASS | ![install](artifacts/evidence-api30-shard4/s0-installed.png) |
| 30 | 4 | three-relaunches | PASS | ![three-relaunches](artifacts/evidence-api30-shard4/s4-relaunch3.png) |
| 30 | 4 | no-crash-stability | PASS | ![no-crash-stability](artifacts/evidence-api30-shard4/s4-relaunch3.png) |
| 30 | 4 | no-anr | PASS | ![no-anr](artifacts/evidence-api30-shard4/s4-relaunch3.png) |
| 33 | 1 | install | PASS | ![install](artifacts/evidence-api33-shard1/s0-installed.png) |
| 33 | 1 | cold-launch | PASS | ![cold-launch](artifacts/evidence-api33-shard1/s1-launch.png) |
| 33 | 1 | no-crash-on-launch | PASS | ![no-crash-on-launch](artifacts/evidence-api33-shard1/s1-launch.png) |
| 33 | 1 | foreground-after-30s | PASS | ![foreground-after-30s](artifacts/evidence-api33-shard1/s1-diag-30s.png) |
| 33 | 1 | foreground-after-tap | PASS | ![foreground-after-tap](artifacts/evidence-api33-shard1/s1-tap-after-30s.png) |
| 33 | 1 | first-screen-settled | PASS | ![first-screen-settled](artifacts/evidence-api33-shard1/s1-settled.png) |
| 33 | 1 | in-app-version-text | INCOMPLETE |  |
| 33 | 1 | soak-60s | INCOMPLETE |  |
| 33 | 1 | no-crash-after-60s | PASS | ![no-crash-after-60s](artifacts/evidence-api33-shard1/s1-after-60s.png) |
| 33 | 2 | install | PASS | ![install](artifacts/evidence-api33-shard2/s0-installed.png) |
| 33 | 2 | ui-tree | PASS | ![ui-tree](artifacts/evidence-api33-shard2/s2-home.png) |
| 33 | 2 | scroll | PASS | ![scroll](artifacts/evidence-api33-shard2/s2-scrolled.png) |
| 33 | 2 | no-crash-ui | PASS | ![no-crash-ui](artifacts/evidence-api33-shard2/s2-scrolled.png) |
| 33 | 3 | install | PASS | ![install](artifacts/evidence-api33-shard3/s0-installed.png) |
| 33 | 3 | background-resume | PASS | ![background-resume](artifacts/evidence-api33-shard3/s3-resume.png) |
| 33 | 3 | rotation | PASS | ![rotation](artifacts/evidence-api33-shard3/s3-landscape.png) |
| 33 | 3 | no-crash-lifecycle | PASS | ![no-crash-lifecycle](artifacts/evidence-api33-shard3/s3-portrait-again.png) |
| 33 | 4 | install | PASS | ![install](artifacts/evidence-api33-shard4/s0-installed.png) |
| 33 | 4 | three-relaunches | PASS | ![three-relaunches](artifacts/evidence-api33-shard4/s4-relaunch3.png) |
| 33 | 4 | no-crash-stability | PASS | ![no-crash-stability](artifacts/evidence-api33-shard4/s4-relaunch3.png) |
| 33 | 4 | no-anr | PASS | ![no-anr](artifacts/evidence-api33-shard4/s4-relaunch3.png) |
| 34 | 1 | install | PASS | ![install](artifacts/evidence-api34-shard1/s0-installed.png) |
| 34 | 1 | cold-launch | PASS | ![cold-launch](artifacts/evidence-api34-shard1/s1-launch.png) |
| 34 | 1 | no-crash-on-launch | PASS | ![no-crash-on-launch](artifacts/evidence-api34-shard1/s1-launch.png) |
| 34 | 1 | foreground-after-30s | PASS | ![foreground-after-30s](artifacts/evidence-api34-shard1/s1-diag-30s.png) |
| 34 | 1 | foreground-after-tap | PASS | ![foreground-after-tap](artifacts/evidence-api34-shard1/s1-tap-after-30s.png) |
| 34 | 1 | first-screen-settled | PASS | ![first-screen-settled](artifacts/evidence-api34-shard1/s1-settled.png) |
| 34 | 1 | in-app-version-text | INCOMPLETE |  |
| 34 | 1 | soak-60s | INCOMPLETE |  |
| 34 | 1 | no-crash-after-60s | PASS | ![no-crash-after-60s](artifacts/evidence-api34-shard1/s1-after-60s.png) |
| 34 | 2 | install | PASS | ![install](artifacts/evidence-api34-shard2/s0-installed.png) |
| 34 | 2 | ui-tree | PASS | ![ui-tree](artifacts/evidence-api34-shard2/s2-home.png) |
| 34 | 2 | scroll | PASS | ![scroll](artifacts/evidence-api34-shard2/s2-scrolled.png) |
| 34 | 2 | no-crash-ui | PASS | ![no-crash-ui](artifacts/evidence-api34-shard2/s2-scrolled.png) |
| 34 | 3 | install | PASS | ![install](artifacts/evidence-api34-shard3/s0-installed.png) |
| 34 | 3 | background-resume | PASS | ![background-resume](artifacts/evidence-api34-shard3/s3-resume.png) |
| 34 | 3 | rotation | PASS | ![rotation](artifacts/evidence-api34-shard3/s3-landscape.png) |
| 34 | 3 | no-crash-lifecycle | PASS | ![no-crash-lifecycle](artifacts/evidence-api34-shard3/s3-portrait-again.png) |
| 34 | 4 | install | PASS | ![install](artifacts/evidence-api34-shard4/s0-installed.png) |
| 34 | 4 | three-relaunches | PASS | ![three-relaunches](artifacts/evidence-api34-shard4/s4-relaunch3.png) |
| 34 | 4 | no-crash-stability | PASS | ![no-crash-stability](artifacts/evidence-api34-shard4/s4-relaunch3.png) |
| 34 | 4 | no-anr | PASS | ![no-anr](artifacts/evidence-api34-shard4/s4-relaunch3.png) |
| 35 | 1 | install | PASS | ![install](artifacts/evidence-api35-shard1/s0-installed.png) |
| 35 | 1 | cold-launch | PASS | ![cold-launch](artifacts/evidence-api35-shard1/s1-launch.png) |
| 35 | 1 | no-crash-on-launch | PASS | ![no-crash-on-launch](artifacts/evidence-api35-shard1/s1-launch.png) |
| 35 | 1 | foreground-after-30s | PASS | ![foreground-after-30s](artifacts/evidence-api35-shard1/s1-diag-30s.png) |
| 35 | 1 | foreground-after-tap | PASS | ![foreground-after-tap](artifacts/evidence-api35-shard1/s1-tap-after-30s.png) |
| 35 | 1 | first-screen-settled | PASS | ![first-screen-settled](artifacts/evidence-api35-shard1/s1-settled.png) |
| 35 | 1 | in-app-version-text | INCOMPLETE |  |
| 35 | 1 | soak-60s | INCOMPLETE |  |
| 35 | 1 | no-crash-after-60s | PASS | ![no-crash-after-60s](artifacts/evidence-api35-shard1/s1-after-60s.png) |
| 35 | 2 | install | PASS | ![install](artifacts/evidence-api35-shard2/s0-installed.png) |
| 35 | 2 | ui-tree | PASS | ![ui-tree](artifacts/evidence-api35-shard2/s2-home.png) |
| 35 | 2 | scroll | PASS | ![scroll](artifacts/evidence-api35-shard2/s2-scrolled.png) |
| 35 | 2 | no-crash-ui | PASS | ![no-crash-ui](artifacts/evidence-api35-shard2/s2-scrolled.png) |
| 35 | 3 | install | PASS | ![install](artifacts/evidence-api35-shard3/s0-installed.png) |
| 35 | 3 | background-resume | PASS | ![background-resume](artifacts/evidence-api35-shard3/s3-resume.png) |
| 35 | 3 | rotation | PASS | ![rotation](artifacts/evidence-api35-shard3/s3-landscape.png) |
| 35 | 3 | no-crash-lifecycle | PASS | ![no-crash-lifecycle](artifacts/evidence-api35-shard3/s3-portrait-again.png) |
| 35 | 4 | install | PASS | ![install](artifacts/evidence-api35-shard4/s0-installed.png) |
| 35 | 4 | three-relaunches | PASS | ![three-relaunches](artifacts/evidence-api35-shard4/s4-relaunch3.png) |
| 35 | 4 | no-crash-stability | PASS | ![no-crash-stability](artifacts/evidence-api35-shard4/s4-relaunch3.png) |
| 35 | 4 | no-anr | PASS | ![no-anr](artifacts/evidence-api35-shard4/s4-relaunch3.png) |
| 36 | 1 | install | PASS | ![install](artifacts/evidence-api36-shard1/s0-installed.png) |
| 36 | 1 | cold-launch | PASS | ![cold-launch](artifacts/evidence-api36-shard1/s1-launch.png) |
| 36 | 1 | no-crash-on-launch | PASS | ![no-crash-on-launch](artifacts/evidence-api36-shard1/s1-launch.png) |
| 36 | 1 | foreground-after-30s | PASS | ![foreground-after-30s](artifacts/evidence-api36-shard1/s1-diag-30s.png) |
| 36 | 1 | foreground-after-tap | PASS | ![foreground-after-tap](artifacts/evidence-api36-shard1/s1-tap-after-30s.png) |
| 36 | 1 | first-screen-settled | PASS | ![first-screen-settled](artifacts/evidence-api36-shard1/s1-settled.png) |
| 36 | 1 | in-app-version-text | INCOMPLETE |  |
| 36 | 1 | soak-60s | INCOMPLETE |  |
| 36 | 1 | no-crash-after-60s | PASS | ![no-crash-after-60s](artifacts/evidence-api36-shard1/s1-after-60s.png) |
| 36 | 2 | install | PASS | ![install](artifacts/evidence-api36-shard2/s0-installed.png) |
| 36 | 2 | ui-tree | PASS | ![ui-tree](artifacts/evidence-api36-shard2/s2-home.png) |
| 36 | 2 | scroll | PASS | ![scroll](artifacts/evidence-api36-shard2/s2-scrolled.png) |
| 36 | 2 | no-crash-ui | PASS | ![no-crash-ui](artifacts/evidence-api36-shard2/s2-scrolled.png) |
| 36 | 3 | install | PASS | ![install](artifacts/evidence-api36-shard3/s0-installed.png) |
| 36 | 3 | background-resume | PASS | ![background-resume](artifacts/evidence-api36-shard3/s3-resume.png) |
| 36 | 3 | rotation | PASS | ![rotation](artifacts/evidence-api36-shard3/s3-landscape.png) |
| 36 | 3 | no-crash-lifecycle | PASS | ![no-crash-lifecycle](artifacts/evidence-api36-shard3/s3-portrait-again.png) |
| 36 | 4 | install | PASS | ![install](artifacts/evidence-api36-shard4/s0-installed.png) |
| 36 | 4 | three-relaunches | PASS | ![three-relaunches](artifacts/evidence-api36-shard4/s4-relaunch3.png) |
| 36 | 4 | no-crash-stability | PASS | ![no-crash-stability](artifacts/evidence-api36-shard4/s4-relaunch3.png) |
| 36 | 4 | no-anr | PASS | ![no-anr](artifacts/evidence-api36-shard4/s4-relaunch3.png) |

Screenshots and logs are committed under `reports/run-52130380362/artifacts/`.
