#!/usr/bin/env python3
# Copia net_rim_api.jar y agrega UiApplication.setForSecondaryDisplay(boolean) como declaracion (sin codigo).
# El metodo existe en el sistema del telefono, pero el SDK publico no lo declara; sin el, rapc no compila.
# Uso: python3 tools/patch_sdk.py <JDE>/net_rim_api.jar build/sdk-mod/net_rim_api.jar
import struct, sys, zipfile
if len(sys.argv) != 3: sys.exit('uso: patch_sdk.py <net_rim_api.jar original> <jar de salida>')
SRC, DST, CLS = sys.argv[1], sys.argv[2], 'net/rim/device/api/ui/UiApplication.class'
def parchar(b):
    n = struct.unpack_from('>H', b, 8)[0]; p = 10; i = 1
    while i < n:
        t = b[p]
        if t == 1: p += 3 + struct.unpack_from('>H', b, p + 1)[0]
        elif t in (3, 4, 9, 10, 11, 12): p += 5
        elif t in (5, 6): p += 9; i += 1
        elif t in (7, 8): p += 3
        else: raise ValueError(t)
        i += 1
    add = b''.join(b'\x01' + struct.pack('>H', len(s)) + s for s in (b'setForSecondaryDisplay', b'(Z)V'))
    cp = b[10:p] + add; q = p + 6
    q += 2 + 2 * struct.unpack_from('>H', b, q)[0]                 # interfaces
    def saltar(q):
        c = struct.unpack_from('>H', b, q)[0]; q += 2
        for _ in range(c):
            a = struct.unpack_from('>H', b, q + 6)[0]; q += 8
            for _ in range(a): q += 6 + struct.unpack_from('>I', b, q + 2)[0]
        return q
    m = saltar(q); c = struct.unpack_from('>H', b, m)[0]; fin = saltar(m)
    met = struct.pack('>HHHH', 0x0004 | 0x0100, n, n + 1, 0)        # protected native
    return b[:8] + struct.pack('>H', n + 2) + cp + b[p:m] + struct.pack('>H', c + 1) + b[m + 2:fin] + met + b[fin:]
with zipfile.ZipFile(SRC) as z, zipfile.ZipFile(DST, 'w', zipfile.ZIP_DEFLATED) as o:
    for i in z.infolist():
        d = z.read(i.filename)
        o.writestr(i.filename, parchar(d) if i.filename == CLS else d)
