package android.app;

import android.graphics.drawable.Icon;

/** A person in a conversation or shortcut. */
public final class Person {
    private final CharSequence mName;
    private final Icon mIcon;
    private final String mUri;
    private final String mKey;
    private final boolean mBot;
    private final boolean mImportant;

    private Person(Builder b) {
        mName = b.mName;
        mIcon = b.mIcon;
        mUri = b.mUri;
        mKey = b.mKey;
        mBot = b.mBot;
        mImportant = b.mImportant;
    }

    public CharSequence getName() { return mName; }
    public Icon getIcon() { return mIcon; }
    public String getUri() { return mUri; }
    public String getKey() { return mKey; }
    public boolean isBot() { return mBot; }
    public boolean isImportant() { return mImportant; }

    public static class Builder {
        private CharSequence mName;
        private Icon mIcon;
        private String mUri;
        private String mKey;
        private boolean mBot;
        private boolean mImportant;

        public Builder() {}

        public Builder setName(CharSequence name) { mName = name; return this; }
        public Builder setIcon(Icon icon) { mIcon = icon; return this; }
        public Builder setUri(String uri) { mUri = uri; return this; }
        public Builder setKey(String key) { mKey = key; return this; }
        public Builder setBot(boolean bot) { mBot = bot; return this; }
        public Builder setImportant(boolean important) { mImportant = important; return this; }
        public Person build() { return new Person(this); }
    }
}
