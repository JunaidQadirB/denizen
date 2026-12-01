#!/usr/bin/env python3
"""Generate android/content/res/Attrs.java: framework attribute and style
resource IDs (android.R.attr / android.R.style, fixed public API) for the
names the framework uses, read from the SDK's android.jar with javap.

    gen_attrs.py <android.jar> <javap> > Attrs.java
"""
import re
import subprocess
import sys
import tempfile
import zipfile

ATTRS = """
id background padding paddingLeft paddingTop paddingRight paddingBottom paddingStart paddingEnd
minWidth minHeight onClick clickable focusable focusableInTouchMode visibility enabled tag alpha
text textSize textColor textStyle textAppearance gravity hint textColorHint textAllCaps singleLine
lines maxLines inputType imeOptions typeface fontFamily textColorLink includeFontPadding
src scaleType adjustViewBounds tint maxWidth maxHeight
orientation weightSum baselineAligned layout_weight layout_gravity layout_width layout_height
layout_margin layout_marginLeft layout_marginTop layout_marginRight layout_marginBottom
layout_marginStart layout_marginEnd
layout_toLeftOf layout_toRightOf layout_above layout_below layout_alignBaseline layout_alignLeft
layout_alignTop layout_alignRight layout_alignBottom layout_alignParentLeft layout_alignParentTop
layout_alignParentRight layout_alignParentBottom layout_centerInParent layout_centerHorizontal
layout_centerVertical layout_alignParentStart layout_alignParentEnd layout_toStartOf layout_toEndOf
layout_alignStart layout_alignEnd fillViewport
buttonStyle editTextStyle textViewStyle imageButtonStyle scrollViewStyle colorPrimary colorPrimaryDark
colorAccent colorBackground windowBackground windowActionBar windowNoTitle actionBarSize actionBarStyle
textColorPrimary textColorSecondary textColorPrimaryInverse colorControlNormal colorControlActivated
colorControlHighlight colorButtonNormal listDivider titleTextStyle height width
textAppearanceLarge textAppearanceMedium textAppearanceSmall
color drawable state_pressed state_enabled state_focused state_checked state_activated
state_window_focused state_selected shape radius topLeftRadius topRightRadius bottomLeftRadius
bottomRightRadius startColor centerColor endColor angle left top right bottom insetLeft insetTop
insetRight insetBottom inset dither autoMirrored
theme label name minSdkVersion targetSdkVersion actionBarTheme contentDescription icon
disabledAlpha textAppearanceButton selectableItemBackground elevation editable cursorVisible
maxLength ellipsize textColorHighlight windowFullscreen windowActionBarOverlay
textColorSecondaryInverse layout_alignWithParentIfMissing windowIsTranslucent
viewportWidth viewportHeight pathData fillColor strokeColor strokeWidth fillAlpha strokeAlpha
fillType strokeLineCap strokeLineJoin strokeMiterLimit trimPathStart trimPathEnd trimPathOffset
rotation pivotX pivotY scaleX scaleY translateX translateY tintMode animation
title showAsAction orderInCategory checkable checked visible titleCondensed checkableBehavior
versionCode versionName parentActivityName value resource launchMode screenOrientation configChanges
dialogTheme windowIsFloating windowMinWidthMajor windowMinWidthMinor backgroundDimEnabled
backgroundDimAmount windowCloseOnTouchOutside alertDialogTheme popupWindowStyle popupBackground
popupElevation overlapAnchor dropDownHorizontalOffset dropDownVerticalOffset
drawableLeft drawableTop drawableRight drawableBottom drawableStart drawableEnd drawablePadding
ellipsize lineSpacingExtra lineSpacingMultiplier minLines textIsSelectable
button buttonTint radioButtonStyle checkboxStyle checkedButton progressDrawable indeterminate max progress
secondaryProgress min progressTint progressBackgroundTint indeterminateDrawable progressBarStyle
progressBarStyleHorizontal clipOrientation scaleWidth scaleHeight scaleGravity indeterminateOnly mirrorForRtl
minLevel maxLevel minWidth maxWidth maxHeight type centerX centerY gradientRadius
dialogPreferredPadding buttonBarButtonStyle buttonBarStyle windowTitleStyle listPreferredItemHeightSmall
textAppearanceListItemSmall listChoiceIndicatorSingle listChoiceIndicatorMultiple textColorAlertDialogListItem
inflatedId layout listViewStyle divider dividerHeight listSelector choiceMode entries checkMark checkMarkTint
drawSelectorOnTop checkedTextViewStyle stretchColumns shrinkColumns collapseColumns layout_column layout_span
firstDayOfWeek minDate maxDate popupWindowStyle spinnerStyle spinnerMode dropDownWidth prompt dropDownSelector paddingMode start end
targetActivity authorities exported initOrder grantUriPermissions multiprocess
longClickable duplicateParentState popupMenuStyle colorBackgroundFloating
key summary defaultValue dependency entryValues dialogTitle dialogMessage dialogIcon dialogLayout
positiveButtonText negativeButtonText persistent order orderingFromXml selectable shouldDisableView
summaryOn summaryOff disableDependentsState widgetLayout fragment switchTextOn switchTextOff
ringtoneType showDefault showSilent targetPackage targetClass action data mimeType iconSpaceReserved
singleLineTitle breadCrumbTitle breadCrumbShortTitle preferenceStyle preferenceScreenStyle
preferenceCategoryStyle checkBoxPreferenceStyle switchPreferenceStyle dialogPreferenceStyle
editTextPreferenceStyle ringtonePreferenceStyle textAppearanceListItem textAppearanceListItemSecondary
listPreferredItemPaddingStart listPreferredItemPaddingEnd listPreferredItemHeight recycleEnabled
yesNoPreferenceStyle preferenceFragmentStyle
numColumns columnWidth horizontalSpacing verticalSpacing stretchMode gridViewStyle
inAnimation outAnimation animateFirstView flipInterval autoStart measureAllChildren
tabWidgetStyle tabStripEnabled tabStripLeft tabStripRight
format12Hour format24Hour timeZone
rowCount columnCount useDefaultMargins alignmentMode rowOrderPreserved columnOrderPreserved
layout_row layout_rowSpan layout_rowWeight layout_columnSpan layout_columnWeight
autoCompleteTextViewStyle completionHint completionThreshold dropDownAnchor dropDownHeight
thumb track textOn textOff showText switchMinWidth switchPadding thumbTextPadding switchTextAppearance
splitTrack thumbTint thumbTintMode trackTint trackTintMode switchStyle colorForeground
seekBarStyle thumbOffset tickMark tickMarkTint tickMarkTintMode buttonStyleToggle
ratingBarStyle ratingBarStyleSmall ratingBarStyleIndicator numStars rating stepSize isIndicator digits
innerRadius thickness innerRadiusRatio thicknessRatio
expandableListViewStyle groupIndicator childIndicator indicatorLeft indicatorRight childIndicatorLeft
childIndicatorRight childDivider expandableListPreferredItemIndicatorLeft
expandableListPreferredItemIndicatorRight state_expanded state_empty state_last
datePickerStyle timePickerStyle datePickerDialogTheme timePickerDialogTheme calendarViewShown spinnersShown
startYear endYear headerBackground
toolbarStyle navigationIcon navigationContentDescription logo logoDescription subtitle titleTextAppearance
subtitleTextAppearance titleTextColor subtitleTextColor contentInsetStart contentInsetEnd contentInsetLeft
contentInsetRight contentInsetStartWithNavigation contentInsetEndWithActions titleMargin titleMarginStart
titleMarginEnd titleMarginTop titleMarginBottom popupTheme homeAsUpIndicator
actionViewClass actionLayout searchViewStyle queryHint iconifiedByDefault
tileMode tileModeX tileModeY showDividers dividerPadding
fromAlpha toAlpha fromXScale toXScale fromYScale toYScale fromXDelta toXDelta fromYDelta toYDelta
fromDegrees toDegrees duration startOffset fillAfter fillBefore fillEnabled repeatCount repeatMode
interpolator shareInterpolator zAdjustment
""".split()

STYLES = """
Theme Theme_Holo Theme_Holo_Light Theme_DeviceDefault Theme_DeviceDefault_Light
Theme_DeviceDefault_Light_DarkActionBar Theme_Material_Light_DarkActionBar
""".split()


def constants(jar, javap, cls):
    with tempfile.TemporaryDirectory() as tmp:
        with zipfile.ZipFile(jar) as z:
            z.extract(cls.replace(".", "/") + ".class", tmp)
        out = subprocess.run([javap, "-constants", "-cp", tmp, cls], check=True,
                             capture_output=True, text=True).stdout
    return {m.group(1): int(m.group(2))
            for m in re.finditer(r"public static final int (\w+) = (-?\d+);", out)}


def main():
    jar, javap = sys.argv[1], sys.argv[2]
    attrs = constants(jar, javap, "android.R$attr")
    styles = constants(jar, javap, "android.R$style")
    missing = [n for n in ATTRS if n not in attrs] + [n for n in STYLES if n not in styles]
    if missing:
        sys.exit("not in android.jar: " + " ".join(missing))
    print("package android.content.res;\n")
    print("/**")
    print(" * Framework resource IDs (android.R.attr, android.R.style): fixed public API.")
    print(" * Generated by lanej/framework/tools/gen_attrs.py from android.jar; do not edit.")
    print(" * @hide")
    print(" */")
    print("public final class Attrs {")
    for n in sorted(set(ATTRS), key=lambda n: attrs[n]):
        print(f"    public static final int {n} = 0x{attrs[n]:08x};")
    print()
    for n in STYLES:
        print(f"    public static final int STYLE_{n} = 0x{styles[n]:08x};")
    print("\n    private Attrs() {}\n}")


main()
