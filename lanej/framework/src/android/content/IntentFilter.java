/*
 * Copyright (C) 2006 The Android Open Source Project
 * Modified for Denizen: a subset of AOSP's IntentFilter. Actions, categories, data types, schemes,
 * authorities and paths with AOSP's match/matchData/matchCategories logic; no mime groups,
 * scheme-specific parts, relative-reference groups, extras, XML, parcel or proto.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package android.content;

import android.net.Uri;
import android.os.PatternMatcher;
import android.util.AndroidException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/** The actions, categories and data an Intent must carry to reach a component or receiver. */
public class IntentFilter {
    public static final int SYSTEM_HIGH_PRIORITY = 1000;
    public static final int SYSTEM_LOW_PRIORITY = -1000;

    public static final int MATCH_CATEGORY_MASK = 0xfff0000;
    public static final int MATCH_ADJUSTMENT_MASK = 0x000ffff;
    public static final int MATCH_ADJUSTMENT_NORMAL = 0x8000;
    public static final int MATCH_CATEGORY_EMPTY = 0x0100000;
    public static final int MATCH_CATEGORY_SCHEME = 0x0200000;
    public static final int MATCH_CATEGORY_HOST = 0x0300000;
    public static final int MATCH_CATEGORY_PORT = 0x0400000;
    public static final int MATCH_CATEGORY_PATH = 0x0500000;
    public static final int MATCH_CATEGORY_SCHEME_SPECIFIC_PART = 0x0580000;
    public static final int MATCH_CATEGORY_TYPE = 0x0600000;
    public static final int NO_MATCH_TYPE = -1;
    public static final int NO_MATCH_DATA = -2;
    public static final int NO_MATCH_ACTION = -3;
    public static final int NO_MATCH_CATEGORY = -4;

    /** A MIME type passed to addDataType had no '/'. */
    public static class MalformedMimeTypeException extends AndroidException {
        public MalformedMimeTypeException() {}
        public MalformedMimeTypeException(String name) { super(name); }
    }

    private final List<String> mActions = new ArrayList<>();
    private final List<String> mCategories = new ArrayList<>();
    private ArrayList<String> mDataSchemes;
    private ArrayList<String> mDataTypes;
    private ArrayList<AuthorityEntry> mDataAuthorities;
    private ArrayList<PatternMatcher> mDataPaths;
    private boolean mHasPartialTypes;
    private int mPriority;

    public IntentFilter() {}

    public IntentFilter(String action) {
        addAction(action);
    }

    public IntentFilter(String action, String dataType) throws MalformedMimeTypeException {
        addAction(action);
        addDataType(dataType);
    }

    public IntentFilter(IntentFilter o) {
        mActions.addAll(o.mActions);
        mCategories.addAll(o.mCategories);
        if (o.mDataSchemes != null) mDataSchemes = new ArrayList<>(o.mDataSchemes);
        if (o.mDataTypes != null) mDataTypes = new ArrayList<>(o.mDataTypes);
        if (o.mDataAuthorities != null) mDataAuthorities = new ArrayList<>(o.mDataAuthorities);
        if (o.mDataPaths != null) mDataPaths = new ArrayList<>(o.mDataPaths);
        mHasPartialTypes = o.mHasPartialTypes;
        mPriority = o.mPriority;
    }

    public static IntentFilter create(String action, String dataType) {
        try {
            return new IntentFilter(action, dataType);
        } catch (MalformedMimeTypeException e) {
            throw new RuntimeException("Bad MIME type", e);
        }
    }

    // ---------------------------------------------------------------- actions and categories

    public final void addAction(String action) { if (!mActions.contains(action)) mActions.add(action); }
    public final int countActions() { return mActions.size(); }
    public final String getAction(int index) { return mActions.get(index); }
    public final boolean hasAction(String action) { return action != null && mActions.contains(action); }
    public final boolean matchAction(String action) { return hasAction(action); }
    public final Iterator<String> actionsIterator() { return mActions.iterator(); }
    public final void addCategory(String category) { if (!mCategories.contains(category)) mCategories.add(category); }
    public final boolean hasCategory(String category) { return mCategories.contains(category); }
    public final int countCategories() { return mCategories.size(); }
    public final String getCategory(int index) { return mCategories.get(index); }
    public final Iterator<String> categoriesIterator() { return mCategories.iterator(); }
    public final void setPriority(int priority) { mPriority = priority; }
    public final int getPriority() { return mPriority; }

    /** The first of categories the filter lacks, or null when it has them all. */
    public final String matchCategories(Set<String> categories) {
        if (categories == null) return null;
        for (String category : categories) {
            if (!mCategories.contains(category)) return category;
        }
        return null;
    }

    // ---------------------------------------------------------------- data

    /** "image/png", "image/*" (kept as the partial "image") or "*&#47;*" (kept as "*"). */
    public final void addDataType(String type) throws MalformedMimeTypeException {
        int slashpos = type.indexOf('/');
        int typelen = type.length();
        if (slashpos <= 0 || typelen < slashpos + 2) throw new MalformedMimeTypeException(type);
        if (mDataTypes == null) mDataTypes = new ArrayList<>();
        String internal = type;
        if (typelen == slashpos + 2 && type.charAt(slashpos + 1) == '*') {
            internal = type.substring(0, slashpos);
            mHasPartialTypes = true;
        }
        if (!mDataTypes.contains(internal)) mDataTypes.add(internal);
    }

    public final boolean hasDataType(String type) { return mDataTypes != null && findMimeType(type); }
    public final int countDataTypes() { return mDataTypes != null ? mDataTypes.size() : 0; }

    public final String getDataType(int index) {
        String t = mDataTypes.get(index);
        return t.indexOf('/') < 0 ? t + "/*" : t;
    }

    public final void addDataScheme(String scheme) {
        if (mDataSchemes == null) mDataSchemes = new ArrayList<>();
        if (!mDataSchemes.contains(scheme)) mDataSchemes.add(scheme);
    }

    public final int countDataSchemes() { return mDataSchemes != null ? mDataSchemes.size() : 0; }
    public final String getDataScheme(int index) { return mDataSchemes.get(index); }
    public final boolean hasDataScheme(String scheme) { return mDataSchemes != null && mDataSchemes.contains(scheme); }
    public final Iterator<String> schemesIterator() { return mDataSchemes != null ? mDataSchemes.iterator() : null; }

    public final void addDataAuthority(String host, String port) {
        if (port != null) port = port.intern();
        addDataAuthority(new AuthorityEntry(host, port));
    }

    public final void addDataAuthority(AuthorityEntry ent) {
        if (mDataAuthorities == null) mDataAuthorities = new ArrayList<>();
        mDataAuthorities.add(ent);
    }

    public final int countDataAuthorities() { return mDataAuthorities != null ? mDataAuthorities.size() : 0; }
    public final AuthorityEntry getDataAuthority(int index) { return mDataAuthorities.get(index); }

    public final void addDataPath(String path, int type) { addDataPath(new PatternMatcher(path.intern(), type)); }

    public final void addDataPath(PatternMatcher path) {
        if (mDataPaths == null) mDataPaths = new ArrayList<>();
        mDataPaths.add(path);
    }

    public final int countDataPaths() { return mDataPaths != null ? mDataPaths.size() : 0; }
    public final PatternMatcher getDataPath(int index) { return mDataPaths.get(index); }

    public final boolean hasDataPath(String data) {
        if (mDataPaths == null) return false;
        for (PatternMatcher pe : mDataPaths) {
            if (pe.match(data)) return true;
        }
        return false;
    }

    /** A host (a leading "*" matches any subdomain) and an optional port. */
    public static final class AuthorityEntry {
        private final String mOrigHost;
        private final String mHost;
        private final boolean mWild;
        private final int mPort;

        public AuthorityEntry(String host, String port) {
            mOrigHost = host;
            mWild = host.length() > 0 && host.charAt(0) == '*';
            mHost = mWild ? host.substring(1).intern() : host;
            mPort = port != null ? Integer.parseInt(port) : -1;
        }

        public String getHost() { return mOrigHost; }
        public int getPort() { return mPort; }

        @Override
        public boolean equals(Object obj) {
            if (!(obj instanceof AuthorityEntry)) return false;
            AuthorityEntry other = (AuthorityEntry) obj;
            return mWild == other.mWild && mHost.equals(other.mHost) && mPort == other.mPort;
        }

        @Override
        public int hashCode() { return mHost.hashCode() * 31 + mPort; }

        /** NO_MATCH_DATA, MATCH_CATEGORY_PORT or MATCH_CATEGORY_HOST. */
        public int match(Uri data) {
            String host = data.getHost();
            if (host == null) return NO_MATCH_DATA;
            if (mWild) {
                if (host.length() < mHost.length()) return NO_MATCH_DATA;
                host = host.substring(host.length() - mHost.length());
            }
            if (host.compareToIgnoreCase(mHost) != 0) return NO_MATCH_DATA;
            if (mPort >= 0) {
                return mPort != data.getPort() ? NO_MATCH_DATA : MATCH_CATEGORY_PORT;
            }
            return MATCH_CATEGORY_HOST;
        }
    }

    public final int matchDataAuthority(Uri data) {
        if (data == null || mDataAuthorities == null) return NO_MATCH_DATA;
        for (AuthorityEntry ae : mDataAuthorities) {
            int match = ae.match(data);
            if (match >= 0) return match;
        }
        return NO_MATCH_DATA;
    }

    /** AOSP's matchData: the filter's types, schemes, authorities and paths against an Intent's. */
    public final int matchData(String type, String scheme, Uri data) {
        final ArrayList<String> types = mDataTypes;
        final ArrayList<String> schemes = mDataSchemes;
        int match = MATCH_CATEGORY_EMPTY;

        if (types == null && schemes == null) {
            return (type == null && data == null) ? (MATCH_CATEGORY_EMPTY + MATCH_ADJUSTMENT_NORMAL) : NO_MATCH_DATA;
        }

        if (schemes != null) {
            if (schemes.contains(scheme != null ? scheme : "")) {
                match = MATCH_CATEGORY_SCHEME;
            } else {
                return NO_MATCH_DATA;
            }
            if (mDataAuthorities != null) {
                int authMatch = matchDataAuthority(data);
                if (authMatch < 0) return NO_MATCH_DATA;
                if (mDataPaths == null) {
                    match = authMatch;
                } else if (hasDataPath(data.getPath())) {
                    match = MATCH_CATEGORY_PATH;
                } else {
                    return NO_MATCH_DATA;
                }
            }
        } else {
            // With no schemes, an Intent with no data, or with content: or file: data, matches by type.
            if (scheme != null && !"".equals(scheme) && !"content".equals(scheme) && !"file".equals(scheme)) {
                return NO_MATCH_DATA;
            }
        }

        if (types != null) {
            if (findMimeType(type)) {
                match = MATCH_CATEGORY_TYPE;
            } else {
                return NO_MATCH_TYPE;
            }
        } else if (type != null) {
            return NO_MATCH_TYPE;
        }
        return match + MATCH_ADJUSTMENT_NORMAL;
    }

    private boolean findMimeType(String type) {
        final ArrayList<String> t = mDataTypes;
        if (type == null) return false;
        if (t.contains(type)) return true;
        final int typeLength = type.length();
        if (typeLength == 3 && type.equals("*/*")) return !t.isEmpty();
        if (mHasPartialTypes && t.contains("*")) return true;
        final int slashpos = type.indexOf('/');
        if (slashpos > 0) {
            if (mHasPartialTypes && t.contains(type.substring(0, slashpos))) return true;
            if (typeLength == slashpos + 2 && type.charAt(slashpos + 1) == '*') {
                for (String v : t) {
                    if (type.regionMatches(0, v, 0, slashpos + 1)) return true;
                }
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- matching

    /** AOSP's match: a match constant (>= 0) or one of the NO_MATCH_* codes. */
    public final int match(String action, String type, String scheme, Uri data, Set<String> categories,
            String logTag) {
        if (action != null && !matchAction(action)) return NO_MATCH_ACTION;
        int dataMatch = matchData(type, scheme, data);
        if (dataMatch < 0) return dataMatch;
        if (matchCategories(categories) != null) return NO_MATCH_CATEGORY;
        return dataMatch;
    }

    public final int match(ContentResolver resolver, Intent intent, boolean resolve, String logTag) {
        String type = resolve ? intent.resolveType(resolver) : intent.getType();
        Uri data = intent.getData();
        return match(intent.getAction(), type, data != null ? data.getScheme() : null, data,
                intent.getCategories(), logTag);
    }

    /**
     * Matches on the action (and categories, when the Intent has any). Broadcast delivery uses
     * this; data is not compared, so filters with schemes still get their broadcasts.
     */
    public boolean matches(Intent intent) {
        if (!hasAction(intent.getAction())) return false;
        if (intent.getCategories() != null) {
            for (String c : intent.getCategories()) if (!hasCategory(c)) return false;
        }
        return true;
    }
}
