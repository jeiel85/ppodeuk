#!/bin/bash
# tools/film.sh <seed> <from> <until> <every> [guest; 0 = first-time player] : the game plays itself; what is seen goes on one sheet, build/film/sheet.jpg.
# tools/film.sh pages : every screen once.
# (After a change of code: ./gradlew :desktop:path first.)
cd "$(dirname "$0")/../assets" || exit 1
rm -rf ../build/film; mkdir -p ../build/film
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -Xmx700m -cp "$(cat ../desktop/build/classpath.txt)" com.jeiel85.ppodeuk.DesktopKt $([ "$1" = pages ] && echo "pages ../build/film" || echo "film ../build/film $*") || exit 1
python - <<'PY'
import glob
from PIL import Image
f=sorted(glob.glob("../build/film/*.png"))[:14]; n=len(f); cols=min(7 if n>12 else 6,n); s=Image.new("RGB",(cols*324,((n+cols-1)//cols)*720))
for i,p in enumerate(f): s.paste(Image.open(p).convert("RGB").resize((320,711),Image.LANCZOS),((i%cols)*324,(i//cols)*720))
s.save("../build/film/sheet.jpg",quality=88)
PY
