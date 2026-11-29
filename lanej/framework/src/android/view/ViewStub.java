package android.view;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.util.AttributeSet;
import java.lang.ref.WeakReference;

/**
 * An invisible, zero-sized placeholder that inflates a layout in its place
 * when it is made visible or inflate() is called.
 */
public final class ViewStub extends View {
    private static final int[] ATTRS = sorted(Attrs.inflatedId, Attrs.layout);

    /** Told when the stub has inflated its layout. */
    public interface OnInflateListener {
        void onInflate(ViewStub stub, View inflated);
    }

    private int mInflatedId;
    private int mLayoutResource;
    private WeakReference<View> mInflatedViewRef;
    private LayoutInflater mInflater;
    private OnInflateListener mInflateListener;

    public ViewStub(Context context) {
        this(context, 0);
    }

    public ViewStub(Context context, int layoutResource) {
        this(context, null);
        mLayoutResource = layoutResource;
    }

    public ViewStub(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public ViewStub(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public ViewStub(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        mInflatedId = a.getResourceId(java.util.Arrays.binarySearch(ATTRS, Attrs.inflatedId), NO_ID);
        mLayoutResource = a.getResourceId(java.util.Arrays.binarySearch(ATTRS, Attrs.layout), 0);
        a.recycle();
        setVisibility(GONE);
        setWillNotDraw(true);
    }

    public int getInflatedId() { return mInflatedId; }
    public void setInflatedId(int inflatedId) { mInflatedId = inflatedId; }
    public int getLayoutResource() { return mLayoutResource; }
    public void setLayoutResource(int layoutResource) { mLayoutResource = layoutResource; }
    public void setLayoutInflater(LayoutInflater inflater) { mInflater = inflater; }
    public LayoutInflater getLayoutInflater() { return mInflater; }
    public void setOnInflateListener(OnInflateListener listener) { mInflateListener = listener; }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(0, 0);
    }

    @Override
    public void draw(Canvas canvas) {}

    @Override
    protected void dispatchDraw(Canvas canvas) {}

    @Override
    public void setVisibility(int visibility) {
        if (mInflatedViewRef != null) {
            View view = mInflatedViewRef.get();
            if (view == null) throw new IllegalStateException("setVisibility called on un-referenced view");
            view.setVisibility(visibility);
        } else {
            super.setVisibility(visibility);
            if (visibility == VISIBLE || visibility == INVISIBLE) inflate();
        }
    }

    /** Inflates the layout in place of this stub and returns its root. */
    public View inflate() {
        ViewParent viewParent = getParent();
        if (!(viewParent instanceof ViewGroup)) throw new IllegalStateException("ViewStub must have a non-null ViewGroup viewParent");
        if (mLayoutResource == 0) throw new IllegalArgumentException("ViewStub must have a valid layoutResource");
        ViewGroup parent = (ViewGroup) viewParent;
        LayoutInflater inflater = mInflater != null ? mInflater : LayoutInflater.from(getContext());
        View view = inflater.inflate(mLayoutResource, parent, false);
        if (mInflatedId != NO_ID) view.setId(mInflatedId);
        int index = parent.indexOfChild(this);
        parent.removeViewInLayout(this);
        ViewGroup.LayoutParams lp = getLayoutParams();
        if (lp != null) parent.addView(view, index, lp);
        else parent.addView(view, index);
        mInflatedViewRef = new WeakReference<>(view);
        if (mInflateListener != null) mInflateListener.onInflate(this, view);
        return view;
    }
}
