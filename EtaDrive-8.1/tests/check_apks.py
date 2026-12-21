from pathlib import Path
from zipfile import ZipFile
import re,hashlib
root=Path(__file__).resolve().parents[1]
digests=set()
for label,flavor,service,color in [('EtaDrive_S3','s3','0c2ab300','4fe3ed'),('EtaDrive_ESP32','wroom','0c2ab200','ffbf55')]:
    p=root/'APKs'/(label+'.apk')
    digests.add(hashlib.sha256(p.read_bytes()).hexdigest())
    with ZipFile(p) as z:
        assert not z.testzip()
        dex=z.read('classes.dex')
        assert 'in.techgium.drive.'.encode()+flavor.encode() in z.read('AndroidManifest.xml').replace(b'\x00',b'')
        assert service.encode()+b'-e543-4b54-9429-89d380fe6411' in dex
        assert b'0c2ab100-e543-4b54-9429-89d380fe6411' in dex
        assert (b'0c2ab300-' if flavor=='wroom' else b'0c2ab200-') not in dex
        for name in ['MainActivity','Radio','TraceView','SamplePage','BoardLink','DriveSession','DutyView','CloudStore']:
            assert ('Lin/techgium/drive/'+name+';').encode() in dex,name
        assert b'BEGIN PRIVATE KEY' not in dex and b'sb_secret_' not in dex
        assert b'sb_publishable_' in dex
        print('PASS: '+label+' package ID, expected BLE IDs, recorded and live data classes, file integrity')
assert len(digests)==2
