# Emulator test run 52309051444

> ## تصحيح حدّ الدليل — CORRECTION (28/12/2026 16:40 EET)
>
> **كل الـ145 PASS في التقرير ده اتعملوا على «صفحة اختبار محلية»** بيشغّلها الهارنس نفسه (`tests/local-page/server.py`) على بورت جوّه الـjob. الصفحة بتشبه شكل اللوحة، وبياناتها وهمية.
> يعني النتيجة تثبت إن الـWebView بيحمّل صفحة من سيرفر، وإن مسار «السيرفر مات → شاشة الخطأ → إعادة المحاولة → الصفحة رجعت» شغال.
> **اللي مش مثبت:** إن **لوحة الشركة الحقيقية** (`http://141.140.0.234:8090/company?k=…`) بتفتح. **اللوحة الحقيقية لم تُختبر في الـrun ده** — الـCI على GitHub مالوش وصول ليها، والمفتاح مينفعش يتحط في inputs لريبو عام.
>
> **الصور الخمسة** اللي مع التقرير في فولدر درايف اسمها الصح: **شاشة البداية × 5 إصدارات أندرويد** (`start-screen-api30/33/34/35/36.png`). وظيفتها إثبات سطر «الإصدار 1.5.1» على كل إصدار — مش لقطات للصفحة المحمّلة.
>
> **اللوحة الحقيقية: قياس على جهاز عمرو — مش من الـCI.** (قرار 28/12/2026: مفتاح اللوحة ممنوع يدخل أي inputs أو secrets في ريبو عام.)
>
> كل الأرقام التانية في الجدول زي ما هي: 145 صف · 0 FAIL · 0 SKIP · 0 INCOMPLETE · صفر FATAL من التطبيق · صفر intents خارجية.

- label: oproom 1.5.1 vc8 clean pass
- apk: https://raw.githubusercontent.com/eldabaa015-cpu/eldabaa-ci/main/apks/oproom-1.5.1.apk
- sha256: e67c0cf0dbbfa340c2480826ff5f7c1783a0c2d2a78f4ab9683828d4c56415ff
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
| 30 | 1 | in-app-version-text | PASS | ![in-app-version-text](artifacts/evidence-api30-shard1/s1-settled.png) |
| 30 | 1 | soak-60s | PASS | ![soak-60s](artifacts/evidence-api30-shard1/s1-after-60s.png) |
| 30 | 1 | no-crash-after-60s | PASS | ![no-crash-after-60s](artifacts/evidence-api30-shard1/s1-after-60s.png) |
| 30 | 1 | page-hit-server | PASS | ![page-hit-server](artifacts/evidence-api30-shard1/s1-page-after-30s.png) |
| 30 | 1 | foreground-after-page | PASS | ![foreground-after-page](artifacts/evidence-api30-shard1/s1-page-after-30s.png) |
| 30 | 1 | foreground-after-server-died | PASS | ![foreground-after-server-died](artifacts/evidence-api30-shard1/s1-serverdied-30s.png) |
| 30 | 1 | page-loaded-before-kill | PASS | ![page-loaded-before-kill](artifacts/evidence-api30-shard1/s1-c-loaded.png) |
| 30 | 1 | error-screen-after-failed-refresh | PASS | ![error-screen-after-failed-refresh](artifacts/evidence-api30-shard1/s1-c-refresh-failed.png) |
| 30 | 1 | foreground-after-refresh-fails | PASS | ![foreground-after-refresh-fails](artifacts/evidence-api30-shard1/s1-c-refresh-failed.png) |
| 30 | 1 | retry-reloads-after-server-returns | PASS | ![retry-reloads-after-server-returns](artifacts/evidence-api30-shard1/s1-d-after-retry.png) |
| 30 | 1 | error-screen-gone-after-retry | PASS | ![error-screen-gone-after-retry](artifacts/evidence-api30-shard1/s1-d-after-retry.png) |
| 30 | 1 | foreground-after-retry | PASS | ![foreground-after-retry](artifacts/evidence-api30-shard1/s1-d-after-retry.png) |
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
| 33 | 1 | first-screen-settled | PASS | ![first-screen-settled](artifacts/evidence-api33-shard1/s1-settled.png) |
| 33 | 1 | in-app-version-text | PASS | ![in-app-version-text](artifacts/evidence-api33-shard1/s1-settled.png) |
| 33 | 1 | soak-60s | PASS | ![soak-60s](artifacts/evidence-api33-shard1/s1-after-60s.png) |
| 33 | 1 | no-crash-after-60s | PASS | ![no-crash-after-60s](artifacts/evidence-api33-shard1/s1-after-60s.png) |
| 33 | 1 | page-hit-server | PASS | ![page-hit-server](artifacts/evidence-api33-shard1/s1-page-after-30s.png) |
| 33 | 1 | foreground-after-page | PASS | ![foreground-after-page](artifacts/evidence-api33-shard1/s1-page-after-30s.png) |
| 33 | 1 | foreground-after-server-died | PASS | ![foreground-after-server-died](artifacts/evidence-api33-shard1/s1-serverdied-30s.png) |
| 33 | 1 | page-loaded-before-kill | PASS | ![page-loaded-before-kill](artifacts/evidence-api33-shard1/s1-c-loaded.png) |
| 33 | 1 | error-screen-after-failed-refresh | PASS | ![error-screen-after-failed-refresh](artifacts/evidence-api33-shard1/s1-c-refresh-failed.png) |
| 33 | 1 | foreground-after-refresh-fails | PASS | ![foreground-after-refresh-fails](artifacts/evidence-api33-shard1/s1-c-refresh-failed.png) |
| 33 | 1 | retry-reloads-after-server-returns | PASS | ![retry-reloads-after-server-returns](artifacts/evidence-api33-shard1/s1-d-after-retry.png) |
| 33 | 1 | error-screen-gone-after-retry | PASS | ![error-screen-gone-after-retry](artifacts/evidence-api33-shard1/s1-d-after-retry.png) |
| 33 | 1 | foreground-after-retry | PASS | ![foreground-after-retry](artifacts/evidence-api33-shard1/s1-d-after-retry.png) |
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
| 34 | 1 | first-screen-settled | PASS | ![first-screen-settled](artifacts/evidence-api34-shard1/s1-settled.png) |
| 34 | 1 | in-app-version-text | PASS | ![in-app-version-text](artifacts/evidence-api34-shard1/s1-settled.png) |
| 34 | 1 | soak-60s | PASS | ![soak-60s](artifacts/evidence-api34-shard1/s1-after-60s.png) |
| 34 | 1 | no-crash-after-60s | PASS | ![no-crash-after-60s](artifacts/evidence-api34-shard1/s1-after-60s.png) |
| 34 | 1 | page-hit-server | PASS | ![page-hit-server](artifacts/evidence-api34-shard1/s1-page-after-30s.png) |
| 34 | 1 | foreground-after-page | PASS | ![foreground-after-page](artifacts/evidence-api34-shard1/s1-page-after-30s.png) |
| 34 | 1 | foreground-after-server-died | PASS | ![foreground-after-server-died](artifacts/evidence-api34-shard1/s1-serverdied-30s.png) |
| 34 | 1 | page-loaded-before-kill | PASS | ![page-loaded-before-kill](artifacts/evidence-api34-shard1/s1-c-loaded.png) |
| 34 | 1 | error-screen-after-failed-refresh | PASS | ![error-screen-after-failed-refresh](artifacts/evidence-api34-shard1/s1-c-refresh-failed.png) |
| 34 | 1 | foreground-after-refresh-fails | PASS | ![foreground-after-refresh-fails](artifacts/evidence-api34-shard1/s1-c-refresh-failed.png) |
| 34 | 1 | retry-reloads-after-server-returns | PASS | ![retry-reloads-after-server-returns](artifacts/evidence-api34-shard1/s1-d-after-retry.png) |
| 34 | 1 | error-screen-gone-after-retry | PASS | ![error-screen-gone-after-retry](artifacts/evidence-api34-shard1/s1-d-after-retry.png) |
| 34 | 1 | foreground-after-retry | PASS | ![foreground-after-retry](artifacts/evidence-api34-shard1/s1-d-after-retry.png) |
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
| 35 | 1 | first-screen-settled | PASS | ![first-screen-settled](artifacts/evidence-api35-shard1/s1-settled.png) |
| 35 | 1 | in-app-version-text | PASS | ![in-app-version-text](artifacts/evidence-api35-shard1/s1-settled.png) |
| 35 | 1 | soak-60s | PASS | ![soak-60s](artifacts/evidence-api35-shard1/s1-after-60s.png) |
| 35 | 1 | no-crash-after-60s | PASS | ![no-crash-after-60s](artifacts/evidence-api35-shard1/s1-after-60s.png) |
| 35 | 1 | page-hit-server | PASS | ![page-hit-server](artifacts/evidence-api35-shard1/s1-page-after-30s.png) |
| 35 | 1 | foreground-after-page | PASS | ![foreground-after-page](artifacts/evidence-api35-shard1/s1-page-after-30s.png) |
| 35 | 1 | foreground-after-server-died | PASS | ![foreground-after-server-died](artifacts/evidence-api35-shard1/s1-serverdied-30s.png) |
| 35 | 1 | page-loaded-before-kill | PASS | ![page-loaded-before-kill](artifacts/evidence-api35-shard1/s1-c-loaded.png) |
| 35 | 1 | error-screen-after-failed-refresh | PASS | ![error-screen-after-failed-refresh](artifacts/evidence-api35-shard1/s1-c-refresh-failed.png) |
| 35 | 1 | foreground-after-refresh-fails | PASS | ![foreground-after-refresh-fails](artifacts/evidence-api35-shard1/s1-c-refresh-failed.png) |
| 35 | 1 | retry-reloads-after-server-returns | PASS | ![retry-reloads-after-server-returns](artifacts/evidence-api35-shard1/s1-d-after-retry.png) |
| 35 | 1 | error-screen-gone-after-retry | PASS | ![error-screen-gone-after-retry](artifacts/evidence-api35-shard1/s1-d-after-retry.png) |
| 35 | 1 | foreground-after-retry | PASS | ![foreground-after-retry](artifacts/evidence-api35-shard1/s1-d-after-retry.png) |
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
| 36 | 1 | first-screen-settled | PASS | ![first-screen-settled](artifacts/evidence-api36-shard1/s1-settled.png) |
| 36 | 1 | in-app-version-text | PASS | ![in-app-version-text](artifacts/evidence-api36-shard1/s1-settled.png) |
| 36 | 1 | soak-60s | PASS | ![soak-60s](artifacts/evidence-api36-shard1/s1-after-60s.png) |
| 36 | 1 | no-crash-after-60s | PASS | ![no-crash-after-60s](artifacts/evidence-api36-shard1/s1-after-60s.png) |
| 36 | 1 | page-hit-server | PASS | ![page-hit-server](artifacts/evidence-api36-shard1/s1-page-after-30s.png) |
| 36 | 1 | foreground-after-page | PASS | ![foreground-after-page](artifacts/evidence-api36-shard1/s1-page-after-30s.png) |
| 36 | 1 | foreground-after-server-died | PASS | ![foreground-after-server-died](artifacts/evidence-api36-shard1/s1-serverdied-30s.png) |
| 36 | 1 | page-loaded-before-kill | PASS | ![page-loaded-before-kill](artifacts/evidence-api36-shard1/s1-c-loaded.png) |
| 36 | 1 | error-screen-after-failed-refresh | PASS | ![error-screen-after-failed-refresh](artifacts/evidence-api36-shard1/s1-c-refresh-failed.png) |
| 36 | 1 | foreground-after-refresh-fails | PASS | ![foreground-after-refresh-fails](artifacts/evidence-api36-shard1/s1-c-refresh-failed.png) |
| 36 | 1 | retry-reloads-after-server-returns | PASS | ![retry-reloads-after-server-returns](artifacts/evidence-api36-shard1/s1-d-after-retry.png) |
| 36 | 1 | error-screen-gone-after-retry | PASS | ![error-screen-gone-after-retry](artifacts/evidence-api36-shard1/s1-d-after-retry.png) |
| 36 | 1 | foreground-after-retry | PASS | ![foreground-after-retry](artifacts/evidence-api36-shard1/s1-d-after-retry.png) |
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

Screenshots and logs are committed under `reports/run-52309051444/artifacts/`.
