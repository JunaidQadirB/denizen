package android.content;

/** Clipboard content: plain text items only (what reaches the macOS pasteboard). */
public class ClipData {
    /** One clip item. */
    public static class Item {
        private final CharSequence text;

        public Item(CharSequence text) {
            this.text = text;
        }

        public CharSequence getText() { return text; }

        public CharSequence coerceToText(Context context) {
            return text == null ? "" : text;
        }
    }

    private final CharSequence label;
    private final Item item;

    public ClipData(CharSequence label, String[] mimeTypes, Item item) {
        this.label = label;
        this.item = item;
    }

    public static ClipData newPlainText(CharSequence label, CharSequence text) {
        return new ClipData(label, new String[] {"text/plain"}, new Item(text));
    }

    public int getItemCount() { return 1; }

    public Item getItemAt(int index) {
        if (index != 0) {
            throw new IndexOutOfBoundsException("index " + index);
        }
        return item;
    }

    public CharSequence getLabel() { return label; }
}
