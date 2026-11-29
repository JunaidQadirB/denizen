package android.view.textclassifier;

/** Classifies selected text (links, addresses). None run here. */
public interface TextClassifier {
    TextClassifier NO_OP = new TextClassifier() {};
}
