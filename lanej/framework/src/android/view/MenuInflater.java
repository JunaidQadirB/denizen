package android.view;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.content.res.XmlResourceParser;
import android.util.AttributeSet;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/**
 * Inflates &lt;menu&gt; resources into a Menu: items (id, title, icon,
 * orderInCategory, checkable, checked, enabled, visible, showAsAction) and
 * submenus. AndroidX's SupportMenuInflater subclasses this.
 */
public class MenuInflater {
    private static final int[] ITEM_ATTRS = View.sorted(Attrs.icon, Attrs.enabled, Attrs.id,
            Attrs.title, Attrs.orderInCategory, Attrs.checkable, Attrs.checked, Attrs.visible,
            Attrs.showAsAction, Attrs.titleCondensed, Attrs.actionViewClass, Attrs.actionLayout);

    private final Context mContext;

    public MenuInflater(Context context) {
        mContext = context;
    }

    public void inflate(int menuRes, Menu menu) {
        XmlResourceParser parser = mContext.getResources().getLayout(menuRes);
        try {
            int type;
            while ((type = parser.next()) != XmlPullParser.START_TAG && type != XmlPullParser.END_DOCUMENT) {
                // Skip to <menu>.
            }
            if (type == XmlPullParser.START_TAG) {
                parseMenu(parser, parser, menu);
            }
        } catch (XmlPullParserException | IOException e) {
            throw new InflateException("Error inflating menu XML", e);
        } finally {
            parser.close();
        }
    }

    /**
     * android:actionViewClass (made with its (Context) constructor, as Android does) or
     * android:actionLayout. A class that cannot be made is logged and skipped, as on Android.
     */
    private void setActionView(MenuItem item, String viewClass, int layout) {
        if (viewClass != null) {
            try {
                Class<?> c = Class.forName(viewClass, true, mContext.getClassLoader());
                item.setActionView((View) c.getConstructor(Context.class).newInstance(mContext));
                return;
            } catch (ReflectiveOperationException | ClassCastException e) {
                android.util.Log.w("MenuInflater", "Cannot instantiate class: " + viewClass, e);
            }
        }
        if (layout != 0) item.setActionView(layout);
    }

    private void parseMenu(XmlPullParser parser, AttributeSet attrs, Menu menu)
            throws XmlPullParserException, IOException {
        int depth = parser.getDepth();
        int type;
        while ((type = parser.next()) != XmlPullParser.END_DOCUMENT
                && (type != XmlPullParser.END_TAG || parser.getDepth() > depth)) {
            if (type != XmlPullParser.START_TAG) continue;
            if ("item".equals(parser.getName())) {
                TypedArray a = mContext.obtainStyledAttributes(attrs, ITEM_ATTRS);
                int id = a.getResourceIdAttr(Attrs.id, 0);
                CharSequence title = a.getTextAttr(Attrs.title);
                int order = a.getIntAttr(Attrs.orderInCategory, 0);
                boolean hasSub = false;
                MenuItem item;
                // Peek for a nested <menu>: that makes this item a submenu.
                int itemDepth = parser.getDepth();
                SubMenu sub = null;
                item = null;
                int t;
                while ((t = parser.next()) != XmlPullParser.END_DOCUMENT
                        && (t != XmlPullParser.END_TAG || parser.getDepth() > itemDepth)) {
                    if (t == XmlPullParser.START_TAG && "menu".equals(parser.getName())) {
                        sub = menu.addSubMenu(0, id, order, title);
                        item = sub.getItem();
                        parseMenu(parser, attrs, sub);
                        hasSub = true;
                    }
                }
                if (!hasSub) {
                    item = menu.add(0, id, order, title);
                }
                item.setIcon(a.getDrawableAttr(Attrs.icon));
                item.setCheckable(a.getBooleanAttr(Attrs.checkable, false));
                item.setChecked(a.getBooleanAttr(Attrs.checked, false));
                item.setEnabled(a.getBooleanAttr(Attrs.enabled, true));
                item.setVisible(a.getBooleanAttr(Attrs.visible, true));
                int show = a.getIntAttr(Attrs.showAsAction, -1);
                if (show >= 0) item.setShowAsAction(show);
                setActionView(item, a.getStringAttr(Attrs.actionViewClass), a.getResourceIdAttr(Attrs.actionLayout, 0));
                a.recycle();
            } else if ("group".equals(parser.getName())) {
                parseMenu(parser, attrs, menu);
            }
        }
    }
}
