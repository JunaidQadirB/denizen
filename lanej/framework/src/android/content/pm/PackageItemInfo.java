package android.content.pm;

import android.graphics.drawable.Drawable;
import android.os.Bundle;

/** What every manifest item has: a name, a label, an icon and meta-data. */
public class PackageItemInfo {
    public String name;
    public String packageName;
    public int labelRes;
    public CharSequence nonLocalizedLabel;
    public int icon;
    public int logo;
    public int banner;
    public Bundle metaData;

    public PackageItemInfo() {}

    public PackageItemInfo(PackageItemInfo orig) {
        name = orig.name;
        packageName = orig.packageName;
        labelRes = orig.labelRes;
        nonLocalizedLabel = orig.nonLocalizedLabel;
        icon = orig.icon;
        logo = orig.logo;
        banner = orig.banner;
        metaData = orig.metaData;
    }

    public CharSequence loadLabel(PackageManager pm) {
        if (nonLocalizedLabel != null) return nonLocalizedLabel;
        return name != null ? name : packageName;
    }

    /**
     * The XML resource a meta-data entry points at (android:resource), opened, or null when
     * there is no such entry. FileProvider reads its paths this way.
     */
    public android.content.res.XmlResourceParser loadXmlMetaData(PackageManager pm, String name) {
        if (metaData == null) return null;
        int resid = metaData.getInt(name);
        if (resid == 0) return null;
        try {
            return pm.getResourcesForApplication(packageName).getXml(resid);
        } catch (Exception e) {
            android.util.Log.w("PackageItemInfo", "meta-data " + name + " of " + this.name + ": " + e);
            return null;
        }
    }

    public Drawable loadIcon(PackageManager pm) {
        return pm.getDrawable(packageName, icon, null);
    }
}
