package android.graphics;

/** Two shaders combined by a blend mode: drawn as dst, then src composited by the mode. */
public class ComposeShader extends Shader {
    final Shader mDst, mSrc;
    final PorterDuff.Mode mMode;

    public ComposeShader(Shader shaderA, Shader shaderB, PorterDuff.Mode mode) {
        mDst = shaderA;
        mSrc = shaderB;
        mMode = mode;
    }

    public ComposeShader(Shader shaderA, Shader shaderB, Xfermode mode) {
        this(shaderA, shaderB, mode instanceof PorterDuffXfermode ? ((PorterDuffXfermode) mode).mMode : PorterDuff.Mode.SRC_OVER);
    }

    public ComposeShader(Shader dst, Shader src, BlendMode blendMode) {
        this(dst, src, blendMode.toPorterDuffMode());
    }

    @Override
    void fill(Canvas canvas) {
        canvas.beginAlphaLayer(1f);
        mDst.fillWithLocalMatrix(canvas);
        canvas.save();
        canvas.setBlendMode(mMode);
        mSrc.fillWithLocalMatrix(canvas);
        canvas.restore();
        canvas.endAlphaLayer();
    }

    @Override
    int representativeColor() { return mDst.representativeColor(); }
}
