package android.view;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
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
 * app; &lt;view class="..."&gt; names one. &lt;merge&gt;, &lt;include&gt; and
 * android:theme on an element work as on Android; &lt;fragment&gt; is inflated by the Activity's factory (AndroidX FragmentActivity).
 * Views are constructed with (Context, AttributeSet), as on Android.
 */
public class LayoutInflater {
    // As Android's PhoneLayoutInflater: a bare tag is looked up in these packages, in order.
    private static final String[] PREFIXES = {"android.widget.", "android.webkit.", "android.app.", "android.view."};
    private static final Map<String, Constructor<? extends View>> CONSTRUCTORS = new HashMap<>();
    private static final int[] THEME_ATTRS = {Attrs.theme};

    /** Lets an app create views for tags itself (e.g. to substitute its own classes). */
    public interface Factory {
        View onCreateView(String name, Context context, AttributeSet attrs);
    }

    public interface Factory2 extends Factory {
        View onCreateView(View parent, String name, Context context, AttributeSet attrs);
    }

    private final Context mContext;
    private Factory mFactory;
    private boolean mFactorySet;  // not inherited by clones
    private Factory2 mPrivateFactory;  // the Activity, asked after the app's factory (it inflates <fragment>)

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

    public LayoutInflater cloneInContext(Context newContext) {
        LayoutInflater li = new LayoutInflater(newContext);
        li.mFactory = mFactory;
        li.mPrivateFactory = mPrivateFactory;
        return li;
    }

    public Context getContext() { return mContext; }
    public final Factory getFactory() { return mFactory; }
    public final Factory2 getFactory2() { return mFactory instanceof Factory2 ? (Factory2) mFactory : null; }

    /**
     * Android's rule: one factory per inflater, but a clone (cloneInContext)
     * inherits its parent's factory and may set its own, which is asked first.
     */
    public void setFactory(Factory factory) {
        if (mFactorySet) {
            throw new IllegalStateException("A factory has already been set on this LayoutInflater");
        }
        if (factory == null) throw new NullPointerException("Given factory can not be null");
        mFactorySet = true;
        mFactory = mFactory == null ? factory : new FactoryMerger(factory, mFactory);
    }

    /** Asks the newer factory, then the inherited one. */
    private static final class FactoryMerger implements Factory2 {
        private final Factory mFirst;
        private final Factory mSecond;

        FactoryMerger(Factory first, Factory second) {
            mFirst = first;
            mSecond = second;
        }

        @Override
        public View onCreateView(String name, Context context, AttributeSet attrs) {
            View v = mFirst.onCreateView(name, context, attrs);
            return v != null ? v : mSecond.onCreateView(name, context, attrs);
        }

        @Override
        public View onCreateView(View parent, String name, Context context, AttributeSet attrs) {
            View v = mFirst instanceof Factory2 ? ((Factory2) mFirst).onCreateView(parent, name, context, attrs)
                    : mFirst.onCreateView(name, context, attrs);
            if (v != null) return v;
            return mSecond instanceof Factory2 ? ((Factory2) mSecond).onCreateView(parent, name, context, attrs)
                    : mSecond.onCreateView(name, context, attrs);
        }
    }

    /** @hide The Activity's own factory, consulted when the app's factory returns null. */
    public void setPrivateFactory(Factory2 factory) {
        mPrivateFactory = factory;
    }

    public void setFactory2(Factory2 factory) {
        setFactory(factory);
    }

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

    public View inflate(XmlPullParser parser, ViewGroup root) {
        return inflate(parser, root, root != null);
    }

    public View inflate(XmlPullParser parser, ViewGroup root, boolean attachToRoot) {
        AttributeSet attrs = (AttributeSet) parser;
        try {
            advanceToStartTag(parser);
            String name = parser.getName();
            if ("merge".equals(name)) {
                if (root == null || !attachToRoot) {
                    throw new InflateException("<merge /> can be used only with a valid ViewGroup root and attachToRoot=true");
                }
                inflateChildren(parser, root, mContext, attrs);
                return root;
            }
            View result = createViewFromTag(root, name, mContext, attrs);
            ViewGroup.LayoutParams params = null;
            if (root != null) {
                params = root.generateLayoutParams(attrs);
                if (!attachToRoot) {
                    result.setLayoutParams(params);
                }
            }
            if (result instanceof ViewGroup) {
                inflateChildren(parser, (ViewGroup) result, result.getContext(), attrs);
            } else {
                skipChildren(parser);
            }
            result.onFinishInflate();
            if (root != null && attachToRoot) {
                root.addView(result, params);
                return root;
            }
            return result;
        } catch (XmlPullParserException | IOException e) {
            throw new InflateException(parser.getPositionDescription() + ": " + e.getMessage(), e);
        }
    }

    private static void advanceToStartTag(XmlPullParser parser) throws XmlPullParserException, IOException {
        int type;
        do {
            type = parser.next();
        } while (type != XmlPullParser.START_TAG && type != XmlPullParser.END_DOCUMENT);
        if (type != XmlPullParser.START_TAG) {
            throw new InflateException(parser.getPositionDescription() + ": No start tag found!");
        }
    }

    private static void skipChildren(XmlPullParser parser) throws XmlPullParserException, IOException {
        int depth = parser.getDepth();
        int type;
        while (((type = parser.next()) != XmlPullParser.END_TAG || parser.getDepth() > depth)
                && type != XmlPullParser.END_DOCUMENT) {
            // Not a ViewGroup: children (e.g. <requestFocus/>) are ignored.
        }
    }

    private void inflateChildren(XmlPullParser parser, ViewGroup parent, Context context,
            AttributeSet attrs) throws XmlPullParserException, IOException {
        int depth = parser.getDepth();
        int type;
        while (((type = parser.next()) != XmlPullParser.END_TAG || parser.getDepth() > depth)
                && type != XmlPullParser.END_DOCUMENT) {
            if (type != XmlPullParser.START_TAG) {
                continue;
            }
            String name = parser.getName();
            if ("requestFocus".equals(name) || "tag".equals(name)) {
                skipChildren(parser);
                continue;
            }
            if ("include".equals(name)) {
                inflateInclude(parser, parent, context, attrs);
                continue;
            }
            if ("merge".equals(name)) {
                throw new InflateException("<merge /> must be the root element");
            }
            View view = createViewFromTag(parent, name, context, attrs);
            ViewGroup.LayoutParams params = parent.generateLayoutParams(attrs);
            if (view instanceof ViewGroup) {
                inflateChildren(parser, (ViewGroup) view, view.getContext(), attrs);
            } else {
                skipChildren(parser);
            }
            view.onFinishInflate();
            parent.addView(view, params);
        }
    }

    /** &lt;include layout="@layout/x"/&gt;: its id, visibility and layout params override x's root. */
    private void inflateInclude(XmlPullParser parser, ViewGroup parent, Context context,
            AttributeSet includeAttrs) throws XmlPullParserException, IOException {
        int layout = includeAttrs.getAttributeResourceValue(null, "layout", 0);
        if (layout == 0) {
            throw new InflateException("You must specify a valid layout reference in <include />");
        }
        int includeId = includeAttrs.getIdAttributeResourceValue(View.NO_ID);
        String vis = includeAttrs.getAttributeValue(null, "visibility");
        ViewGroup.LayoutParams includeParams = null;
        try {
            includeParams = parent.generateLayoutParams(includeAttrs);
            if (includeAttrs.getAttributeValue("http://schemas.android.com/apk/res/android", "layout_width") == null
                    || includeAttrs.getAttributeValue("http://schemas.android.com/apk/res/android", "layout_height") == null) {
                includeParams = null;
            }
        } catch (RuntimeException e) {
            includeParams = null;  // the include gave no usable layout params; use the root's
        }
        skipChildren(parser);

        XmlResourceParser child = context.getResources().getLayout(layout);
        try {
            AttributeSet childAttrs = child;
            advanceToStartTag(child);
            if ("merge".equals(child.getName())) {
                inflateChildren(child, parent, context, childAttrs);
                return;
            }
            View view = createViewFromTag(parent, child.getName(), context, childAttrs);
            ViewGroup.LayoutParams params = includeParams != null ? includeParams
                    : parent.generateLayoutParams(childAttrs);
            if (view instanceof ViewGroup) {
                inflateChildren(child, (ViewGroup) view, view.getContext(), childAttrs);
            } else {
                skipChildren(child);
            }
            view.onFinishInflate();
            if (includeId != View.NO_ID) view.setId(includeId);
            if ("1".equals(vis) || "invisible".equals(vis)) view.setVisibility(View.INVISIBLE);
            else if ("2".equals(vis) || "gone".equals(vis)) view.setVisibility(View.GONE);
            parent.addView(view, params);
        } finally {
            child.close();
        }
    }

    private View createViewFromTag(View parent, String name, Context context, AttributeSet attrs) {
        if ("view".equals(name)) {
            name = attrs.getClassAttribute();
            if (name == null) {
                throw new InflateException("<view> tag requires a 'class' attribute");
            }
        }
        TypedArray ta = context.obtainStyledAttributes(attrs, THEME_ATTRS);
        int themeResId = ta.getResourceId(0, 0);
        ta.recycle();
        if (themeResId != 0) {
            context = new ContextThemeWrapper(context, themeResId);
        }
        if (mFactory != null) {
            View v = mFactory instanceof Factory2
                    ? ((Factory2) mFactory).onCreateView(parent, name, context, attrs)
                    : mFactory.onCreateView(name, context, attrs);
            if (v != null) return v;
        }
        if (mPrivateFactory != null) {
            View v = mPrivateFactory.onCreateView(parent, name, context, attrs);
            if (v != null) return v;
        }
        if ("fragment".equals(name)) {
            throw new InflateException("<fragment> needs an Activity that hosts fragments (FragmentActivity)");
        }
        return createView(name, context, attrs);
    }

    /** Instantiates the View class named by an XML tag. */
    public View createView(String name, AttributeSet attrs) {
        return createView(name, mContext, attrs);
    }

    private View createView(String name, Context context, AttributeSet attrs) {
        try {
            Constructor<? extends View> ctor = constructorFor(name, context);
            return ctor.newInstance(context, attrs);
        } catch (ReflectiveOperationException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            throw new InflateException("Binary XML file: Error inflating class " + name + ": " + cause, cause);
        }
    }

    private static Constructor<? extends View> constructorFor(String name, Context context)
            throws ClassNotFoundException, NoSuchMethodException {
        synchronized (CONSTRUCTORS) {
            Constructor<? extends View> ctor = CONSTRUCTORS.get(name);
            if (ctor != null) {
                return ctor;
            }
            Class<? extends View> cls = null;
            if (name.indexOf('.') >= 0) {
                cls = context.getClassLoader().loadClass(name).asSubclass(View.class);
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
