#!/usr/bin/env bash
# أغاني حقيقية بمساراتها المنفصلة (MUSDB18 مقاطع 7 ثواني، 150 أغنية) عشان نقيس شيل الموسيقى على صوت حقيقي مش صناعي.
# بيطلّع لكل أغنية mix.wav و vocals.wav (44100 ستيريو 16 بت) في models/musdb/<رقم>/
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p models/musdb
Z=models/musdb7.zip
[ -f "$Z" ] || for i in 1 2 3; do curl -fsSL -o "$Z" "https://zenodo.org/records/3270814/files/MUSDB18-7-STEMS.zip?download=1" && break; sleep 10; done
rm -rf models/musdb-raw && mkdir -p models/musdb-raw && unzip -q "$Z" -d models/musdb-raw
n=0
while IFS= read -r -d '' f; do
  d="models/musdb/$(printf %03d $n)"; mkdir -p "$d"
  ffmpeg -nostdin -loglevel error -y -i "$f" -map 0:0 -ar 44100 -ac 2 -c:a pcm_s16le "$d/mix.wav"
  ffmpeg -nostdin -loglevel error -y -i "$f" -map 0:4 -ar 44100 -ac 2 -c:a pcm_s16le "$d/vocals.wav"
  n=$((n+1))
done < <(find models/musdb-raw -name '*.stem.mp4' -print0 | sort -z)
echo "أغاني جاهزة: $n"
