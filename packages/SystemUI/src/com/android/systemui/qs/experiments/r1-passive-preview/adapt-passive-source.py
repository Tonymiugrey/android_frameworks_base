"""Build a static preview specialization of the actual Android 15 donor, not a redrawn UI."""
from pathlib import Path
import sys,re
root,out=map(Path,sys.argv[1:]);out.mkdir(exist_ok=False)
read=lambda f:(root/f).read_text()
old=read('qs/tileimpl/QSTileViewImpl.kt'); s=old
def replace(a,b):
 global s
 assert s.count(a)==1,(a[:90],s.count(a))
 s=s.replace(a,b)
def cut(a,b,insert=''):
 global s
 x=s.index(a);y=s.index(b,x+len(a));s=s[:x]+insert+s[y:]
replace('open class QSTileViewImpl','internal class R1TilePassivePreviewView')
replace('    private val longPressEffect: QSLongPressEffect? = null,\n','')
for imp in ('com.android.systemui.haptics.qs.QSLongPressEffect','com.android.systemui.qs.logging.QSLogger',
            'com.android.systemui.animation.Expandable','android.annotation.SuppressLint','android.graphics.drawable.GradientDrawable',
            'android.view.MotionEvent','android.view.ViewConfiguration','android.view.animation.AccelerateDecelerateInterpolator',
            'androidx.core.animation.doOnCancel','androidx.core.animation.doOnEnd','androidx.core.animation.doOnStart',
            'androidx.core.graphics.drawable.updateBounds'):
 replace('import '+imp+'\n','')
replace('    private var mQsLogger: QSLogger? = null\n','')
replace('    private var hasLongClickEffect: Boolean = true\n','')
replace('''            if (longPressEffect?.state != QSLongPressEffect.State.RUNNING_BACKWARDS_FROM_CANCEL) {
                updateHeight()
            }''','''            updateHeight()''')
cut('    /** Visuo-haptic long-press effects */','    init {')
cut('    fun setQsLogger(', '    fun updateResources()')
replace('        maybeUpdateLongPressEffectWidth(measuredWidth.toFloat())\n','')
cut('    private fun maybeUpdateLongPressEffectWidth(', '    override fun onFocusChanged(')
replace('        maybeUpdateLongPressEffectHeight(actualHeight.toFloat())\n','')
cut('    override fun init(tile: QSTile) {','    override fun onStateChanged(',
    '''    override fun init(tile: QSTile) {
        throw UnsupportedOperationException("passive preview never binds a live tile")
    }

''')
replace('''    override fun onStateChanged(state: QSTile.State) {
''','''    override fun onStateChanged(state: QSTile.State) {
        // TileRequestDialog supplies a fresh noninteractive BooleanState with no spec.
        require(state is QSTile.BooleanState && state.spec == null && !state.handlesLongClick)
''')
cut('    @SuppressLint("ClickableViewAccessibility")','    // HANDLE STATE CHANGES RELATED METHODS')
replace('        hasLongClickEffect = (state.handlesLongClick && state.hasLongClickEffect)\n','')
cut('            mQsLogger?.logTileBackgroundColorUpdateIfInternetTile(', '            if (allowAnimations)')
cut('        // Long-press effects\n','    private fun setAllColors(','''        // Exact stock false branch because preview state never advertises long-press.
        showRippleEffect = isClickable
    }

''')
cut('    override fun onActivityLaunchAnimationEnd()', '    @VisibleForTesting\n    internal fun getCurrentColors',
    '''    // Without the donor's optional per-tile long-press collaborator its result is EMPTY_RECT.
    override fun getPaddingForLaunchAnimation(): Rect = EMPTY_RECT

''')
s,n=re.subn(r'SubtitleArrayMapping\.getSubtitleId\((?:state\.spec|spec)\)','R.array.tile_states_default',s)
assert n==2
replace('import com.android.systemui.res.R','import org.smartisan.r1.stocktilepreviewres.R')
assert not re.search(r'longPressEffect|QSLogger|QSLongPress|SubtitleArrayMapping',s),sorted(set(re.findall(r'\blongPress\w*',s)))
(out/'R1TilePassivePreviewView.kt').write_text(s)
icon=read('qs/tileimpl/QSIconViewImpl.java')
assert icon.count('import com.android.systemui.res.R;')==1
(out/'QSIconViewImpl.java').write_text(icon.replace('import com.android.systemui.res.R;',
                        'import org.smartisan.r1.stocktilepreviewres.R;'))
for name in ('IgnorableChildLinearLayout.kt','HeightOverrideable.kt'):
 (out/name).write_text(read('qs/tileimpl/'+name))
dialog=read('qs/external/TileRequestDialog.kt')
assert dialog.count('QSTileViewImpl')==2
dialog=dialog.replace('QSTileViewImpl','R1TilePassivePreviewView').replace(
    'import com.android.systemui.res.R','import org.smartisan.r1.stocktilepreviewres.R')
# The two genuine stock icon bodies have no outer QSTileImpl instance/fields.
# Keep them byte-for-byte, but give them a private outer (no native QS controller import).
icons=read('qs/tileimpl/QSTileImpl.java')
a=icons.index('    public static class DrawableIcon extends Icon')
b=icons.index('    public static class DrawableIconWithRes',a)
c=icons.index('    public static class ResourceIcon extends Icon')
e=icons.index('    protected static class AnimationIcon',c)
common="package com.android.systemui.qs.tileimpl;\n"
for i in ('android.annotation.NonNull','android.annotation.Nullable','android.content.Context',
          'android.graphics.drawable.Drawable','android.util.Log','android.util.SparseArray',
          'com.android.settingslib.graph.SignalDrawable','com.android.systemui.plugins.qs.QSTile.Icon',
          'java.util.Objects'):
 common+=f"import {i};\n"
(out/'R1NativePreviewIcons.java').write_text(common+"public final class R1NativePreviewIcons {\n"
               +icons[a:b]+icons[c:e]+"}\n")
dialog=dialog.replace('QSTileImpl','R1NativePreviewIcons')
(out/'TileRequestDialog.kt').write_text(dialog)
(out/'TileData.kt').write_text(read('qs/external/TileData.kt'))
for a,b in [
 ('    init {','    override fun onConfigurationChanged'),
 ('    fun updateResources()','    override fun onLayout('),
 ('    override fun onFocusChanged','    private fun updateHeight()'),
 ('    private fun setAllColors(','    private fun getUnavailableText('),
 ('    protected open fun animationsEnabled()', '    override fun onActivityLaunchAnimationEnd()'),
 ]:
 end=b if b in s else "    // Without the donor's optional"
 assert s[s.index(a):s.index(end,s.index(a))].strip()==old[old.index(a):old.index(b,old.index(a))].strip(),a
print('PASS exact stock layout, flags, typeface/font scaling, background/focus/ripple, icon, colors and animation source retained; only closure capabilities changed')
