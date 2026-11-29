package android.view.textclassifier;

/** Hands out text classifiers (always the no-op one). */
public final class TextClassificationManager {
    public TextClassifier getTextClassifier() { return TextClassifier.NO_OP; }
    public void setTextClassifier(TextClassifier classifier) {}
}
