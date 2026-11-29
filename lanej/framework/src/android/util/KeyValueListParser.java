package android.util;

import android.text.TextUtils;
import java.util.HashMap;
import java.util.Map;

/** @hide Parses "key1=value1,key2=value2" lists (Settings flags). */
public class KeyValueListParser {
    private final Map<String, String> mValues = new HashMap<>();
    private final char mDelimiter;

    public KeyValueListParser(char delim) {
        mDelimiter = delim;
    }

    public void setString(String str) throws IllegalArgumentException {
        mValues.clear();
        if (TextUtils.isEmpty(str)) return;
        for (String pair : str.split(java.util.regex.Pattern.quote(String.valueOf(mDelimiter)))) {
            int eq = pair.indexOf('=');
            if (eq < 0) throw new IllegalArgumentException("'" + pair + "' in '" + str + "' is not a valid key-value pair");
            mValues.put(pair.substring(0, eq).trim(), pair.substring(eq + 1).trim());
        }
    }

    public int getInt(String key, int def) {
        try {
            String v = mValues.get(key);
            return v == null ? def : Integer.parseInt(v);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public long getLong(String key, long def) {
        try {
            String v = mValues.get(key);
            return v == null ? def : Long.parseLong(v);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public float getFloat(String key, float def) {
        try {
            String v = mValues.get(key);
            return v == null ? def : Float.parseFloat(v);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public String getString(String key, String def) {
        String v = mValues.get(key);
        return v == null ? def : v;
    }

    public boolean getBoolean(String key, boolean def) {
        String v = mValues.get(key);
        return v == null ? def : Boolean.parseBoolean(v);
    }

    public int size() { return mValues.size(); }
    public String keyAt(int index) { return mValues.keySet().toArray(new String[0])[index]; }
}
