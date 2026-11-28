"""Build a locally signed APK with JDK 17 and Android SDK 35. No Gradle installation required."""
import argparse
from pathlib import Path
import os
import secrets
import subprocess
import zipfile
import hashlib
import urllib.request

OPENCV='https://repo.maven.apache.org/maven2/org/opencv/opencv/4.12.0/opencv-4.12.0.aar'
OPENCV_SHA256='f71846a313388d9da667a59be1e921669fcf792d1ba264b3898253ca789bc3f0'

def main():
    p=argparse.ArgumentParser()
    p.add_argument('--jdk',type=Path,default=os.environ.get('JAVA_HOME'),required='JAVA_HOME' not in os.environ)
    p.add_argument('--android-jar',type=Path,required=True)
    p.add_argument('--build-tools',type=Path,required=True)
    p.add_argument('--build-dir',type=Path,default=Path('build/local'))
    p.add_argument('--output',type=Path,default=Path('Duke-Line.apk'))
    p.add_argument('--opencv-aar',type=Path,help='Use an existing copy of the pinned Android archive.')
    p.add_argument('--abi',choices=['arm64-v8a','armeabi-v7a','x86_64','x86'],help='Package only the selected device architecture.')
    args=p.parse_args()
    src=Path(__file__).resolve().parent/'app/src/main'
    build=args.build_dir.resolve();build.mkdir(parents=True,exist_ok=True)
    aar=args.opencv_aar or build/'opencv-4.12.0.aar'
    if not aar.exists(): urllib.request.urlretrieve(OPENCV,aar)
    with aar.open('rb') as f:
        if hashlib.file_digest(f,'sha256').hexdigest()!=OPENCV_SHA256:raise ValueError('OpenCV archive checksum mismatch')
    bindings=build/'opencv.jar'
    with zipfile.ZipFile(aar) as z: bindings.write_bytes(z.read('classes.jar'))
    tool=args.build_tools.resolve();sdk=args.android_jar.resolve()
    java=args.jdk.resolve()/'bin'
    exe='.exe' if os.name=='nt' else ''
    def run(*args): subprocess.run([str(v) for v in args],check=True)
    compiled=build/'resources.zip'
    run(tool/('aapt2'+exe),'compile','--dir',src/'res','-o',compiled)
    base=build/'resources.apk';generated=build/'generated'
    generated.mkdir(exist_ok=True)
    run(tool/('aapt2'+exe),'link','-o',base,'-I',sdk,'--manifest',src/'AndroidManifest.xml','-A',src/'assets','--java',generated,compiled)
    # Use a fresh classes directory so a removed class cannot survive a rebuild.
    import tempfile
    with tempfile.TemporaryDirectory(dir=build) as temp:
        classes=Path(temp)
        run(java/('javac'+exe),'-encoding','UTF-8','--release','8','-classpath',os.pathsep.join(map(str,[sdk,bindings])),'-d',classes,*sorted(src.rglob('*.java')),*sorted(generated.rglob('*.java')))
        code=build/'classes.jar'
        with zipfile.ZipFile(code,'w') as z:
            for f in classes.rglob('*.class'): z.write(f,f.relative_to(classes))
        dex=build/'dex.zip'
        run(java/('java'+exe),'-cp',tool/'lib/d8.jar','com.android.tools.r8.D8','--lib',sdk,'--min-api','26','--output',dex,code,bindings)
        with zipfile.ZipFile(dex) as z,zipfile.ZipFile(base,'a') as app:
            for name in z.namelist():app.writestr(name,z.read(name))
        with zipfile.ZipFile(aar) as z,zipfile.ZipFile(base,'a') as app:
            for name in z.namelist():
                if name.startswith('jni/') and name.endswith('.so') and (not args.abi or name.split('/')[1]==args.abi):
                    app.writestr('lib/'+name[4:],z.read(name),compress_type=zipfile.ZIP_DEFLATED)
    aligned=build/'aligned.apk'
    run(tool/('zipalign'+exe),'-f','4',base,aligned)
    key=build/'local-signing.p12'; secret=build/'local-signing.pass'
    if not key.exists():
        password=secrets.token_urlsafe(28);secret.write_text(password,encoding='ascii')
        run(java/('keytool'+exe),'-genkeypair','-keystore',key,'-storetype','PKCS12','-storepass:file',secret,'-alias','dukeline','-keyalg','RSA','-keysize','3072','-validity','3650','-dname','CN=Duke Line Local')
    output=args.output.resolve();output.parent.mkdir(parents=True,exist_ok=True)
    run(java/('java'+exe),'-jar',tool/'lib/apksigner.jar','sign','--ks',key,'--ks-pass','file:'+str(secret),'--v4-signing-enabled','false','--out',output,aligned)
    run(java/('java'+exe),'-jar',tool/'lib/apksigner.jar','verify','--verbose',output)

if __name__=='__main__':
    main()
