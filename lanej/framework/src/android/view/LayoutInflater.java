package android.view;

import android.content.Context;
import android.content.res.XmlResourceParser;
import android.util.AttributeSet;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.util.HashMap;
import java.util.Map;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/**
 * Builds View trees from compiled layout XML. A tag without a dot is looked
 * up in android.widget, then android.view; a dotted tag is a class from the
 * app. Views are constructed with (Context, AttributeSet), as on Android.
 */
public class LayoutInflater {
    private static final String[] PREFIXES = {"android.widget.", "android.view."};
    private static final Map<String, Constructor<? extends View>> CONSTRUCTORS = new HashMap<>();

    private final Context mContext;

    protected LayoutInflater(Context context) {
        mContext = context;
    }

    public static LayoutInflater from(Context context) {
        Object service = context.getSystemService(Context.LAYOUT_INFLATER_SERVICE);
        if (service instanceof LayoutInflater) {
            return (LayoutInflater) service;
        }
        return new LayoutInflater(context);
    }

    /** @hide */
    public static LayoutInflater create(Context context) {
        return new LayoutInflater(context);
    }

    public Context getContext() { return mContext; }

    public View inflate(int resource, ViewGroup root) {
        return inflate(resource, root, root != null);
    }

    public View inflate(int resource, ViewGroup root, boolean attachToRoot) {
        XmlResourceParser parser = mContext.getResources().getLayout(resource);
        try {
            return inflate(parser, root, attachToRoot);
        } finally {
            parser.close();
        }
    }

    public View inflate(XmlPullParser parser, ViewGroup root, boolean attachToRoot) {
        AttributeSet attrs = (AttributeSet) parser;
        try {
            int type;
            do {
                type = parser.next();
            } while (type != XmlPullParser.START_TAG && type != XmlPullParser.END_DOCUMENT);
            if (type != XmlPullParser.START_TAG) {
                throw new InflateException(parser.getPositionDescription()
                        + ": No start tag found!");
            }
            View result = createView(parser.getName(), attrs);
            ViewGroup.LayoutParams params = null;
            if (root != null) {
                params = root.generateLayoutParams(attrs);
                if (!attachToRoot) {
                    result.setLayoutParams(params);
                }
            }
            if (result instanceof ViewGroup) {
                inflateChildren(parser, (ViewGroup) result, attrs);
            }
            if (root != null && attachToRoot) {
                root.addView(result, params);
                return root;
            }
            return result;
        } catch (XmlPullParserException | IOException e) {
            throw new InflateException(parser.getPositionDescription() + ": " + e.getMessage(), e);
        }
    }

    private void inflateChildren(XmlPullParser parser, ViewGroup parent, AttributeSet attrs)
            throws XmlPullParserException, IOException {
        int depth = parser.getDepth();
        int type;
        while (((type = parser.next()) != XmlPullParser.END_TAG || parser.getDepth() > depth)
                && type != XmlPullParser.END_DOCUMENT) {
            if (type != XmlPullParser.START_TAG) {
                continue;
            }
            View view = createView(parser.getName(), attrs);
            ViewGroup.LayoutParams params = parent.generateLayoutParams(attrs);
            if (view instanceof ViewGroup) {
                inflateChildren(parser, (ViewGroup) view, attrs);
            }
            parent.addView(view, params);
        }
    }

    /** Instantiates the View class named by an XML tag. */
    public View createView(String name, AttributeSet attrs) {
        try {
            Constructor<? extends View> ctor = constructorFor(name);
            return ctor.newInstance(mContext, attrs);
        } catch (ReflectiveOperationException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            throw new InflateException("Error inflating class " + name + ": " + cause, cause);
        }
    }

    private Constructor<? extends View> constructorFor(String name) throws ClassNotFoundException,
            NoSuchMethodException {
        synchronized (CONSTRUCTORS) {
            Constructor<? extends View> ctor = CONSTRUCTORS.get(name);
            if (ctor != null) {
                return ctor;
            }
            Class<? extends View> cls = null;
            if (name.indexOf('.') >= 0) {
                cls = mContext.getClassLoader().loadClass(name).asSubclass(View.class);
            } else {
                for (String prefix : PREFIXES) {
                    try {
                        cls = Class.forName(prefix + name).asSubclass(View.class);
                        break;
                    } catch (ClassNotFoundException e) {
                        // Try the next package.
                    }
                }
                if (cls == null) {
                    throw new ClassNotFoundException("No view class for tag <" + name + ">");
                }
            }
            ctor = cls.getConstructor(Context.class, AttributeSet.class);
            CONSTRUCTORS.put(name, ctor);
            return ctor;
        }
    }
}
