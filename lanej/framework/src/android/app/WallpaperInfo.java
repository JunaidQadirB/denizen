package android.app;

import android.content.ComponentName;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;

/** A live wallpaper's description. No live wallpaper runs here, so none is ever returned. */
public final class WallpaperInfo implements android.os.Parcelable {
    private final ComponentName mComponent;

    private WallpaperInfo(ComponentName component) { mComponent = component; }

    public String getPackageName() { return mComponent.getPackageName(); }
    public String getServiceName() { return mComponent.getClassName(); }
    public ComponentName getComponent() { return mComponent; }
    public String getSettingsActivity() { return null; }
    public CharSequence loadLabel(PackageManager pm) { return mComponent.getClassName(); }
    public Drawable loadIcon(PackageManager pm) { return null; }
    public Drawable loadThumbnail(PackageManager pm) { return null; }
    public CharSequence loadAuthor(PackageManager pm) { throw new android.content.res.Resources.NotFoundException(); }
    public CharSequence loadDescription(PackageManager pm) { throw new android.content.res.Resources.NotFoundException(); }

    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(android.os.Parcel dest, int flags) { dest.writeValue(this); }

    public static final Creator<WallpaperInfo> CREATOR = new Creator<WallpaperInfo>() {
        @Override public WallpaperInfo createFromParcel(android.os.Parcel in) { return (WallpaperInfo) in.readValue(null); }
        @Override public WallpaperInfo[] newArray(int size) { return new WallpaperInfo[size]; }
    };
}
