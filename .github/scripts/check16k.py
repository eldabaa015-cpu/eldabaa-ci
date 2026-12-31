"""كل مكتبة .so جوه الـAPK لازم LOAD segments متظبطة على 16KB، والمخزنة من غير ضغط لازم بدايتها في الزيب على 16KB. غير كده أندرويد 17 بيرفض التركيب."""
import struct, sys, zipfile
bad = 0; n = 0
z = zipfile.ZipFile(sys.argv[1])
for info in z.infolist():
    if not (info.filename.startswith('lib/') and info.filename.endswith('.so')): continue
    n += 1
    d = z.read(info); c64 = d[4] == 2
    phoff = struct.unpack_from('<Q', d, 0x20)[0] if c64 else struct.unpack_from('<I', d, 0x1C)[0]
    phentsize, phnum = struct.unpack_from('<HH', d, 0x36 if c64 else 0x2A)
    al = set()
    for i in range(phnum):
        o = phoff + i * phentsize
        if struct.unpack_from('<I', d, o)[0] == 1:
            al.add(struct.unpack_from('<Q', d, o + 48)[0] if c64 else struct.unpack_from('<I', d, o + 28)[0])
    zip_ok = True
    if info.compress_type == 0:
        # بداية البيانات = header_offset + 30 + طول الاسم + الـextra المحلي
        z.fp.seek(info.header_offset + 26); ln, le = struct.unpack('<HH', z.fp.read(4))
        start = info.header_offset + 30 + ln + le
        zip_ok = start % 16384 == 0
    ok = min(al) >= 16384 and zip_ok
    if not ok: bad += 1
    print(('OK  ' if ok else 'BAD ') + info.filename, sorted(al), 'stored' if info.compress_type == 0 else 'deflated', 'zip16k' if zip_ok else 'zip-not-16k')
print(f'RESULT 16KB: {n} مكتبة، {bad} مش متظبطة')
sys.exit(1 if bad or n == 0 else 0)
