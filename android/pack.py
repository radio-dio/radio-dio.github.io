# aapt(옛 판)가 모르는 foregroundServiceType과 위젯의 칸 수(targetCell)를 넣고, resources.arsc와 소리를 압축 없이 담는다
import sys,zipfile,struct
src,dex,dst=sys.argv[1:]
OLD=0x0101001c; NEW=0x01010599   # priority -> foregroundServiceType
CELL={0x01010446:0x01010634,0x010104d5:0x01010635}   # maxRecents, revisionCode -> targetCellWidth, targetCellHeight
def swap(d,ids):
    p=8; n=0; b=bytearray(d)
    while p<len(b):
        t,h,s=struct.unpack_from('<HHI',b,p)
        if t==0x0180:
            for q in range(p+8,p+s,4):
                v=struct.unpack_from('<I',b,q)[0]
                if v in ids: struct.pack_into('<I',b,q,ids[v]); n+=1
        p+=s
    assert n==len(ids),n
    return bytes(b)
zi=zipfile.ZipFile(src); zo=zipfile.ZipFile(dst,'w')
for i in zi.infolist():
    d=zi.read(i.filename)
    if i.filename=='AndroidManifest.xml': d=swap(d,{OLD:NEW})
    if i.filename=='res/xml/widget.xml': d=swap(d,CELL)
    raw=i.filename=='resources.arsc' or i.filename.endswith(('.mp3','.otf','.ttf','.png'))
    zo.writestr(i.filename,d,zipfile.ZIP_STORED if raw else zipfile.ZIP_DEFLATED)
zo.write(dex,'classes.dex',zipfile.ZIP_DEFLATED); zo.close()
