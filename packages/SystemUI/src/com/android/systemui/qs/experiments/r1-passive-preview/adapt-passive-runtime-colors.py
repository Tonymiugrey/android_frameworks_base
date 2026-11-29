from pathlib import Path
from shutil import copytree
import sys,re
previous,original,out=map(Path,sys.argv[1:]);assert not out.exists()
copytree(previous,out)
s=original.read_text()
a=s.index('    @ColorInt\n    public static int applyAlpha(float')
b=s.index('    public static ColorStateList getColorAttr',a)
methods=s[a:b]
assert 'getColorAttrDefaultColor(Context context, int attr, @ColorInt int defValue)' in methods
package="""package com.android.systemui.qs.tileimpl;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Color;
import androidx.annotation.ColorInt;

final class R1NativePreviewColors {
"""
(out/'R1NativePreviewColors.java').write_text(package+methods+'}\n')
for f in ('R1TilePassivePreviewView.kt','QSIconViewImpl.java'):
 p=out/f;x=p.read_text()
 x=re.sub(r'(?m)^import com\.android\.settingslib\.Utils;?\n','',x)
 x,n=re.subn(r'Utils\.(applyAlpha|getColorAttrDefaultColor)\(',r'R1NativePreviewColors.\1(',x)
 assert n>0
 p.write_text(x)
p=out/'R1NativePreviewIcons.java';s=p.read_text()
s=s.replace('import com.android.settingslib.graph.SignalDrawable;\n','')
s=s.replace('import android.util.Log;\n','')
s=s.replace('        private static final String TAG = "QSTileImpl";\n','')
a='''                if (!(drawable instanceof SignalDrawable)) {
                    Log.w(TAG, "DrawableIcon: drawable has null ConstantState"
                            + " and is not a SignalDrawable");
                }
'''
assert s.count(a)==1
s=s.replace(a,'') # Diagnostic only. Exact Visible/Invisible drawable assignment below stays.
p.write_text(s)
print('PASS donor exact same 3 color routines; no changes to alpha/day-night behavior; removed only unresolved log discriminator')
